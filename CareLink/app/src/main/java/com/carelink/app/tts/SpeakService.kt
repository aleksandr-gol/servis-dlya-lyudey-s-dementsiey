package com.carelink.app.tts

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.carelink.app.R
import com.carelink.app.reminder.Notifications

// ═══════════════════════════════════════════════════════════════════════
// Сервис озвучивания напоминаний.
// Будильник может сработать, когда приложение закрыто и экран погашен —
// короткий foreground-сервис гарантирует, что текст будет произнесён до конца.
// После окончания речи сервис сам останавливается.
// ═══════════════════════════════════════════════════════════════════════
class SpeakService : Service() {
    private var speaker: Speaker? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // БЛОК 1. Обязательное уведомление foreground-сервиса
        val n = NotificationCompat.Builder(this, Notifications.CH_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Озвучиваю напоминание")
            .setSilent(true)
            .build()
        ServiceCompat.startForeground(
            this, 4242, n,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
        )

        // БЛОК 2. Произносим текст и останавливаемся
        val text = intent?.getStringExtra(EXTRA_TEXT)
        if (text.isNullOrBlank()) { stopSelf(); return START_NOT_STICKY }
        val s = speaker ?: Speaker(this, alarmStream = true) { stopSelf() }.also { speaker = it }
        s.speak(text)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        speaker?.shutdown()
        speaker = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // БЛОК 3. Запуск / остановка из любого места приложения
    companion object {
        private const val EXTRA_TEXT = "text"

        fun start(ctx: Context, text: String) {
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, SpeakService::class.java).putExtra(EXTRA_TEXT, text))
            } catch (e: Exception) {
                Log.w("SpeakService", "Не удалось запустить озвучивание", e)
            }
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, SpeakService::class.java))
        }
    }
}
