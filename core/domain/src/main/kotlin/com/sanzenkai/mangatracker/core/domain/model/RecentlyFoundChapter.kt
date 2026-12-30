package com.sanzenkai.mangatracker.core.domain.model

data class RecentlyFoundChapter(
    val chapterId: String,
    val mangaId: String,
    val mangaTitle: String,
    val chapterLabel: String,
    val chapterUrl: String,
    val firstDetectedAtEpochMillis: Long,
    val isRead: Boolean,
)
