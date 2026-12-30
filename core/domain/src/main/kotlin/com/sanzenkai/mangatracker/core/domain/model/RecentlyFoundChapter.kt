package com.sanzenkai.mangatracker.core.domain.model

data class RecentlyFoundChapter(
    val chapterId: String,
    val mangaId: String,
    val mangaTitle: String,
    val chapterLabel: String,
    val chapterUrl: String,
    val chapterKind: String = "NUMBERED",
    val normalizedNumber: String? = null,
    val firstDetectedAtEpochMillis: Long,
    val isRead: Boolean,
)
