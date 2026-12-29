package com.sanzenkai.mangatracker.ui.details

import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter

internal fun chaptersReadThrough(
    chaptersInVisibleOrder: List<TrackedChapter>,
    selectedChapterId: String,
): List<String> {
    val selectedIndex = chaptersInVisibleOrder.indexOfFirst { it.id == selectedChapterId }
    if (selectedIndex < 0) return emptyList()
    return chaptersInVisibleOrder.drop(selectedIndex).map(TrackedChapter::id)
}
