package com.sanzenkai.mangatracker.notifications

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sanzenkai.mangatracker.MangaTrackerApplication
import java.io.IOException
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first

class PendingChapterNotificationDeliveryWorker(
    appContext: android.content.Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as? MangaTrackerApplication)?.container
            ?: return Result.failure()

        return try {
            val quietHours = container.libraryPreferencesRepository.observeQuietHours().first()
            val delayMillis = quietHours.delayUntilEndMillis(ZonedDateTime.now())
            if (delayMillis > 0L) {
                container.pendingChapterNotificationScheduler.schedulePendingDelivery(delayMillis)
                return Result.success()
            }
            container.pendingChapterNotificationDelivery.deliverAllPending()
            Result.success()
        } catch (error: SQLiteException) {
            Log.w(TAG, "Could not load or deliver pending chapter notifications.", error)
            Result.retry()
        } catch (error: IOException) {
            Log.w(TAG, "Could not load notification preferences for pending delivery.", error)
            Result.retry()
        } catch (error: IllegalStateException) {
            Log.w(TAG, "Pending chapter notifications could not be delivered.", error)
            Result.retry()
        }
    }

    private companion object {
        const val TAG = "PendingChapterDelivery"
    }
}
