package com.sanzenkai.mangatracker.core.domain.repository

import com.sanzenkai.mangatracker.core.domain.model.CheckAttempt
import com.sanzenkai.mangatracker.core.domain.model.ChapterSyncResult
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.MonitoringSettings
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import com.sanzenkai.mangatracker.core.domain.model.ValidatedChapterSnapshot
import kotlinx.coroutines.flow.Flow

interface SecretMangaRepository {
    fun observeSecretLibrary(): Flow<List<MangaSummary>>

    fun observeSecretManga(mangaId: String): Flow<Manga?>

    fun observeSecretChapters(mangaId: String): Flow<List<TrackedChapter>>

    suspend fun setMangaSecret(mangaId: String, isSecret: Boolean): Boolean

    suspend fun setSecretChapterMuted(mangaId: String, chapterId: String, isMuted: Boolean): Boolean

    suspend fun setSecretMangaMuted(mangaId: String, isMuted: Boolean): Boolean

    fun observeSecretSites(): Flow<List<Manga>>

    fun observeSecretMonitoringSettings(mangaId: String): Flow<MonitoringSettings?>

    fun observeSecretCheckAttempts(mangaId: String): Flow<List<CheckAttempt>>

    suspend fun setSecretSiteMonitoringEnabled(siteKey: String, isEnabled: Boolean)

    suspend fun removeSecretSite(siteKey: String): Boolean

    suspend fun deleteAllSecretData(): Int

    suspend fun isUrlTracked(url: String): Boolean

    suspend fun recordSecretSiteCheck(
        mangaId: String,
        snapshot: ValidatedChapterSnapshot,
        attempt: CheckAttempt,
        latestCoverUrl: String? = null,
    ): ChapterSyncResult

    suspend fun recordSecretSiteFailure(mangaId: String, attempt: CheckAttempt)
}
