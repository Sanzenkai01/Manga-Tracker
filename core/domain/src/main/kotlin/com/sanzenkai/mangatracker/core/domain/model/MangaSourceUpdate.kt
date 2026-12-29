package com.sanzenkai.mangatracker.core.domain.model

data class MangaSourceUpdate(
    val normalizedDomain: String,
    val seriesUrl: String,
    val entryChapterUrl: String,
)

enum class MangaSourceReplacementResult {
    REPLACED,
    MANGA_NOT_FOUND,
    SOURCE_ALREADY_TRACKED,
}
