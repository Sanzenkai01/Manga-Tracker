package com.sanzenkai.mangatracker.ui

import androidx.annotation.StringRes
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.ui.library.LibraryStatusFilter

@StringRes
internal fun MangaStatus.labelResource(): Int =
    when (this) {
        MangaStatus.READING -> R.string.manga_status_reading
        MangaStatus.PLAN_TO_READ -> R.string.manga_status_plan_to_read
        MangaStatus.PAUSED -> R.string.manga_status_paused
        MangaStatus.COMPLETED -> R.string.manga_status_completed
    }

@StringRes
internal fun LibraryStatusFilter.labelResource(): Int =
    when (this) {
        LibraryStatusFilter.ALL -> R.string.library_status_filter_all
        LibraryStatusFilter.READING -> MangaStatus.READING.labelResource()
        LibraryStatusFilter.PLAN_TO_READ -> MangaStatus.PLAN_TO_READ.labelResource()
        LibraryStatusFilter.PAUSED -> MangaStatus.PAUSED.labelResource()
        LibraryStatusFilter.COMPLETED -> MangaStatus.COMPLETED.labelResource()
        LibraryStatusFilter.FAVORITES -> R.string.library_status_filter_favorites
    }
