package com.sanzenkai.mangatracker.data.backup

import android.app.Application
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE, application = Application::class)
class WorkManagerAutomaticBackupSchedulerTest {
    @Test
    fun keepsOneWeeklyBackupWorkRequestAndCanCancelIt() {
        val context = RuntimeEnvironment.getApplication()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val workManager = WorkManager.getInstance(context)
        val scheduler = WorkManagerAutomaticBackupScheduler(context)

        scheduler.ensureWeeklyBackup()
        scheduler.ensureWeeklyBackup()

        val work = workManager
            .getWorkInfosForUniqueWork(
                WorkManagerAutomaticBackupScheduler.UNIQUE_WEEKLY_AUTOMATIC_BACKUP,
            )
            .get()
        assertEquals(1, work.size)
        assertTrue(work.single().tags.contains(
            WorkManagerAutomaticBackupScheduler.TAG_WEEKLY_AUTOMATIC_BACKUP,
        ))
        assertEquals(
            TimeUnit.DAYS.toMillis(7),
            scheduler.weeklyBackupRequest().workSpec.intervalDuration,
        )

        scheduler.cancelWeeklyBackup()

        assertEquals(
            WorkInfo.State.CANCELLED,
            workManager.getWorkInfosForUniqueWork(
                WorkManagerAutomaticBackupScheduler.UNIQUE_WEEKLY_AUTOMATIC_BACKUP,
            ).get().single().state,
        )
    }
}
