package com.carelink.app.sync

import com.carelink.app.data.Prefs
import com.carelink.app.data.Repo
import com.carelink.app.data.Role
import com.carelink.app.reminder.Notifications
import com.carelink.app.tts.SpeakService
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

// ═══════════════════════════════════════════════════════════════════════
// Приём push-сообщений от облачных функций.
// Типы (поле data.type):
//   sync    — родитель изменил напоминания → детское устройство синхронизируется;
//   message — новое сообщение в чате (ребёнку ещё и зачитывается вслух);
//   alert   — тревога для родителя (пропуск, SOS);
//   info    — обычная информация (например, «выполнено»).
// ═══════════════════════════════════════════════════════════════════════
class PushService : FirebaseMessagingService() {

    // БЛОК 1. Токен устройства меняется → сохраняем его в документе семьи
    override fun onNewToken(token: String) {
        val p = Prefs(this)
        val fid = p.familyId ?: return
        val field = if (p.role == Role.CHILD) "childFcmToken" else "parentFcmToken"
        Repo.updateFamily(fid, mapOf(field to token))
    }

    // БЛОК 2. Обработка входящего push
    override fun onMessageReceived(message: RemoteMessage) {
        val d = message.data
        val title = d["title"] ?: "Рядом"
        val body = d["body"].orEmpty()
        when (d["type"]) {
            "sync" -> SyncWorker.runNow(this)
            "message" -> {
                Notifications.showInfo(this, title, body)
                if (Prefs(this).role == Role.CHILD) SpeakService.start(this, "Новое сообщение. $body")
            }
            else -> Notifications.showInfo(this, title, body)
        }
    }
}
