package com.sanzenkai.mangatracker.ui.sitehealth

import androidx.lifecycle.ViewModelStore
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.monitoring.MangaCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class SiteHealthViewModelTest {
    @get:Rule
    val mainDispatcherRule = SiteHealthMainDispatcherRule()

    @Test
    fun listsProblemMangaWithReasonAndLastSuccessAndRetriesSelectedManga() = runTest {
        val library = MutableStateFlow(
            listOf(
                summary(
                    id = "problem-manga",
                    isProblem = true,
                    lastSuccess = 1_800_000_000_000L,
                    errorCode = "INVALID_HTML",
                ),
                summary(id = "healthy-manga", isProblem = false),
                summary(id = "paused-manga", isProblem = true, monitoringEnabled = false),
            ),
        )
        val retriedIds = mutableListOf<String>()
        val viewModel = SiteHealthViewModel(
            observeLibrary = { library },
            retryCheck = { mangaId ->
                retriedIds += mangaId
                MangaCheckResult.Success(
                    mangaId = mangaId,
                    normalizedHost = "example.test",
                    newChapterCount = 0,
                    checkedAtEpochMillis = 1_800_000_000_100L,
                )
            },
        )
        val viewModelStore = ViewModelStore().apply { put("health", viewModel) }
        var collection: Job? = null
        try {
            collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            val manga = viewModel.uiState.value.mangas.single()
            assertEquals("problem-manga", manga.id)
            assertEquals(1_800_000_000_000L, manga.lastSuccessfulCheckAtEpochMillis)
            assertEquals(SiteHealthReason.PAGE_CHANGED, manga.reason)
            assertEquals("https://example.test/series/problem-manga", manga.configurationUrl)

            viewModel.retry(manga.id)
            advanceUntilIdle()

            assertEquals(listOf("problem-manga"), retriedIds)
            assertEquals(null, viewModel.uiState.value.retryingMangaId)
            assertFalse(viewModel.uiState.value.isMessageError)
            assertNotNull(viewModel.uiState.value.message)
            assertFalse(viewModel.uiState.value.mangas.isEmpty())
        } finally {
            collection?.cancel()
            viewModelStore.clear()
        }
    }

    @Test
    fun classifiesAutomaticVerificationBlockWithoutLosingBrowserUrlOrRetry() = runTest {
        val library = MutableStateFlow(
            listOf(
                summary(
                    id = "blocked-manga",
                    isProblem = false,
                    errorCode = "AUTOMATIC_VERIFICATION_BLOCKED",
                ),
            ),
        )
        val retriedIds = mutableListOf<String>()
        val viewModel = SiteHealthViewModel(
            observeLibrary = { library },
            retryCheck = { mangaId ->
                retriedIds += mangaId
                MangaCheckResult.Skipped(mangaId, "Manual retry was requested.")
            },
        )
        val viewModelStore = ViewModelStore().apply { put("health", viewModel) }
        var collection: Job? = null
        try {
            collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            val blockedManga = viewModel.uiState.value.mangas.single()
            assertEquals(SiteHealthReason.AUTOMATIC_VERIFICATION_BLOCKED, blockedManga.reason)
            assertEquals("https://example.test/series/blocked-manga", blockedManga.siteUrl)
            assertEquals(blockedManga.siteUrl, blockedManga.configurationUrl)

            viewModel.retry(blockedManga.id)
            advanceUntilIdle()

            assertEquals(listOf(blockedManga.id), retriedIds)
        } finally {
            collection?.cancel()
            viewModelStore.clear()
        }
    }

    private fun summary(
        id: String,
        isProblem: Boolean,
        lastSuccess: Long? = null,
        errorCode: String? = null,
        monitoringEnabled: Boolean = true,
    ) = MangaSummary(
        id = id,
        title = id,
        originalCoverUrl = null,
        monitoringEnabled = monitoringEnabled,
        lastSuccessAtEpochMillis = lastSuccess,
        isMonitoringProblem = isProblem,
        siteConfigurationUrl = "https://example.test/series/$id",
        latestSiteFailureErrorCode = errorCode,
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
class SiteHealthMainDispatcherRule : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
