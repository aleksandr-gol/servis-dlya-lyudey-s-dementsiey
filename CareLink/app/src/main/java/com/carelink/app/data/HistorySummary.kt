package com.carelink.app.data

import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

internal data class Counts(val done: Int, val missed: Int, val snoozed: Int) {
    val percent: Int
        get() = if (done + missed == 0) 0 else (100.0 * done / (done + missed)).roundToInt()
}

internal data class HistorySummary(val today: Counts, val week: Counts)

/** Семь местных календарных дней, включая сегодняшний, по времени ответа.
 * Откладывания учитываются отдельно от окончательных ответов. */
internal fun summarizeHistory(
    events: List<ReminderEvent>,
    now: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): HistorySummary {
    val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    fun since(daysAgo: Long): Counts {
        val start = date.minusDays(daysAgo).atStartOfDay(zone).toInstant().toEpochMilli()
        val period = events.filter { it.ts in start..now }
        return Counts(
            period.count { it.status == EventStatus.CONFIRMED },
            period.count { it.status == EventStatus.MISSED },
            period.count { it.status == EventStatus.SNOOZED },
        )
    }
    return HistorySummary(today = since(0), week = since(6))
}
