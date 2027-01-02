package com.sanzenkai.mangatracker.ui.sitehealth

import android.database.sqlite.SQLiteException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.localization.localizedMessage
import com.sanzenkai.mangatracker.monitoring.MangaCheckResult
import com.sanzenkai.mangatracker.monitoring.MANGA_CHECK_ERROR_AUTOMATIC_VERIFICATION_BLOCKED
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SiteHealthViewModel(
    observeLibrary: () -> Flow<List<MangaSummary>>,
    private val retryCheck: suspend (String) -> MangaCheckResult,
) : ViewModel() {
    private val retryingMangaId = MutableStateFlow<String?>(null)
    private val message = MutableStateFlow<String?>(null)
    private val isMessageError = MutableStateFlow(false)

    val uiState = combine(
        observeLibrary().map { mangas ->
            mangas
                .filter {
                    it.monitoringEnabled &&
                        (
                            it.isMonitoringProblem ||
                                it.latestSiteFailureErrorCode ==
                                MANGA_CHECK_ERROR_AUTOMATIC_VERIFICATION_BLOCKED
                            )
                }
                .map { manga ->
                    SiteHealthManga(
                        id = manga.id,
                        title = manga.title,
                        lastSuccessfulCheckAtEpochMillis = manga.lastSuccessAtEpochMillis,
                        reason = SiteHealthReason.fromErrorCode(manga.latestSiteFailureErrorCode),
                        siteUrl = manga.siteConfigurationUrl,
                        configurationUrl = manga.siteConfigurationUrl,
                    )
                }
        },
        retryingMangaId,
        message,
        isMessageError,
    ) { mangas, retryingId, feedback, feedbackIsError ->
        SiteHealthUiState(
            isLoading = false,
            mangas = mangas,
            retryingMangaId = retryingId,
            message = feedback,
            isMessageError = feedbackIsError,
        )
    }
        .catch {
            emit(
                SiteHealthUiState(
                    isLoading = false,
                    error = localizedMessage(
                        english = "Site health could not be loaded.",
                        portugueseBrazilian = "Não foi possível carregar a saúde dos sites.",
                    ),
                ),
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SiteHealthUiState(),
        )

    fun retry(mangaId: String) {
        if (retryingMangaId.value != null) return
        viewModelScope.launch {
            retryingMangaId.value = mangaId
            message.value = null
            isMessageError.value = false
            try {
                when (val result = retryCheck(mangaId)) {
                    is MangaCheckResult.Success -> {
                        message.value = localizedMessage(
                            english = "The site check completed.",
                            portugueseBrazilian = "A verificação do site foi concluída.",
                        )
                    }
                    is MangaCheckResult.Failure -> {
                        message.value = result.message
                        isMessageError.value = true
                    }
                    is MangaCheckResult.Skipped -> {
                        message.value = result.reason
                        isMessageError.value = true
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: IOException) {
                showRetryFailure()
            } catch (error: SQLiteException) {
                showRetryFailure()
            } catch (error: IllegalStateException) {
                showRetryFailure()
            } catch (error: IllegalArgumentException) {
                showRetryFailure()
            } finally {
                retryingMangaId.value = null
            }
        }
    }

    private fun showRetryFailure() {
        message.value = localizedMessage(
            english = "The site could not be checked. Try again later.",
            portugueseBrazilian = "Não foi possível verificar o site. Tente novamente mais tarde.",
        )
        isMessageError.value = true
    }
}
