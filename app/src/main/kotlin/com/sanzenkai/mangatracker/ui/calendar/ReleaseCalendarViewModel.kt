package com.sanzenkai.mangatracker.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sanzenkai.mangatracker.core.localization.localizedMessage
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.core.domain.repository.MangaRepository
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class ReleaseCalendarViewModel(
    mangaRepository: MangaRepository,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
    private val firstDayOfWeek: DayOfWeek =
        WeekFields.of(Locale.getDefault()).firstDayOfWeek,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {
    val uiState = mangaRepository.observeLibrary()
        .flatMapLatest { library ->
            val activeManga = library.filter { it.status != MangaStatus.COMPLETED }
            if (activeManga.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(activeManga.map { manga ->
                    mangaRepository.observeChapters(manga.id).map { chapters ->
                        ReleaseCalendarSource(manga, chapters)
                    }
                }) { sources ->
                    sources.toList()
                }
            }
        }
        .map { sources ->
            buildReleaseCalendarUiState(
                sources = sources,
                today = todayProvider(),
                firstDayOfWeek = firstDayOfWeek,
                zoneId = zoneId,
            )
        }
        .catch {
            emit(
                ReleaseCalendarUiState(
                    isLoading = false,
                    error = localizedMessage(
                        english = "The release calendar could not be loaded.",
                        portugueseBrazilian = "Não foi possível carregar o calendário.",
                    ),
                ),
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReleaseCalendarUiState(),
        )
}

class ReleaseCalendarViewModelFactory(
    private val mangaRepository: MangaRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ReleaseCalendarViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ReleaseCalendarViewModel(mangaRepository) as T
        }
        throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
    }
}
