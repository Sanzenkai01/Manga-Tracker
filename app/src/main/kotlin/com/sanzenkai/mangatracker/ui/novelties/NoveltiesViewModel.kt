package com.sanzenkai.mangatracker.ui.novelties

import android.database.sqlite.SQLiteException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanzenkai.mangatracker.core.domain.model.ReadingAction
import com.sanzenkai.mangatracker.core.domain.model.ReadingActionOrigin
import com.sanzenkai.mangatracker.core.domain.repository.MangaRepository
import com.sanzenkai.mangatracker.core.localization.localizedMessage
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NoveltiesViewModel(
    private val mangaRepository: MangaRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {
    private val operationError = MutableStateFlow<String?>(null)
    private val lookbackStart = clock() - RECENT_CHAPTER_LOOKBACK_MILLIS

    val uiState = combine(
        mangaRepository.observeRecentlyFoundChapters(lookbackStart),
        operationError,
    ) { chapters, error ->
        NoveltiesUiState(
            isLoading = false,
            dayGroups = groupRecentlyFoundChapters(chapters, zoneId),
            error = error,
        )
    }
        .catch {
            emit(
                NoveltiesUiState(
                    isLoading = false,
                    error = localizedMessage(
                        english = "Recent chapters could not be loaded.",
                        portugueseBrazilian = "Não foi possível carregar os capítulos recentes.",
                    ),
                ),
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = NoveltiesUiState(),
        )

    fun markAsRead(chapterId: String) {
        viewModelScope.launch {
            try {
                mangaRepository.setChapterReadState(
                    chapterId = chapterId,
                    action = ReadingAction.READ,
                    origin = ReadingActionOrigin.NOVELTIES_SCREEN,
                    occurredAtEpochMillis = clock(),
                )
                operationError.value = null
            } catch (_: SQLiteException) {
                operationError.value = localizedMessage(
                    english = "The chapter could not be marked as read.",
                    portugueseBrazilian = "Não foi possível marcar o capítulo como lido.",
                )
            } catch (_: IllegalStateException) {
                operationError.value = localizedMessage(
                    english = "The chapter could not be marked as read.",
                    portugueseBrazilian = "Não foi possível marcar o capítulo como lido.",
                )
            }
        }
    }

    fun reportOpenFailure() {
        operationError.value = localizedMessage(
            english = "The chapter could not be opened. Check that a browser is installed.",
            portugueseBrazilian = "Não foi possível abrir o capítulo. Verifique se há um navegador instalado.",
        )
    }

    private companion object {
        const val RECENT_CHAPTER_LOOKBACK_MILLIS = 30L * 24 * 60 * 60 * 1000
    }
}
