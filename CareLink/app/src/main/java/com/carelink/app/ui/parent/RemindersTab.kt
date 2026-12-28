@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.carelink.app.ui.parent

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.carelink.app.R
import com.carelink.app.ui.common.CareIcon
import com.carelink.app.ui.common.ReminderSymbol
import com.carelink.app.ui.common.symbolLabel
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.carelink.app.data.Reminder
import com.carelink.app.data.Repo
import com.carelink.app.tts.Speaker
import com.carelink.app.tts.rememberSpeaker
import com.carelink.app.ui.common.EmptyHint
import com.carelink.app.ui.common.NatureHeading
import com.carelink.app.ui.common.PermissionCenter
import com.carelink.app.util.DAY_MS
import com.carelink.app.util.DAY_NAMES
import com.carelink.app.util.fmtDate
import com.carelink.app.data.DemoData
import java.util.Calendar

private val ICONS = listOf("💊", "🍽️", "💧", "🚶", "😴", "🩺", "📞", "🚿", "🦷", "🧥", "🐱", "🗑️", "🔑", "⭐")

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 1. Вкладка «Напоминания»: список, включение/выключение,
// прослушивание озвучки, «Сейчас» (через минуту), правка, удаление.
// ═══════════════════════════════════════════════════════════════════════
@Composable
fun RemindersTab(fid: String) {
    val ctx = LocalContext.current
    val reminders by remember(fid) { Repo.remindersFlow(fid) }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<Reminder?>(null) }
    var deleting by remember { mutableStateOf<Reminder?>(null) }
    val speaker = rememberSpeaker()

    // Однократные напоминания старше суток удаляем автоматически
    LaunchedEffect(reminders) {
        val old = System.currentTimeMillis() - DAY_MS
        reminders.filter { it.oneTime && it.dateMillis in 1 until old }.forEach { Repo.deleteReminder(fid, it.id) }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                NatureHeading("Ваш план", "Важное —\nрядом.", "Активных напоминаний · ${reminders.count { it.active && (!it.oneTime || it.dateMillis > System.currentTimeMillis()) }}")
            }
            item {
                Text("Напоминания", style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
            }
            if (Repo.localMode && reminders.any { DemoData.isDemo(it.id) }) {
                item { Text("Примеры без будильников. «Сейчас» — проверка напоминания.", style = MaterialTheme.typography.bodySmall) }
            }
            item { PermissionCenter(forChild = Repo.localMode) }
            if (reminders.isEmpty()) {
                item { EmptyHint("Пока нет напоминаний", "Нажмите «Добавить», например: «Выпить таблетки» в 9:00 каждый день.") }
            }
            items(reminders, key = { it.id }) { r ->
                ReminderCard(
                    r = r,
                    onToggle = { Repo.saveReminder(fid, r.copy(active = it)) },
                    onEdit = { editing = r },
                    onDelete = { deleting = r },
                    onListen = { speaker.speak(r.speechText()) },
                    onNow = {
                        Repo.saveReminder(fid, oneTimeSoon(r))
                        Toast.makeText(ctx, "Напоминание придёт через минуту", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
        ExtendedFloatingActionButton(
            onClick = { editing = Reminder() },
            icon = { CareIcon(R.drawable.ic_lucide_plus, null) },
            text = { Text("Добавить") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }

    editing?.let { r ->
        ReminderEditor(r, speaker, onDismiss = { editing = null }) { Repo.saveReminder(fid, it); editing = null }
    }
    deleting?.let { r ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Удалить напоминание?") },
            text = { Text(if (Repo.localMode) "Удалить «${r.title}» с этого телефона?" else "«${r.title}» исчезнет и с детского устройства.") },
            confirmButton = { TextButton(onClick = { Repo.deleteReminder(fid, r.id); deleting = null }) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Отмена") } },
        )
    }
}

/** Копия напоминания, которая сработает через минуту (кнопка «⚡ Сейчас») */
private fun oneTimeSoon(r: Reminder): Reminder {
    val at = System.currentTimeMillis() + 60_000
    val c = Calendar.getInstance().apply { timeInMillis = at }
    return r.copy(id = "", days = emptyList(), dateMillis = at, active = true,
        hour = c.get(Calendar.HOUR_OF_DAY), minute = c.get(Calendar.MINUTE))
}

fun scheduleText(r: Reminder): String = when {
    r.oneTime -> "однократно, ${fmtDate(r.dateMillis)}"
    r.days.size == 7 -> "каждый день"
    r.days.sorted() == listOf(1, 2, 3, 4, 5) -> "по будням"
    r.days.sorted() == listOf(6, 7) -> "по выходным"
    else -> r.days.sorted().joinToString(", ") { DAY_NAMES[it - 1] }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 2. Карточка напоминания.
// ═══════════════════════════════════════════════════════════════════════
@Composable
private fun ReminderCard(
    r: Reminder, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit,
    onListen: () -> Unit, onNow: () -> Unit,
) {
    val past = r.oneTime && r.dateMillis < System.currentTimeMillis()
    Card(Modifier.fillMaxWidth().alpha(if (r.active && !past) 1f else 0.55f)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    ReminderSymbol(r.icon, Modifier.padding(12.dp).size(28.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.timeText, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    Text(r.title, style = MaterialTheme.typography.titleMedium)
                    Text("${scheduleText(r)}${if (past) " (прошло)" else ""}",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = r.active, onCheckedChange = onToggle)
            }
            if (r.text.isNotBlank()) {
                Text("«${r.text}»", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
            }
            FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onListen) { CareIcon(R.drawable.ic_lucide_volume_2, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Прослушать") }
                TextButton(onClick = onNow) { CareIcon(R.drawable.ic_lucide_clock, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text("Сейчас") }
                IconButton(onClick = onEdit) { CareIcon(R.drawable.ic_lucide_pencil, "Изменить") }
                IconButton(onClick = onDelete) { CareIcon(R.drawable.ic_lucide_trash, "Удалить") }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 3. Редактор напоминания: значок, название, текст для озвучки
// (с прослушиванием), время, повтор (каждый день / по дням / один раз).
// ═══════════════════════════════════════════════════════════════════════
@Composable
fun ReminderEditor(initial: Reminder, speaker: Speaker, onDismiss: () -> Unit, onSave: (Reminder) -> Unit) {
    val ctx = LocalContext.current
    var r by remember { mutableStateOf(initial) }
    // 0 — каждый день, 1 — по дням, 2 — один раз
    var mode by remember {
        mutableIntStateOf(
            when {
                initial.id.isBlank() -> 0
                initial.oneTime -> 2
                initial.days.size == 7 -> 0
                else -> 1
            },
        )
    }
    val dateCal = remember {
        Calendar.getInstance().apply { if (initial.oneTime && initial.dateMillis > 0) timeInMillis = initial.dateMillis }
    }
    var dateLabel by remember { mutableStateOf(editorDateLabel(dateCal)) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.92f), shape = RoundedCornerShape(24.dp)) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(if (initial.id.isBlank()) "Новое напоминание" else "Изменить напоминание",
                    style = MaterialTheme.typography.headlineSmall)

                if (DemoData.isDemo(initial.id)) {
                    Text("Это пример без будильника. Для проверки используйте «Сейчас» в карточке дела.",
                        style = MaterialTheme.typography.bodySmall)
                }

                Text("Значок", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    ICONS.forEach { e ->
                        Box(
                            Modifier.size(52.dp).clip(CircleShape)
                                .background(if (r.icon == e) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .clickable { r = r.copy(icon = e) },
                            contentAlignment = Alignment.Center,
                        ) { ReminderSymbol(e, Modifier.size(28.dp), symbolLabel(e)) }
                    }
                }

                OutlinedTextField(r.title, { r = r.copy(title = it) }, label = { Text("Название (коротко)") },
                    placeholder = { Text("Выпить таблетки") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(r.text, { r = r.copy(text = it) }, label = { Text("Что сказать вслух") },
                    placeholder = { Text("Мама, пора выпить синюю таблетку от давления. Она лежит на кухне у чайника.") },
                    minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { speaker.speak(r.speechText()) }, enabled = r.speechText().isNotBlank()) {
                    Text("Прослушать, как прозвучит")
                }

                Text("Время", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(onClick = {
                    TimePickerDialog(ctx, { _, h, m -> r = r.copy(hour = h, minute = m) }, r.hour, r.minute, true).show()
                }) { Text(r.timeText, fontSize = 28.sp) }

                Text("Повторять", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Каждый день", "По дням", "Один раз").forEachIndexed { i, t ->
                        FilterChip(selected = mode == i, onClick = { mode = i }, label = { Text(t) })
                    }
                }
                if (mode == 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DAY_NAMES.forEachIndexed { i, d ->
                            val day = i + 1
                            FilterChip(
                                selected = day in r.days,
                                onClick = { r = r.copy(days = if (day in r.days) r.days - day else (r.days + day).sorted()) },
                                label = { Text(d) },
                            )
                        }
                    }
                }
                if (mode == 2) {
                    OutlinedButton(onClick = {
                        DatePickerDialog(ctx, { _, y, m, d ->
                            dateCal.set(y, m, d); dateLabel = editorDateLabel(dateCal)
                        }, dateCal.get(Calendar.YEAR), dateCal.get(Calendar.MONTH), dateCal.get(Calendar.DAY_OF_MONTH)).show()
                    }) { Text("📅 $dateLabel") }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Озвучивать вслух", Modifier.weight(1f))
                    Switch(checked = r.speak, onCheckedChange = { r = r.copy(speak = it) })
                }

                val candidate = finalize(r, mode, dateCal)
                val past = mode == 2 && candidate.dateMillis <= System.currentTimeMillis()
                if (mode == 1 && r.days.isEmpty()) {
                    Text("Выберите хотя бы один день недели.", color = MaterialTheme.colorScheme.error)
                } else if (past) {
                    Text("Выберите дату и время в будущем.", color = MaterialTheme.colorScheme.error)
                }
                val valid = r.title.isNotBlank() && (mode != 1 || r.days.isNotEmpty()) && !past
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Отмена") }
                    Spacer(Modifier.width(8.dp))
                    Button(enabled = valid, onClick = {
                        if (candidate.oneTime && candidate.dateMillis <= System.currentTimeMillis()) {
                            Toast.makeText(ctx, "Выберите дату и время в будущем", Toast.LENGTH_SHORT).show()
                        } else {
                            onSave(candidate)
                        }
                    }) { Text("Сохранить") }
                }
            }
        }
    }
}

private fun editorDateLabel(date: Calendar) = "${fmtDate(date.timeInMillis)} ${date.get(Calendar.YEAR)}"

private fun finalize(r: Reminder, mode: Int, date: Calendar): Reminder = when (mode) {
    0 -> r.copy(days = (1..7).toList(), dateMillis = 0L)
    1 -> r.copy(dateMillis = 0L)
    else -> {
        val c = (date.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, r.hour); set(Calendar.MINUTE, r.minute)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        r.copy(days = emptyList(), dateMillis = c.timeInMillis)
    }
}
