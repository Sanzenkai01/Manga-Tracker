package com.sanzenkai.mangatracker.core.domain.model

data class Manga(
    val id: String,
    val title: String,
    val originalCoverUrl: String?,
    val seriesUrl: String?,
    val entryChapterUrl: String,
    val normalizedDomain: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val customCoverUri: String? = null,
    val status: MangaStatus = MangaStatus.READING,
    val isFavorite: Boolean = false,
    val rating: Int? = null,
    val isSecret: Boolean = false,
    val secretSiteKey: String? = null,
    val isMuted: Boolean = false,
) {
    val coverImageUri: String? get() = customCoverUri ?: originalCoverUrl
}
