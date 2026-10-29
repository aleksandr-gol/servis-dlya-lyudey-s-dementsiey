@file:OptIn(ExperimentalLayoutApi::class)

package com.carelink.app.ui.chat

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.carelink.app.R
import com.carelink.app.ui.common.CareIcon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carelink.app.data.ChatMessage
import com.carelink.app.data.Family
import com.carelink.app.data.Repo
import com.carelink.app.data.Role
import com.carelink.app.tts.rememberSpeaker
import com.carelink.app.ui.theme.CareColors
import com.carelink.app.util.Comm
import com.carelink.app.util.fmtTime

private val QUICK_REPLIES = listOf("👍 Я в порядке", "💊 Лекарство выпил(а)", "🍽️ Я поел(а)", "📞 Позвони мне", "🏠 Я дома")

// ═══════════════════════════════════════════════════════════════════════
// Чат внутри приложения (общий для обеих ролей).
// Родительская версия — обычный чат + звонок/SMS подопечному.
// Детская версия — крупный текст, готовые ответы одной кнопкой,
// голосовой ввод 🎤 и автоматическое зачитывание новых сообщений.
// ═══════════════════════════════════════════════════════════════════════
@Composable
fun ChatScreen(fid: String, me: Role, family: Family?, modifier: Modifier = Modifier) {
    if (Repo.localMode) {
        val ctx = LocalContext.current
        val phone = if (me == Role.CHILD) family?.parentPhone.orEmpty() else family?.childPhone.orEmpty()
        Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Связь", style = MaterialTheme.typography.headlineMedium)
            Text("Чат между телефонами требует сервера. Сейчас можно позвонить или написать обычное SMS через приложение телефона.")
            if (phone.isBlank()) Text("Добавьте номер близкого или подопечного в настройках режима для близких.")
            else {
                Button(onClick = { Comm.call(ctx, phone) }) { CareIcon(R.drawable.ic_lucide_phone, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Позвонить") }
                OutlinedButton(onClick = { Comm.sms(ctx, phone) }) { Text("✉ Написать SMS") }
            }
        }
        return
    }

    val ctx = LocalContext.current
    val messages by remember(fid) { Repo.messagesFlow(fid) }.collectAsState(initial = emptyList())
    val speaker = rememberSpeaker()
    val listState = rememberLazyListState()
    var input by rememberSaveable { mutableStateOf("") }
    var lastSeenId by rememberSaveable { mutableStateOf<String?>(null) }
    val myKey = me.name.lowercase()
    val isChild = me == Role.CHILD

    // ── БЛОК 1. Прокрутка к последнему и озвучка входящих (для ребёнка) ──
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }
    LaunchedEffect(messages.lastOrNull()?.id) {
        val last = messages.lastOrNull() ?: return@LaunchedEffect
        if (isChild && lastSeenId != null && last.id != lastSeenId && last.from != myKey) {
            speaker.speak("Сообщение: ${last.text}")
        }
        lastSeenId = last.id
    }

    // ── БЛОК 2. Голосовой ввод через системное распознавание речи ──
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { input = it }
    }
    fun startVoice() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Говорите…")
        try { voice.launch(i) } catch (e: ActivityNotFoundException) {
            Toast.makeText(ctx, "Голосовой ввод недоступен", Toast.LENGTH_SHORT).show()
        }
    }

    fun send(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        Repo.sendMessage(fid, me, t)
        input = ""
    }

    // ── БЛОК 3. Разметка ──
    Column(modifier.fillMaxSize()) {
        val childPhone = family?.childPhone.orEmpty()
        if (!isChild && childPhone.isNotBlank()) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { Comm.call(ctx, childPhone) }, label = { CareIcon(R.drawable.ic_lucide_phone, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Позвонить") })
                AssistChip(onClick = { Comm.sms(ctx, childPhone) }, label = { Text("✉️ SMS") })
            }
        }

        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = listState,
            contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (messages.isEmpty()) {
                item {
                    Text("Сообщений пока нет", Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(messages, key = { it.id }) { m ->
                Bubble(m, mine = m.from == myKey, big = isChild, onSpeak = { speaker.speak(m.text) })
            }
        }

        if (isChild) {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QUICK_REPLIES.forEach { q ->
                    FilledTonalButton(onClick = { send(q) }, modifier = Modifier.heightIn(min = 56.dp)) {
                        Text(q, fontSize = 18.sp)
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (isChild) {
                FilledTonalButton(onClick = { startVoice() }, modifier = Modifier.height(56.dp)) { Text("🎤", fontSize = 24.sp) }
                Spacer(Modifier.width(8.dp))
            }
            OutlinedTextField(
                value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f),
                placeholder = { Text(if (isChild) "Скажите или напишите…" else "Сообщение") },
                textStyle = LocalTextStyle.current.copy(fontSize = if (isChild) 20.sp else 16.sp),
                maxLines = 4,
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { send(input) }, enabled = input.isNotBlank(), modifier = Modifier.height(56.dp)) {
                Text("➤", fontSize = 20.sp)
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 4. «Пузырь» сообщения. SOS подсвечивается красным,
// у входящих есть кнопка 🔊 — прочитать вслух.
// ═══════════════════════════════════════════════════════════════════════
@Composable
private fun Bubble(m: ChatMessage, mine: Boolean, big: Boolean, onSpeak: () -> Unit) {
    val bg = when {
        m.sos -> CareColors.Sos
        mine -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = if (m.sos) Color.White else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp)).background(bg).padding(12.dp),
        ) {
            Text(m.text, color = fg, fontSize = if (big) 22.sp else 16.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(fmtTime(m.ts), fontSize = 12.sp, color = fg.copy(alpha = 0.7f))
                if (!mine) {
                    Spacer(Modifier.width(8.dp))
                    CareIcon(R.drawable.ic_lucide_volume_2, "Прослушать сообщение", Modifier.clickable(onClick = onSpeak).padding(12.dp).size(24.dp))
                }
            }
        }
    }
}
