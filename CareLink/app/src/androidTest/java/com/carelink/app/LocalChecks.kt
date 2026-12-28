package com.carelink.app

import android.app.*
import android.content.*
import android.os.Bundle
import com.carelink.app.data.*
import com.carelink.app.reminder.*
import java.util.Calendar

/** Only runs against the separate -PlocalQa installation. */
class LocalChecks : Instrumentation() {
    private var mode = ""
    override fun onCreate(arguments: Bundle?) {
        mode = arguments?.getString("mode") ?: "checks"
        start()
    }
    override fun onStart() {
        waitForIdleSync()
        val ctx = targetContext
        val result = runCatching {
            check(ctx.packageName == "com.carelink.app.qa")
            val am = ctx.getSystemService(AlarmManager::class.java)
            val p = Prefs(ctx)
            val id = "qa-$mode"
            val r = Reminder(id = id, title = "Проверка $mode", text = "Выпейте воды", dateMillis = System.currentTimeMillis() + if (mode == "boot") 120000 else 12000)
            when(mode) {
                "background", "locked", "reboot", "miss", "boot" -> {
                    LocalStore.updateFamily(mapOf("snoozeMinutes" to 1, "missAfterMinutes" to 1, "maxSnoozes" to 1))
                    LocalStore.saveReminder(r)
                    check(am.nextAlarmClock?.triggerTime == r.dateMillis)
                }
                "intents" -> {
                    var sent: Intent? = null
                    val capture = object : ContextWrapper(ctx) {
                        override fun startActivity(intent: Intent) { sent = intent }
                    }
                    val phone = LocalStore.family.value!!.parentPhone
                    check(phone == "5550100")
                    com.carelink.app.util.Comm.call(capture, phone)
                    check(sent?.action == Intent.ACTION_CALL && sent?.dataString == "tel:$phone")
                    com.carelink.app.util.Comm.sms(capture, phone)
                    check(sent?.action == Intent.ACTION_SENDTO && sent?.dataString == "smsto:$phone")
                }
                "verify" -> {
                    val events = LocalStore.events.value
                    fun statuses(key: String) = events.filter { it.reminderId == key }.map { it.status }
                    check(statuses("qa-background").take(2) == listOf(EventStatus.CONFIRMED, EventStatus.SNOOZED))
                    check(statuses("qa-reboot").take(2) == listOf(EventStatus.MISSED, EventStatus.SNOOZED))
                    check(p.pendingCount("qa-reboot") == null)
                }
                "checks" -> {
                    val original = LocalProfiles.activeId(ctx)
                    val pin = LocalStore.family.value!!.exitPin
                    val count = LocalStore.reminders.value.size
                    val label = "Test " + System.currentTimeMillis()
                    check(LocalProfiles.open(ctx, null, label, "1234") == null)
                    check(LocalStore.reminders.value.isEmpty())
                    val fresh = LocalProfiles.activeId(ctx)
                    LocalStore.updateFamily(mapOf("speechRate" to 1.15, "fontScale" to 1.45, "parentPhone" to "5550100"))
                    check(Prefs(ctx).speechRate == 1.15f && Prefs(ctx).fontScale == 1.45f)
                    LocalStore.saveReminder(r)
                    check(am.nextAlarmClock?.triggerTime == r.dateMillis)
                    LocalStore.saveReminder(r.copy(title="edit",active=false))
                    check(am.nextAlarmClock == null && Prefs(ctx).reminders.single().title=="edit")
                    val daily = r.copy(days=(1..7).toList())
                    LocalStore.saveReminder(daily)
                    check(am.nextAlarmClock?.triggerTime == ReminderScheduler.nextTrigger(daily))
                    val weekly = r.copy(days=listOf(1))
                    LocalStore.saveReminder(weekly)
                    check(Calendar.getInstance().apply {timeInMillis=am.nextAlarmClock!!.triggerTime}.get(Calendar.DAY_OF_WEEK) == Calendar.MONDAY)
                    check(LocalProfiles.open(ctx, original, "", "wrong") != null)
                    LocalConversation(ctx).apply {send(Role.PARENT,"Hello");send(Role.CHILD,"OK")}
                    check(LocalProfiles.open(ctx, original, "", pin) == null)
                    check(LocalStore.reminders.value.size == count && am.nextAlarmClock == null)
                    check(LocalConversation(ctx).records().length()==0)
                    check(LocalProfiles.open(ctx, fresh, "", "1234") == null)
                    check(LocalConversation(ctx).records().length()==2 && am.nextAlarmClock != null)
                    LocalStore.deleteReminder(id)
                    check(am.nextAlarmClock == null && Prefs(ctx).reminders.isEmpty())
                    check(LocalStore.family.value!!.parentPhone=="5550100")
                }
                else -> error("unknown mode")
            }
            // Instrumentation exits abruptly. Await outstanding SharedPreferences writes.
            LocalProfiles.preferences(ctx,"carelink_local").edit().commit()
            LocalProfiles.preferences(ctx,"carelink").edit().commit()
            "PASS $mode"
        }.getOrElse { it.stackTraceToString() }
        finish(if (result.startsWith("PASS")) -1 else 0, Bundle().apply { putString("stream",result) })
    }
}
