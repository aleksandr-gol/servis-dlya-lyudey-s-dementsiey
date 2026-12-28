package com.carelink.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.carelink.app.data.Prefs
import com.carelink.app.data.Reminder
import com.carelink.app.ui.MainActivity
import java.util.Calendar

// ═══════════════════════════════════════════════════════════════════════
// Планировщик будильников (работает на детском устройстве).
// Для каждого напоминания есть три вида будильников:
//   fire   — регулярное срабатывание по расписанию;
//   snooze — повтор после «Напомнить позже»;
//   missed — проверка: если за N минут не подтвердили → «пропущено».
// Тип различается через data-URI, поэтому будильники не перезаписывают друг друга.
// ═══════════════════════════════════════════════════════════════════════
object ReminderScheduler {
    const val ACTION_FIRE = "com.carelink.app.FIRE"
    const val ACTION_MISSED = "com.carelink.app.MISSED"
    const val ACTION_CONFIRM = "com.carelink.app.CONFIRM"
    const val ACTION_SNOOZE = "com.carelink.app.SNOOZE"
    const val EXTRA_ID = "reminder_id"
    const val EXTRA_SNOOZE = "snooze_count"
    private const val CATCH_UP_MS = 10 * 60_000L

    // ─────────────────────────────────────────────────────────────────
    // БЛОК 1. Расчёт ближайшего срабатывания по дням недели.
    // ─────────────────────────────────────────────────────────────────
    fun nextTrigger(r: Reminder, now: Long = System.currentTimeMillis()): Long? {
        if (!r.active) return null
        if (r.oneTime) return r.dateMillis.takeIf { it > now }
        val cal = Calendar.getInstance()
        for (offset in 0..7) {
            cal.timeInMillis = now
            cal.add(Calendar.DAY_OF_YEAR, offset)
            cal.set(Calendar.HOUR_OF_DAY, r.hour)
            cal.set(Calendar.MINUTE, r.minute)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val dow = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1 // Пн=1 … Вс=7
            if (dow in r.days && cal.timeInMillis > now) return cal.timeInMillis
        }
        return null
    }

    // ─────────────────────────────────────────────────────────────────
    // БЛОК 2. Вспомогательные методы для Intent / PendingIntent / AlarmManager.
    // setAlarmClock — самый надёжный тип: не откладывается режимом Doze.
    // ─────────────────────────────────────────────────────────────────
    fun intent(ctx: Context, action: String, kind: String, id: String): Intent =
        Intent(ctx, ReminderReceiver::class.java)
            .setAction(action)
            .setData(Uri.parse("carelink://$kind/$id"))
            .putExtra(EXTRA_ID, id)

    fun broadcast(ctx: Context, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(ctx, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun alarmManager(ctx: Context) = ctx.getSystemService(AlarmManager::class.java)

    private fun canExact(ctx: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager(ctx).canScheduleExactAlarms()

    private fun setAlarmClock(ctx: Context, at: Long, pi: PendingIntent) {
        val am = alarmManager(ctx)
        if (canExact(ctx)) {
            val show = PendingIntent.getActivity(
                ctx, 1, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun setQuiet(ctx: Context, at: Long, pi: PendingIntent) {
        val am = alarmManager(ctx)
        if (canExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun cancel(ctx: Context, intent: Intent) = alarmManager(ctx).cancel(broadcast(ctx, intent))

    // ─────────────────────────────────────────────────────────────────
    // БЛОК 3. Постановка и отмена будильников.
    // ─────────────────────────────────────────────────────────────────
    fun scheduleNext(ctx: Context, r: Reminder) {
        val fire = intent(ctx, ACTION_FIRE, "fire", r.id)
        cancel(ctx, fire)
        val now = System.currentTimeMillis()
        var at = nextTrigger(r, now)
        // Однократное напоминание «опоздало» (телефон был без сети) — покажем сразу
        if (at == null && r.active && r.oneTime &&
            r.dateMillis in (now - CATCH_UP_MS)..now && !Prefs(ctx).wasFired(r.id)
        ) at = now + 2_000
        if (at != null) setAlarmClock(ctx, at, broadcast(ctx, fire))
    }

    fun scheduleSnooze(ctx: Context, id: String, count: Int, at: Long) {
        val i = intent(ctx, ACTION_FIRE, "snooze", id).putExtra(EXTRA_SNOOZE, count)
        setAlarmClock(ctx, at, broadcast(ctx, i))
    }

    fun scheduleMissedCheck(ctx: Context, id: String, at: Long) =
        setQuiet(ctx, at, broadcast(ctx, intent(ctx, ACTION_MISSED, "missed", id)))

    /** Снять «хвосты» после ответа: повтор и проверку пропуска */
    fun cancelFollowUps(ctx: Context, id: String) {
        cancel(ctx, intent(ctx, ACTION_FIRE, "snooze", id))
        cancel(ctx, intent(ctx, ACTION_MISSED, "missed", id))
    }

    fun cancelAll(ctx: Context, id: String) {
        cancel(ctx, intent(ctx, ACTION_FIRE, "fire", id))
        cancelFollowUps(ctx, id)
    }

    // ─────────────────────────────────────────────────────────────────
    // БЛОК 4. Полная синхронизация со списком из облака:
    // сохраняет кэш, снимает будильники удалённых/выключенных напоминаний
    // и переставляет будильники всех активных.
    // ─────────────────────────────────────────────────────────────────
    fun syncAll(ctx: Context, reminders: List<Reminder>) {
        val p = Prefs(ctx)
        p.reminders = reminders
        val ids = reminders.map { it.id }.toSet()
        (p.scheduledIds - ids).forEach { dropReminder(ctx, p, it) }
        reminders.forEach { r ->
            if (r.active && !com.carelink.app.data.DemoData.isDemo(r.id)) scheduleNext(ctx, r) else dropReminder(ctx, p, r.id)
        }
        p.scheduledIds = ids
    }

    // Android removes pending alarms on reboot. Recreate the current phase only.
    fun restoreFollowUps(ctx: Context) {
        val p = Prefs(ctx)
        val now = System.currentTimeMillis()
        for (r in p.reminders) {
            val count = p.pendingCount(r.id) ?: continue
            val due = p.deadline(r.id)
            when {
                due < 0 -> scheduleSnooze(ctx, r.id, count, maxOf(-due, now + 1000))
                due == 0L -> {
                    val fallback = now + p.missAfterMinutes * 60_000L
                    p.setPending(r.id, count, fallback)
                    scheduleMissedCheck(ctx, r.id, fallback)
                }
                due <= now -> ReminderFlow.missed(ctx, r.id)
                else -> {
                    scheduleMissedCheck(ctx, r.id, due)
                    Notifications.showReminder(ctx, r, count < p.maxSnoozes, p.snoozeMinutes)
                }
            }
        }
    }

    private fun dropReminder(ctx: Context, p: Prefs, id: String) {
        cancelAll(ctx, id)
        p.removePending(id)
        Notifications.cancel(ctx, id)
    }
}
