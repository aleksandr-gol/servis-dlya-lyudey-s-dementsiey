package com.carelink.app.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.carelink.app.data.Prefs
import com.carelink.app.data.Repo
import com.carelink.app.data.Role
import com.carelink.app.reminder.ReminderScheduler
import java.util.concurrent.TimeUnit

// ═══════════════════════════════════════════════════════════════════════
// Фоновая синхронизация детского устройства.
// Загружает напоминания и настройки из облака, переставляет будильники
// и отмечает «был в сети». Запускается:
//   • каждые 15 минут (страховка);
//   • сразу, когда родитель меняет напоминания (push "sync").
// ═══════════════════════════════════════════════════════════════════════
class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val p = Prefs(applicationContext)
        if (p.role != Role.CHILD) return Result.success()
        val fid = p.familyId ?: return Result.success()
        return try {
            Repo.fetchFamily(fid)?.let { p.saveFamily(it) }
            ReminderScheduler.syncAll(applicationContext, Repo.fetchReminders(fid))
            Repo.touchChild(fid)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedulePeriodic(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                "sync", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setConstraints(network).build(),
            )
        }

        fun runNow(ctx: Context) {
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                "sync-now", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(network).build(),
            )
        }

        fun cancelAll(ctx: Context) {
            WorkManager.getInstance(ctx).cancelUniqueWork("sync")
            WorkManager.getInstance(ctx).cancelUniqueWork("sync-now")
        }
    }
}
