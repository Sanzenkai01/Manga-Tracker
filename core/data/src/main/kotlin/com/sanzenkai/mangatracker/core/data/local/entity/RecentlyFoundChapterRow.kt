package com.sanzenkai.mangatracker.core.data.local.entity

data class RecentlyFoundChapterRow(
    val chapterId: String,
    val mangaId: String,
    val mangaTitle: String,
    val chapterLabel: String,
    val chapterUrl: String,
    val firstDetectedAtEpochMillis: Long,
    val isRead: Boolean,
)
