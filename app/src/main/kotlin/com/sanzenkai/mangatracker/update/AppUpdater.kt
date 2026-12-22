package com.sanzenkai.mangatracker.update

import java.io.File

data class AppUpdate(
    val versionName: String,
    val publishedAt: String?,
    val notes: String,
    val apkUrl: String,
    val checksumUrl: String,
)

data class AppUpdateDownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSecond: Long,
) {
    val fraction: Float =
        if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        else 0f

    val percentage: Int?
        get() = if (totalBytes > 0L) (fraction * 100f).toInt() else null
}

sealed interface AppUpdateCheckResult {
    data object UpToDate : AppUpdateCheckResult
    data class Available(val update: AppUpdate) : AppUpdateCheckResult
    data class Error(val message: String) : AppUpdateCheckResult
    data object RateLimited : AppUpdateCheckResult
}

interface AppUpdater {
    suspend fun check(): AppUpdateCheckResult
    suspend fun download(
        update: AppUpdate,
        onProgress: (AppUpdateDownloadProgress) -> Unit,
    ): File
}

object NoOpAppUpdater : AppUpdater {
    override suspend fun check(): AppUpdateCheckResult = AppUpdateCheckResult.UpToDate

    override suspend fun download(
        update: AppUpdate,
        onProgress: (AppUpdateDownloadProgress) -> Unit,
    ): File = error("App updates are not configured in this test instance.")
}
