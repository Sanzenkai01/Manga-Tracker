package com.sanzenkai.mangatracker.core.domain.model

data class MonitoringStatusReactivationResult(
    val mangaIdsToSchedule: Set<String>,
    val reactivatedCount: Int,
)
