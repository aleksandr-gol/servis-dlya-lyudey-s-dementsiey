package com.carelink.app.ui.parent

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.carelink.app.ui.common.ReminderSymbol
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carelink.app.data.EventStatus
import com.carelink.app.data.ReminderEvent
import com.carelink.app.data.Repo
import com.carelink.app.ui.common.EmptyHint
import com.carelink.app.ui.common.NatureHeading
import com.carelink.app.ui.theme.CareColors
import com.carelink.app.util.fmtDateTime
import com.carelink.app.data.summarizeHistory
import kotlinx.coroutines.delay

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 1. Вкладка «История»: сводка за сегодня
// (выполнено / отложено / пропущено) и журнал всех ответов.
// ═══════════════════════════════════════════════════════════════════════
@Composable
fun HistoryTab(fid: String) {
    val events by remember(fid) { Repo.eventsFlow(fid) }.collectAsState(initial = emptyList())
    // Обновляем границы суток, даже если на экране не появилось новых ответов.
    val now by produceState(System.currentTimeMillis(), events) {
        while (true) {
            value = System.currentTimeMillis()
            delay(60_000L - value % 60_000L)
        }
    }
    val (today, week) = summarizeHistory(events, now)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { NatureHeading("История", "Каждый шаг\nимеет значение.", "Выполнение дел и ответы на напоминания") }
        if (events.any { com.carelink.app.data.DemoData.isDemo(it.id) }) {
            item { Text("Включены демонстрационные данные · записи помечены «пример»", style = MaterialTheme.typography.bodySmall) }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("За последние 7 дней", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${week.percent}% выполнено", style = MaterialTheme.typography.headlineMedium, color = CareColors.Done)
                    LinearProgressIndicator(progress = { week.percent / 100f }, modifier = Modifier.fillMaxWidth())
                    Text("Выполнено: ${week.done} · Пропущено: ${week.missed}")
                    Text("Откладываний: ${week.snoozed}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Сегодня", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Stat("✅", today.done, "выполнено")
                        Stat("⏰", today.snoozed, "отложено")
                        Stat("⚠️", today.missed, "пропущено")
                    }
                }
            }
        }
        if (events.isEmpty()) {
            item { EmptyHint("История пуста", "Здесь появятся ответы подопечного на напоминания.") }
        }
        items(events, key = { it.id }) { EventRow(it) }
    }
}

@Composable
private fun Stat(emoji: String, count: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        ReminderSymbol(emoji, Modifier.size(24.dp)); Text("$count", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 2. Строка журнала с цветом статуса.
// ═══════════════════════════════════════════════════════════════════════
@Composable
private fun EventRow(e: ReminderEvent) {
    val (label, color) = when (e.status) {
        EventStatus.CONFIRMED -> "Выполнено" to CareColors.Done
        EventStatus.SNOOZED -> "Отложено (${e.snoozeCount})" to Color(0xFF9A6A00)
        else -> "Пропущено" to CareColors.Missed
    }
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ReminderSymbol(e.icon, Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(e.title, style = MaterialTheme.typography.titleSmall)
                Text("по плану ${e.scheduledTime} · ответ ${fmtDateTime(e.ts)}", style = MaterialTheme.typography.bodySmall)
            }
            Text(label, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
        }
    }
}
