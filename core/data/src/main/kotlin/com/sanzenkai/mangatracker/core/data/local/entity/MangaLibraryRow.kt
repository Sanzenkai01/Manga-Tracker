package com.sanzenkai.mangatracker.core.data.local.entity

data class MangaLibraryRow(
    val id: String,
    val title: String,
    val originalCoverUrl: String?,
    val siteConfigurationUrl: String?,
    val latestChapterLabel: String?,
    val latestChapterAtEpochMillis: Long?,
    val unreadChapterCount: Int,
    val newUnreadChapterCount: Int,
    val monitoringEnabled: Boolean,
    val lastAttemptAtEpochMillis: Long?,
    val lastSuccessAtEpochMillis: Long?,
    val lastOutcome: String?,
    val customCoverUri: String?,
    val status: String,
    val isFavorite: Boolean,
    val rating: Int?,
    val isSecret: Boolean,
    val secretSiteKey: String?,
    val isMuted: Boolean,
)
