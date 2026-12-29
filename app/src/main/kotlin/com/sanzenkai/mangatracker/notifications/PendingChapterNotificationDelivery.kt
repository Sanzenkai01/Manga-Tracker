package com.sanzenkai.mangatracker.notifications

import android.database.sqlite.SQLiteException
import android.util.Log
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.repository.NoOpSiteProblemNotificationRepository
import com.sanzenkai.mangatracker.core.domain.repository.MangaRepository
import com.sanzenkai.mangatracker.core.domain.repository.SiteProblemNotificationRepository
import kotlinx.coroutines.flow.first

class PendingChapterNotificationDelivery(
    private val mangaRepository: MangaRepository,
    private val notificationPublisher: ChapterNotificationPublisher,
    private val siteProblemNotificationRepository: SiteProblemNotificationRepository =
        NoOpSiteProblemNotificationRepository,
) {
    suspend fun deliverForManga(manga: Manga, postedAtEpochMillis: Long): Int {
        val pendingChapters = mangaRepository.getPendingChapterNotifications(manga.id)
        val postedIds = notificationPublisher.publishNewChapters(manga, pendingChapters)
        postedIds.forEach { chapterId ->
            try {
                if (!mangaRepository.markChapterNotificationPosted(chapterId, postedAtEpochMillis)) {
                    Log.w(TAG, "Notification was published but its state was already recorded.")
                }
            } catch (error: SQLiteException) {
                Log.e(TAG, "Notification was published but its state could not be saved.", error)
            }
        }
        return postedIds.size
    }

    suspend fun deliverAllPending(postedAtEpochMillis: Long = System.currentTimeMillis()): Int {
        val mangaIds = mangaRepository.observeLibrary().first().map { it.id }
        var deliveredCount = 0
        mangaIds.forEach { mangaId ->
            val manga = mangaRepository.observeManga(mangaId).first() ?: return@forEach
            deliveredCount += deliverForManga(manga, postedAtEpochMillis)
        }
        deliveredCount += deliverPendingSiteProblemNotifications(postedAtEpochMillis)
        return deliveredCount
    }

    suspend fun deliverSiteProblem(manga: Manga, episodeId: String) {
        if (!notificationPublisher.canPostSiteProblemNotifications()) return
        if (!siteProblemNotificationRepository.claimEpisodeNotification(manga.id, episodeId)) {
            return
        }
        val posted = notificationPublisher.publishSiteMonitoringProblem(manga, episodeId)
        if (!posted) {
            siteProblemNotificationRepository.releaseEpisodeNotificationClaim(manga.id, episodeId)
            Log.w(TAG, "The site monitoring problem notification could not be posted.")
        }
    }

    suspend fun clearPendingSiteProblem(mangaId: String) {
        siteProblemNotificationRepository.removePendingEpisodeNotification(mangaId)
    }

    private suspend fun deliverPendingSiteProblemNotifications(nowEpochMillis: Long): Int {
        var deliveredCount = 0
        siteProblemNotificationRepository.pendingEpisodeNotifications().forEach {
                (mangaId, episodeId) ->
            val manga = mangaRepository.observeManga(mangaId).first()
            val settings = mangaRepository.observeMonitoringSettings(mangaId).first()
            val signals = mangaRepository.observeMonitoringProblem(mangaId).first()
            if (
                manga == null ||
                settings?.isEnabled != true ||
                signals.episodeId != episodeId ||
                !signals.isProblem(nowEpochMillis)
            ) {
                siteProblemNotificationRepository.removePendingEpisodeNotification(mangaId)
                return@forEach
            }
            if (!notificationPublisher.canPostSiteProblemNotifications()) return@forEach
            if (!siteProblemNotificationRepository.claimEpisodeNotification(mangaId, episodeId)) {
                siteProblemNotificationRepository.removePendingEpisodeNotification(mangaId)
                return@forEach
            }
            if (notificationPublisher.publishSiteMonitoringProblem(manga, episodeId)) {
                siteProblemNotificationRepository.removePendingEpisodeNotification(mangaId)
                deliveredCount++
            } else {
                siteProblemNotificationRepository.releaseEpisodeNotificationClaim(mangaId, episodeId)
            }
        }
        return deliveredCount
    }

    private companion object {
        const val TAG = "ChapterNotificationDelivery"
    }
}
