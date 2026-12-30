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
    private val undoReadChapterIds = MutableStateFlow<List<String>>(emptyList())
    private val lookbackStart = clock() - RECENT_CHAPTER_LOOKBACK_MILLIS

    private val mangaGroups = combine(
        mangaRepository.observeRecentlyFoundChapters(lookbackStart),
        mangaRepository.observeLibrary(),
    ) { chapters, mangas ->
        groupRecentlyFoundChapters(chapters, mangas, zoneId)
    }

    val uiState = combine(
        mangaGroups,
        operationError,
        undoReadChapterIds,
    ) { groups, error, undoChapterIds ->
        NoveltiesUiState(
            isLoading = false,
            dayGroups = groups,
            undoReadChapterIds = undoChapterIds,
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

    fun markMangaAsRead(chapterIds: List<String>) {
        if (chapterIds.isEmpty()) return
        viewModelScope.launch {
            try {
                undoReadChapterIds.value = mangaRepository.setChapterReadStates(
                    chapterIds = chapterIds,
                    action = ReadingAction.READ,
                    origin = ReadingActionOrigin.NOVELTIES_SCREEN,
                    occurredAtEpochMillis = clock(),
                )
                operationError.value = null
            } catch (_: SQLiteException) {
                operationError.value = readStateError()
            } catch (_: IllegalStateException) {
                operationError.value = readStateError()
            }
        }
    }

    fun undoMarkMangaAsRead() {
        val chapterIds = undoReadChapterIds.value
        if (chapterIds.isEmpty()) return
        viewModelScope.launch {
            try {
                mangaRepository.setChapterReadStates(
                    chapterIds = chapterIds,
                    action = ReadingAction.UNREAD,
                    origin = ReadingActionOrigin.NOVELTIES_SCREEN,
                    occurredAtEpochMillis = clock(),
                )
                undoReadChapterIds.value = emptyList()
                operationError.value = null
            } catch (_: SQLiteException) {
                operationError.value = localizedMessage(
                    english = "The chapters could not be restored as unread.",
                    portugueseBrazilian = "Não foi possível restaurar os capítulos como não lidos.",
                )
            } catch (_: IllegalStateException) {
                operationError.value = localizedMessage(
                    english = "The chapters could not be restored as unread.",
                    portugueseBrazilian = "Não foi possível restaurar os capítulos como não lidos.",
                )
            }
        }
    }

    fun dismissReadUndo() {
        undoReadChapterIds.value = emptyList()
    }

    fun reportOpenFailure() {
        operationError.value = localizedMessage(
            english = "The chapter could not be opened. Check that a browser is installed.",
            portugueseBrazilian = "Não foi possível abrir o capítulo. Verifique se há um navegador instalado.",
        )
    }

    private fun readStateError(): String = localizedMessage(
        english = "The chapters could not be marked as read.",
        portugueseBrazilian = "Não foi possível marcar os capítulos como lidos.",
    )

    private companion object {
        const val RECENT_CHAPTER_LOOKBACK_MILLIS = 30L * 24 * 60 * 60 * 1000
    }
}
