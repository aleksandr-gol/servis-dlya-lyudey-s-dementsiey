package com.carelink.app

import android.app.Application
import com.carelink.app.data.Prefs
import com.carelink.app.data.Role
import com.carelink.app.reminder.Notifications
import com.carelink.app.sync.SyncWorker
import com.google.firebase.FirebaseApp

// ═══════════════════════════════════════════════════════════════════════
// БЛОК: Класс приложения — создаёт каналы уведомлений, проверяет,
// настроен ли Firebase, и, если это детское устройство, включает
// периодическую синхронизацию.
// ═══════════════════════════════════════════════════════════════════════
class CareApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        firebaseReady = runCatching { FirebaseApp.getApps(this).isNotEmpty() }.getOrDefault(false)
        if (!firebaseReady) {
            com.carelink.app.data.LocalStore.initialize(this)
            val p = Prefs(this)
            p.familyId = com.carelink.app.data.LocalStore.FAMILY_ID
            com.carelink.app.reminder.ReminderScheduler.syncAll(this, com.carelink.app.data.LocalStore.reminders.value)
        }
        if (firebaseReady && Prefs(this).role == Role.CHILD) SyncWorker.schedulePeriodic(this)
    }

    companion object {
        /** false — в проект не добавлен google-services.json */
        var firebaseReady = false
            private set
    }
}
