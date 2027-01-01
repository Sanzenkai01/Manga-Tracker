package com.sanzenkai.mangatracker.core.domain.model

data class MangaSummary(
    val id: String,
    val title: String,
    val originalCoverUrl: String?,
    val latestChapterLabel: String? = null,
    val latestChapterAtEpochMillis: Long? = null,
    val unreadChapterCount: Int = 0,
    val newUnreadChapterCount: Int = 0,
    val monitoringEnabled: Boolean = false,
    val lastAttemptAtEpochMillis: Long? = null,
    val lastSuccessAtEpochMillis: Long? = null,
    val lastOutcome: String? = null,
    val isMonitoringProblem: Boolean = false,
    val customCoverUri: String? = null,
    val siteConfigurationUrl: String? = null,
    val latestSiteFailureErrorCode: String? = null,
    val status: MangaStatus = MangaStatus.READING,
    val isFavorite: Boolean = false,
    val rating: Int? = null,
    val isSecret: Boolean = false,
    val secretSiteKey: String? = null,
    val isMuted: Boolean = false,
    val normalizedDomain: String? = null,
    val latestChapterNumber: String? = null,
) {
    val coverImageUri: String? get() = customCoverUri ?: originalCoverUrl
}
