package com.sanzenkai.mangatracker.data.backup

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sanzenkai.mangatracker.MangaTrackerApplication
import java.io.IOException
import kotlinx.coroutines.CancellationException
import org.json.JSONException

class AutomaticBackupWorker(
    appContext: android.content.Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as? MangaTrackerApplication)?.container
            ?: return Result.failure()
        return try {
            container.automaticBackupManager.runWeeklyBackup()
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: IOException) {
            logFailure(error)
        } catch (error: SecurityException) {
            logFailure(error)
        } catch (error: SQLiteException) {
            logFailure(error)
        } catch (error: JSONException) {
            logFailure(error)
        } catch (error: IllegalArgumentException) {
            logFailure(error)
        } catch (error: IllegalStateException) {
            logFailure(error)
        }
    }

    private fun logFailure(error: Exception): Result {
        Log.e(TAG, "The weekly automatic backup failed; the next weekly run may retry.", error)
        return Result.failure()
    }

    private companion object {
        const val TAG = "AutomaticBackupWorker"
    }
}
