package com.carelink.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.carelink.app.data.Prefs
import com.carelink.app.data.Role
import com.carelink.app.sync.SyncWorker

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 1. Приёмник будильников и кнопок уведомления.
// Просто передаёт действие в ReminderFlow.
// ═══════════════════════════════════════════════════════════════════════
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(ReminderScheduler.EXTRA_ID) ?: return
        when (intent.action) {
            ReminderScheduler.ACTION_FIRE ->
                ReminderFlow.fire(context, id, intent.getIntExtra(ReminderScheduler.EXTRA_SNOOZE, 0))
            ReminderScheduler.ACTION_CONFIRM -> ReminderFlow.confirm(context, id)
            ReminderScheduler.ACTION_SNOOZE -> ReminderFlow.snooze(context, id)
            ReminderScheduler.ACTION_MISSED -> ReminderFlow.missed(context, id)
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════
// БЛОК 2. После перезагрузки или смены времени Android стирает будильники —
// восстанавливаем их из локального кэша (интернет не нужен).
// ═══════════════════════════════════════════════════════════════════════
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val p = Prefs(context)
        if (com.carelink.app.CareApp.firebaseReady && p.role != Role.CHILD) return
        ReminderScheduler.syncAll(context, p.reminders)
        ReminderScheduler.restoreFollowUps(context)
        if (com.carelink.app.CareApp.firebaseReady) SyncWorker.schedulePeriodic(context)
    }
}
