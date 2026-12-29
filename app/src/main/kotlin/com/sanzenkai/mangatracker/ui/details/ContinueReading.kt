package com.sanzenkai.mangatracker.ui.details

import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter

internal fun oldestUnreadChapter(chaptersInVisibleOrder: List<TrackedChapter>): TrackedChapter? =
    chaptersInVisibleOrder.lastOrNull { !it.isRead }
