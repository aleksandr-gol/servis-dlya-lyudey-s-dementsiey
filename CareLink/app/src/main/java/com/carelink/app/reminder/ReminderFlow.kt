package com.carelink.app.reminder

import android.content.Context
import com.carelink.app.data.EventStatus
import com.carelink.app.data.Prefs
import com.carelink.app.data.Reminder
import com.carelink.app.data.ReminderEvent
import com.carelink.app.data.Repo
import com.carelink.app.tts.SpeakService

// ═══════════════════════════════════════════════════════════════════════
// Жизненный цикл одного срабатывания напоминания:
//
//   fire ──► [ждёт ответа] ──► «Сделано»  → CONFIRMED (родителю push)
//                          ├─► «Позже»    → SNOOZED, повтор через N минут
//                          └─► нет ответа → MISSED (родителю SMS + email + push)
//
// Вызывается из BroadcastReceiver, полноэкранного окна и детского экрана.
// ═══════════════════════════════════════════════════════════════════════
object ReminderFlow {

    // ─────────────────────────────────────────────────────────────────
    // БЛОК 1. Напоминание сработало: уведомление, озвучка, таймер пропуска.
    // ─────────────────────────────────────────────────────────────────
    fun fire(ctx: Context, id: String, snoozeCount: Int) {
        val p = Prefs(ctx)
        val r = p.reminders.firstOrNull { it.id == id } ?: return
        if (!r.active) return
        if (snoozeCount > 0 && (p.pendingCount(id) != snoozeCount || p.deadline(id) >= 0)) return
        if (snoozeCount == 0) {
            ReminderScheduler.cancelFollowUps(ctx, id)
            if (r.oneTime) p.markFired(id)
            ReminderScheduler.scheduleNext(ctx, r) // сразу ставим следующее по расписанию
        }
        val due = System.currentTimeMillis() + p.missAfterMinutes * 60_000L
        p.setPending(id, snoozeCount, due)
        Notifications.showReminder(ctx, r, canSnooze = snoozeCount < p.maxSnoozes, snoozeMinutes = p.snoozeMinutes)
        if (r.speak) SpeakService.start(ctx, buildSpeech(r, p))
        ReminderScheduler.scheduleMissedCheck(ctx, id, due)
    }

    /** Текст для озвучивания: обращение по имени + само напоминание + подсказка */
    fun buildSpeech(r: Reminder, p: Prefs): String {
        val hello = p.childName.takeIf { it.isNotBlank() }?.let { "$it, " } ?: ""
        return "${hello}напоминание. ${r.speechText()}. Когда сделаете, нажмите зелёную кнопку «Сделано»."
    }

    // ─────────────────────────────────────────────────────────────────
    // БЛОК 2. Подтверждение «Сделано» (в текущий момент).
    // ─────────────────────────────────────────────────────────────────
    fun confirm(ctx: Context, id: String) {
        val p = Prefs(ctx)
        val count = p.pendingCount(id) ?: return
        p.removePending(id)
        ReminderScheduler.cancelFollowUps(ctx, id)
        Notifications.cancel(ctx, id)
        SpeakService.stop(ctx)
        log(ctx, id, EventStatus.CONFIRMED, count)
    }

    // ─────────────────────────────────────────────────────────────────
    // БЛОК 3. «Напомнить позже» — подтверждение через время.
    // Лимит откладываний задаёт родитель.
    // ─────────────────────────────────────────────────────────────────
    fun snooze(ctx: Context, id: String) {
        val p = Prefs(ctx)
        val count = p.pendingCount(id) ?: return
        if (p.deadline(id) < 0 || count >= p.maxSnoozes) return
        val next = count + 1
        val due = System.currentTimeMillis() + p.snoozeMinutes * 60_000L
        p.setPending(id, next, -due)
        ReminderScheduler.cancelFollowUps(ctx, id)
        Notifications.cancel(ctx, id)
        SpeakService.stop(ctx)
        ReminderScheduler.scheduleSnooze(ctx, id, next, due)
        log(ctx, id, EventStatus.SNOOZED, next)
    }

    // ─────────────────────────────────────────────────────────────────
    // БЛОК 4. Время вышло, ответа нет → пропуск.
    // Событие MISSED в облаке запускает SMS и письмо родителю.
    // ─────────────────────────────────────────────────────────────────
    fun missed(ctx: Context, id: String) {
        val p = Prefs(ctx)
        if (p.deadline(id) < 0) return
        val count = p.pendingCount(id) ?: return
        p.removePending(id)
        Notifications.cancel(ctx, id)
        SpeakService.stop(ctx)
        log(ctx, id, EventStatus.MISSED, count)
    }

    fun isPending(ctx: Context, id: String) = Prefs(ctx).pendingCount(id) != null

    private fun log(ctx: Context, id: String, status: String, count: Int) {
        val p = Prefs(ctx)
        val fid = p.familyId ?: return
        val r = p.reminders.firstOrNull { it.id == id }
        Repo.logEvent(
            fid,
            ReminderEvent(
                reminderId = id, title = r?.title.orEmpty(), icon = r?.icon.orEmpty(),
                status = status, ts = System.currentTimeMillis(), snoozeCount = count,
                scheduledTime = r?.timeText.orEmpty(),
            ),
        )
    }
}
