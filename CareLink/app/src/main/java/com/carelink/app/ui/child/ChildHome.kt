package com.carelink.app.ui.child

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.carelink.app.R
import com.carelink.app.ui.common.CareIcon
import com.carelink.app.ui.common.ReminderSymbol
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carelink.app.data.*
import com.carelink.app.reminder.ReminderFlow
import com.carelink.app.reminder.ReminderScheduler
import com.carelink.app.sync.SyncWorker
import com.carelink.app.tts.Speaker
import com.carelink.app.tts.rememberSpeaker
import com.carelink.app.ui.chat.ChatScreen
import com.carelink.app.ui.common.PermissionCenter
import com.carelink.app.ui.common.NaturePanel
import com.carelink.app.ui.theme.CareColors
import com.carelink.app.ui.theme.CareTheme
import com.carelink.app.util.*
import kotlinx.coroutines.delay

// ═══════════════════════════════════════════════════════════════════════
// Детский экран — максимально простой:
//   1) большие часы, дата и приветствие по имени (помогает ориентироваться);
//   2) список дел на сегодня: нажатие — озвучить, «Сделано» — подтвердить;
//   3) крупные кнопки звонка близким и SMS;
//   4) сообщения (чат с голосовым вводом);
//   5) красная кнопка «Мне нужна помощь».
// Настроек нет — всем управляет родитель. Выход — долгое нажатие на часы + PIN.
// ═══════════════════════════════════════════════════════════════════════
@Composable
fun ChildHome(fid: String, prefs: Prefs, onOpenParent: (() -> Unit)? = null, onExit: () -> Unit) {
    val ctx = LocalContext.current
    val family by remember(fid) { Repo.familyFlow(fid) }.collectAsState(initial = null)
    val reminders by remember(fid) { Repo.remindersFlow(fid) }.collectAsState(initial = prefs.reminders)
    val events by remember(fid) { Repo.eventsFlow(fid) }.collectAsState(initial = emptyList())
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showChat by rememberSaveable { mutableStateOf(false) }
    var showPin by remember { mutableStateOf(false) }
    var showSos by remember { mutableStateOf(false) }
    val speaker = rememberSpeaker()

    // ── БЛОК 1. Синхронизация: будильники, настройки, «в сети», часы ──
    LaunchedEffect(reminders) { ReminderScheduler.syncAll(ctx, reminders) }
    LaunchedEffect(family) { family?.takeIf { !it.noAccess }?.let { prefs.saveFamily(it) } }
    LaunchedEffect(Unit) { Repo.touchChild(fid); runCatching { Repo.saveFcmToken(fid, Role.CHILD) } }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(5_000) } }

    val fam = family
    val scale = (fam?.takeIf { !it.noAccess }?.fontScale?.toFloat()) ?: prefs.fontScale

    CareTheme(fontScale = scale) {
        Column(Modifier.fillMaxSize()) {
            if (onOpenParent != null) {
                OutlinedButton(
                    onClick = { showPin = true },
                    enabled = fam != null,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 56.dp),
                ) { Text("← Для близких", fontSize = 18.sp) }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
        when {
            // Родитель отвязал устройство
            fam?.noAccess == true -> UnpairedScreen { unpairLocal(ctx, prefs); onExit() }

            // Экран сообщений
            showChat -> Column(Modifier.fillMaxSize()) {
                androidx.activity.compose.BackHandler { showChat = false }
                TextButton(onClick = { showChat = false }, modifier = Modifier.padding(8.dp)) {
                    Text("← Назад", fontSize = 22.sp)
                }
                ChatScreen(fid, Role.CHILD, fam, Modifier.weight(1f))
            }

            // ── БЛОК 2. Главный экран ──
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ClockCard(now, fam?.childName ?: prefs.childName, onLongPress = { showPin = true })
                PermissionCenter(forChild = true)
                TodayCard(reminders, events, now, speaker) { id ->
                    ReminderFlow.confirm(ctx, id)
                    now = System.currentTimeMillis()
                }

                Text("Близкие на связи", fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                val callTargets = buildList {
                    fam?.let { if (it.parentPhone.isNotBlank()) add(Contact(it.parentName.ifBlank { "Близкий" }, it.parentPhone, "❤️")) }
                    addAll(fam?.contacts.orEmpty())
                }
                if (callTargets.isEmpty()) Text("Близкие ещё не добавили номера", fontSize = 18.sp)
                callTargets.forEach { CallButton(it) }

                Button(
                    onClick = { showChat = true },
                    modifier = Modifier.fillMaxWidth().height(80.dp), shape = RoundedCornerShape(20.dp),
                ) { Text(if (Repo.localMode) "Чат и звонки" else "💬  Сообщения", fontSize = 24.sp, fontWeight = FontWeight.Bold) }

                Button(
                    onClick = { showSos = true },
                    modifier = Modifier.fillMaxWidth().height(96.dp), shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CareColors.Sos),
                ) { Text("Мне нужна помощь", fontSize = 26.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(16.dp))
            }
        }

            }
        }

        // ── БЛОК 3. SOS: сообщение близким (+ SMS/email из облака) и звонок ──
        if (showSos) {
            AlertDialog(
                onDismissRequest = { showSos = false },
                title = { Text("Позвать на помощь?", fontSize = 26.sp) },
                text = { Text(if (Repo.localMode) { if (fam?.parentPhone.isNullOrBlank()) "Попросите близкого добавить номер телефона в настройках." else "Откроется звонок близкому. Автоматическое сообщение не отправляется." } else "Близкие сразу получат сообщение и SMS, и я позвоню им.", fontSize = 20.sp) },
                confirmButton = {
                    Button(
                        onClick = {
                            showSos = false
                            if (!Repo.localMode) Repo.sendMessage(fid, Role.CHILD, "🆘 Мне нужна помощь!", sos = true)
                            fam?.parentPhone?.takeIf { it.isNotBlank() }?.let { Comm.call(ctx, it) }
                        },
                        enabled = !Repo.localMode || !fam?.parentPhone.isNullOrBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = CareColors.Sos),
                        modifier = Modifier.height(64.dp),
                    ) { Text("Да, нужна помощь", fontSize = 20.sp) }
                },
                dismissButton = { TextButton(onClick = { showSos = false }) { Text("Нет", fontSize = 20.sp) } },
            )
        }

        if (showPin && fam != null) {
            PinDialog(expected = fam.exitPin, onDismiss = { showPin = false }, onSwitch = onOpenParent?.let { open ->
                { showPin = false; open() }
            }) {
                unpairLocal(ctx, prefs); onExit()
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 4. Часы, дата и приветствие. Долгое нажатие — вход для близких (PIN).
// ═══════════════════════════════════════════════════════════════════════
@Composable
private fun ClockCard(now: Long, name: String, onLongPress: () -> Unit) {
    val greet = when (hourOf(now)) {
        in 5..11 -> "Доброе утро"
        in 12..16 -> "Добрый день"
        in 17..22 -> "Добрый вечер"
        else -> "Доброй ночи"
    }
    val onLong by rememberUpdatedState(onLongPress)
    NaturePanel(Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { onLong() }) }) {
        Text(if (name.isNotBlank()) "$greet, $name!" else "$greet!", style = MaterialTheme.typography.titleLarge)
        Text(fmtTime(now), fontSize = 72.sp, fontWeight = FontWeight.Normal,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif)
        Text(fmtLongDate(now), fontSize = 21.sp)
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 5. Дела на сегодня со статусами.
// Нажатие на строку — озвучить напоминание; кнопка «Сделано» появляется,
// когда напоминание сработало и ждёт подтверждения.
// ═══════════════════════════════════════════════════════════════════════
@Composable
private fun TodayCard(
    reminders: List<Reminder>, events: List<ReminderEvent>, now: Long, speaker: Speaker, onConfirm: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val dayStart = startOfDay(now)
    val dow = dayOfWeek(now)
    val today = reminders
        .filter { it.active && ((it.oneTime && it.dateMillis in dayStart until dayStart + DAY_MS) || (!it.oneTime && dow in it.days)) }
        .sortedBy { it.hour * 60 + it.minute }
    val lastStatus = events.filter { it.ts >= dayStart }.groupBy { it.reminderId }
        .mapValues { (_, list) -> list.maxBy { it.ts }.status }
    val minutesNow = (now - dayStart) / 60_000

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Сегодня", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            if (today.isEmpty()) Text("На сегодня дел нет 🌿", fontSize = 20.sp)
            today.forEach { r ->
                val pending = ReminderFlow.isPending(ctx, r.id)
                val status = if (pending) "WAIT" else lastStatus[r.id]
                val (label, bg) = when (status) {
                    "WAIT" -> "Ждёт подтверждения" to CareColors.Snooze.copy(alpha = 0.25f)
                    EventStatus.CONFIRMED -> "Сделано" to CareColors.Done.copy(alpha = 0.15f)
                    EventStatus.MISSED -> "Пропущено" to CareColors.Missed.copy(alpha = 0.12f)
                    EventStatus.SNOOZED -> "Отложено" to CareColors.Snooze.copy(alpha = 0.18f)
                    else -> (if (r.hour * 60 + r.minute > minutesNow) "Будет в ${r.timeText}" else "—") to
                        MaterialTheme.colorScheme.surfaceVariant
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg)
                        .clickable { speaker.speak(r.speechText()) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ReminderSymbol(r.icon, Modifier.size(36.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.timeText, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(r.title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(label, fontSize = 16.sp)
                    }
                    if (pending) {
                        Button(
                            onClick = { onConfirm(r.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = CareColors.Done),
                            modifier = Modifier.height(64.dp),
                        ) { CareIcon(R.drawable.ic_lucide_check, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Сделано", fontSize = 18.sp) }
                    } else {
                        CareIcon(R.drawable.ic_lucide_volume_2, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 6. Кнопка звонка (одно нажатие) + маленькая кнопка SMS.
// ═══════════════════════════════════════════════════════════════════════
@Composable
private fun CallButton(c: Contact) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { Comm.call(ctx, c.phone) },
            modifier = Modifier.weight(1f).height(80.dp), shape = RoundedCornerShape(20.dp),
        ) { CareIcon(R.drawable.ic_lucide_phone, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(12.dp)); Text(c.name, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
        OutlinedButton(
            onClick = { Comm.sms(ctx, c.phone) },
            modifier = Modifier.height(80.dp), shape = RoundedCornerShape(20.dp),
        ) { CareIcon(R.drawable.ic_lucide_message_circle, "Написать SMS", Modifier.size(26.dp)) }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 7. Защита выхода PIN-кодом (его задаёт родитель).
// ═══════════════════════════════════════════════════════════════════════
@Composable
internal fun PinDialog(expected: String, onDismiss: () -> Unit, onSwitch: (() -> Unit)? = null, onUnpair: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var unlocked by remember { mutableStateOf(false) }
    var wrongPin by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (onSwitch != null) "Вход для близких" else if (unlocked) "Меню для близких" else "Введите PIN") },
        text = {
            if (!unlocked) {
                OutlinedTextField(
                    value = pin, onValueChange = { pin = it.filter(Char::isDigit).take(6); wrongPin = false },
                    label = { Text("PIN") },
                    isError = wrongPin,
                    supportingText = { if (wrongPin) Text("Неверный PIN. Попробуйте ещё раз.") },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
            } else {
                Text(if (Repo.localMode) "Вернуться к выбору режима? Напоминания и настройки сохранятся." else "Отключить это устройство от родительского аккаунта? Напоминания перестанут приходить.")
            }
        },
        confirmButton = {
            if (!unlocked) TextButton(onClick = {
                if (pin == expected) {
                    if (onSwitch != null) onSwitch() else unlocked = true
                } else { pin = ""; wrongPin = true }
            }) { Text(if (onSwitch != null) "Открыть" else "OK") }
            else TextButton(onClick = onUnpair) { Text(if (Repo.localMode) "Выбрать режим" else "Отключить", color = CareColors.Missed) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть") } },
    )
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 8. Устройство отвязано родителем.
// ═══════════════════════════════════════════════════════════════════════
@Composable
private fun UnpairedScreen(onRepair: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🔌", fontSize = 72.sp)
        Text("Это устройство отключено", fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRepair, modifier = Modifier.fillMaxWidth().height(72.dp)) {
            Text("Подключить заново", fontSize = 22.sp)
        }
    }
}

/** Полный сброс детского устройства: будильники, синхронизация, аккаунт, кэш */
private fun unpairLocal(ctx: Context, prefs: Prefs) {
    if (Repo.localMode) { prefs.role = null; return }
    ReminderScheduler.syncAll(ctx, emptyList())
    SyncWorker.cancelAll(ctx)
    Repo.signOut()
    prefs.clear()
}
