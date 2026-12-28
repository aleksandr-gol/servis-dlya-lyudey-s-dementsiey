package com.carelink.app.data

import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone

fun main() {
    val berlin = ZoneId.of("Europe/Berlin")
    TimeZone.setDefault(TimeZone.getTimeZone(berlin))
    val now = ZonedDateTime.of(2026, 3, 30, 22, 0, 0, 0, berlin)
    val tick = now.toInstant().toEpochMilli()
    val midnight = now.toLocalDate().atStartOfDay(berlin)
    val start = midnight.minusDays(6).toInstant().toEpochMilli()
    val today = midnight.toInstant().toEpochMilli()
    fun event(time: Long, status: String) = ReminderEvent(ts = time, status = status)
    val rows = listOf(
        event(start - 1, EventStatus.MISSED),
        event(start, EventStatus.CONFIRMED),
        event(today - 1, EventStatus.MISSED),
        event(today, EventStatus.SNOOZED),
        event(tick, EventStatus.CONFIRMED),
        event(tick + 1, EventStatus.MISSED),
    )
    val summary = summarizeHistory(rows, tick)
    check(summary.today == Counts(1, 0, 1))
    check(summary.week == Counts(2, 1, 1))
    check(summary.week.percent == 67)
    check(summary.today.percent == 100)
    check(summarizeHistory(emptyList(), tick).week.percent == 0)
    check(summarizeHistory(listOf(event(tick, EventStatus.SNOOZED)), tick).week.percent == 0)
    val examples = DemoData.events(tick)
    val demo = summarizeHistory(examples, tick)
    check(demo.week == Counts(62, 8, 16)) { demo }
    check(demo.week.percent == 89)
    check(demo.today == Counts(8, 2, 2))
    check(summarizeHistory(examples + rows, tick).week == Counts(64, 9, 17))
    check(summarizeHistory(examples, now.plusDays(7).toInstant().toEpochMilli()).week == Counts(0, 0, 0))
    println("History checks passed, including demo events, midnight boundaries and DST.")
}
