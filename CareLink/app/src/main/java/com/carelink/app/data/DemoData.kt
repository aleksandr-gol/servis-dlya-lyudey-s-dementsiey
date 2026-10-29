package com.carelink.app.data

import java.util.Calendar

/** Примеры для демонстрации интерфейса; идентификаторы позволяют удалить их отдельно. */
object DemoData {
    private const val PREFIX = "demo_v1_"
    fun isDemo(id: String) = id.startsWith(PREFIX)

    fun reminders(): List<Reminder> = listOf(
        Triple("Стакан воды", "💧", 8 to 0),
        Triple("Умыться и почистить зубы", "🦷", 8 to 30),
        Triple("Позавтракать", "🍽️", 9 to 0),
        Triple("Послушать любимую музыку", "🎵", 10 to 30),
        Triple("Небольшая прогулка", "🚶", 11 to 0),
        Triple("Пообедать", "🍲", 13 to 0),
        Triple("Полистать семейный альбом", "📖", 15 to 0),
        Triple("Позвонить близким", "📞", 17 to 0),
        Triple("Поужинать", "🍽️", 19 to 0),
        Triple("Подготовиться ко сну", "😴", 21 to 30),
    ).mapIndexed { i, (title, icon, time) -> Reminder(
        id = "$PREFIX$i", title = "$title · пример", text = title, icon = icon,
        hour = time.first, minute = time.second, days = (1..7).toList(),
        // Примеры видны в расписании, но не создают будильников (см. ReminderScheduler).
        active = true, speak = true,
    ) }

    fun events(now: Long = System.currentTimeMillis()): List<ReminderEvent> = buildList {
        for (day in 0..6) {
            reminders().forEachIndexed { index, r ->
                val at = Calendar.getInstance().apply {
                    timeInMillis = now
                    add(Calendar.DAY_OF_YEAR, -day)
                    set(Calendar.HOUR_OF_DAY, r.hour); set(Calendar.MINUTE, r.minute)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                // История никогда не содержит ответов из будущего.
                if (at + 12 * 60_000L <= now) {
                    val missed = (day + index) % 9 == 0
                    val snoozed = !missed && (day + index) % 4 == 0
                    if (snoozed) add(ReminderEvent(
                        id = "${PREFIX}${day}_${index}_snooze", reminderId = r.id,
                        title = r.title, icon = r.icon, status = EventStatus.SNOOZED,
                        ts = at + 60_000L, snoozeCount = 1, scheduledTime = r.timeText,
                    ))
                    add(ReminderEvent(
                        id = "${PREFIX}${day}_${index}_final", reminderId = r.id,
                        title = r.title, icon = r.icon,
                        status = if (missed) EventStatus.MISSED else EventStatus.CONFIRMED,
                        ts = at + (if (snoozed) 12 else 3) * 60_000L,
                        snoozeCount = if (snoozed) 1 else 0, scheduledTime = r.timeText,
                    ))
                }
            }
        }
    }.sortedByDescending { it.ts }
}
