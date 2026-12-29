package com.sanzenkai.mangatracker.core.domain.repository

interface SiteProblemNotificationRepository {
    suspend fun claimEpisodeNotification(mangaId: String, episodeId: String): Boolean

    suspend fun enqueuePendingEpisodeNotification(mangaId: String, episodeId: String) = Unit

    suspend fun pendingEpisodeNotifications(): Map<String, String> = emptyMap()

    suspend fun removePendingEpisodeNotification(mangaId: String) = Unit

    suspend fun releaseEpisodeNotificationClaim(mangaId: String, episodeId: String) = Unit
}

object NoOpSiteProblemNotificationRepository : SiteProblemNotificationRepository {
    override suspend fun claimEpisodeNotification(mangaId: String, episodeId: String) = false
}
