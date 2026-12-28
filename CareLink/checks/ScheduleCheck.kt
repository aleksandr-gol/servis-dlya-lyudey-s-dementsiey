package com.carelink.app.reminder

import com.carelink.app.data.Reminder
import com.carelink.app.reminder.ReminderScheduler.nextTrigger
import java.time.ZonedDateTime
import java.util.TimeZone

fun main() {
    TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin"))
    val monday = ZonedDateTime.parse("2026-03-23T09:00:00+01:00[Europe/Berlin]")
    fun at(offset: Long) = monday.plusDays(offset).toInstant().toEpochMilli()
    val weekly = Reminder(days = listOf(1), hour = 9, minute = 0)
    val daily = weekly.copy(days = (1..7).toList())
    val weekdays = weekly.copy(days = (1..5).toList())
    val once = weekly.copy(days = emptyList(), dateMillis = at(1))
    check(nextTrigger(weekly, at(0) - 1) == at(0))
    check(nextTrigger(weekly, at(0)) == at(7))
    check(nextTrigger(weekly.copy(active = false), at(0) - 1) == null)
    check(nextTrigger(daily, at(0)) == at(1))
    check(nextTrigger(weekdays, at(4)) == at(7))
    check(nextTrigger(once, at(0)) == at(1))
    check(nextTrigger(once, at(1)) == null)
    check(nextTrigger(weekly.copy(days = listOf(7)), at(4)) == at(6))
    println("Schedule checks passed, including weekly recurrence across DST.")
}
