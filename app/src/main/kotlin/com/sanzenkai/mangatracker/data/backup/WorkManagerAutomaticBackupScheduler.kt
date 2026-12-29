package com.sanzenkai.mangatracker.data.backup

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

class WorkManagerAutomaticBackupScheduler(
    context: Context,
) : AutomaticBackupScheduler {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    override fun ensureWeeklyBackup() {
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WEEKLY_AUTOMATIC_BACKUP,
            ExistingPeriodicWorkPolicy.UPDATE,
            weeklyBackupRequest(),
        )
    }

    internal fun weeklyBackupRequest() =
        PeriodicWorkRequestBuilder<AutomaticBackupWorker>(
            BACKUP_INTERVAL_DAYS,
            TimeUnit.DAYS,
        )
            .addTag(TAG_WEEKLY_AUTOMATIC_BACKUP)
            .build()

    override fun cancelWeeklyBackup() {
        workManager.cancelUniqueWork(UNIQUE_WEEKLY_AUTOMATIC_BACKUP)
    }

    companion object {
        const val UNIQUE_WEEKLY_AUTOMATIC_BACKUP = "manga-tracker-weekly-automatic-backup"
        const val TAG_WEEKLY_AUTOMATIC_BACKUP = "manga-tracker-automatic-backup"
        const val BACKUP_INTERVAL_DAYS = 7L
    }
}
