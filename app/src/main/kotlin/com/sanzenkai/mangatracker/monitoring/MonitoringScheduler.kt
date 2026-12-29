package com.sanzenkai.mangatracker.monitoring

import com.sanzenkai.mangatracker.core.domain.model.MonitoringInterval

interface MonitoringScheduler {
    fun ensurePeriodicMonitoring()

    fun ensurePeriodicMonitoring(interval: MonitoringInterval) = ensurePeriodicMonitoring()

    suspend fun enqueueAutomaticMangaCheck(mangaId: String)

    suspend fun rescheduleAutomaticMangaChecks(mangaIds: Set<String>) {
        mangaIds.forEach { mangaId ->
            cancelAutomaticMangaCheck(mangaId)
            enqueueAutomaticMangaCheck(mangaId)
        }
    }

    fun cancelAutomaticMangaCheck(mangaId: String)
}

object NoOpMonitoringScheduler : MonitoringScheduler {
    override fun ensurePeriodicMonitoring() = Unit

    override suspend fun enqueueAutomaticMangaCheck(mangaId: String) = Unit

    override fun cancelAutomaticMangaCheck(mangaId: String) = Unit
}
