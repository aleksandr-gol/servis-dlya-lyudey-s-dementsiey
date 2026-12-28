package com.carelink.app.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.carelink.app.R
import com.carelink.app.data.Reminder
import com.carelink.app.ui.MainActivity
import com.carelink.app.ui.alert.ReminderAlertActivity

// ═══════════════════════════════════════════════════════════════════════
// Уведомления.
// БЛОК 1 — каналы; БЛОК 2 — напоминание с кнопками «Сделано» / «Позже»
// и полноэкранным окном; БЛОК 3 — информационные (чат, тревоги для родителя).
// ═══════════════════════════════════════════════════════════════════════
object Notifications {
    const val CH_REMINDERS = "reminders"
    const val CH_INFO = "info"
    const val CH_SERVICE = "service"

    // ── БЛОК 1. Каналы ──
    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_REMINDERS, "Напоминания", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Напоминания с кнопками подтверждения"
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_INFO, "Сообщения и тревоги", NotificationManager.IMPORTANCE_HIGH),
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_SERVICE, "Озвучивание", NotificationManager.IMPORTANCE_LOW),
        )
    }

    fun notifId(id: String) = id.hashCode()

    private fun canPost(ctx: Context) =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    // ── БЛОК 2. Уведомление-напоминание ──
    @SuppressLint("MissingPermission")
    fun showReminder(ctx: Context, r: Reminder, canSnooze: Boolean, snoozeMinutes: Int) {
        if (!canPost(ctx)) return
        val open = PendingIntent.getActivity(
            ctx, notifId(r.id),
            Intent(ctx, ReminderAlertActivity::class.java)
                .putExtra(ReminderScheduler.EXTRA_ID, r.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val confirm = ReminderScheduler.broadcast(
            ctx, ReminderScheduler.intent(ctx, ReminderScheduler.ACTION_CONFIRM, "confirm", r.id),
        )
        val snooze = ReminderScheduler.broadcast(
            ctx, ReminderScheduler.intent(ctx, ReminderScheduler.ACTION_SNOOZE, "snoozeBtn", r.id),
        )
        val b = NotificationCompat.Builder(ctx, CH_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("${r.icon} ${r.title}")
            .setContentText(r.speechText())
            .setStyle(NotificationCompat.BigTextStyle().bigText(r.speechText()))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .addAction(0, "✅ Сделано", confirm)
        if (canSnooze) b.addAction(0, "⏰ Через $snoozeMinutes мин", snooze)
        NotificationManagerCompat.from(ctx).notify(notifId(r.id), b.build())
    }

    fun cancel(ctx: Context, id: String) = NotificationManagerCompat.from(ctx).cancel(notifId(id))

    // ── БЛОК 3. Информационные уведомления ──
    @SuppressLint("MissingPermission")
    fun showInfo(ctx: Context, title: String, body: String) {
        if (!canPost(ctx)) return
        val open = PendingIntent.getActivity(
            ctx, 2, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, CH_INFO)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        NotificationManagerCompat.from(ctx).notify((title + body).hashCode(), n)
    }
}
