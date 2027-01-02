package com.sanzenkai.mangatracker.ui.library

import androidx.lifecycle.ViewModelStore
import com.sanzenkai.mangatracker.core.domain.model.AppThemeMode
import com.sanzenkai.mangatracker.core.domain.model.CheckAttempt
import com.sanzenkai.mangatracker.core.domain.model.ChapterSyncResult
import com.sanzenkai.mangatracker.core.domain.model.DiscoveredChapter
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.LibrarySortOrder
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaMetadataUpdate
import com.sanzenkai.mangatracker.core.domain.model.MangaBackupSnapshot
import com.sanzenkai.mangatracker.core.domain.model.MangaRegistrationResult
import com.sanzenkai.mangatracker.core.domain.model.MangaSourceReplacementResult
import com.sanzenkai.mangatracker.core.domain.model.MangaSourceUpdate
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.core.domain.model.MonitoringInterval
import com.sanzenkai.mangatracker.core.domain.model.QuietHours
import com.sanzenkai.mangatracker.core.domain.model.MonitoringProblemSignals
import com.sanzenkai.mangatracker.core.domain.model.MonitoringSettings
import com.sanzenkai.mangatracker.core.domain.model.MonitoringStatusReactivationResult
import com.sanzenkai.mangatracker.core.domain.model.ReadingAction
import com.sanzenkai.mangatracker.core.domain.model.ReadingActionOrigin
import com.sanzenkai.mangatracker.core.domain.model.ReadingHistoryEntry
import com.sanzenkai.mangatracker.core.domain.model.RecentlyFoundChapter
import com.sanzenkai.mangatracker.core.domain.model.SiteConfiguration
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import com.sanzenkai.mangatracker.core.domain.model.ValidatedChapterSnapshot
import com.sanzenkai.mangatracker.core.domain.repository.MangaRepository
import com.sanzenkai.mangatracker.core.domain.repository.LibraryPreferencesRepository
import com.sanzenkai.mangatracker.monitoring.MangaCheckResult
import com.sanzenkai.mangatracker.monitoring.MonitoringScheduler
import com.sanzenkai.mangatracker.notifications.ChapterNotificationPublisher
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()
    private var originalLocale = Locale.getDefault()

    @Before
    fun useBrazilianPortugueseForLocalizedMessages() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("pt-BR"))
    }

    @After
    fun restoreDefaultLocale() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun stateTracksWhetherAnyMangaHasMonitoringEnabled() = runTest {
        val library = MutableStateFlow(
            listOf(
                MangaSummary(
                    id = "manga-1",
                    title = "Manga One",
                    originalCoverUrl = null,
                    monitoringEnabled = true,
                ),
            ),
        )
        val viewModel = LibraryViewModel(
            TestMangaRepository(library),
            TestLibraryPreferencesRepository,
            checkMonitoredManga = { error("Not used in this test") },
        )
        val store = ViewModelStore().apply { put("library", viewModel) }
        val job = launch(StandardTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasMonitoredManga)

        library.value = listOf(
            MangaSummary(
                id = "manga-2",
                title = "Manga Two",
                originalCoverUrl = null,
                monitoringEnabled = false,
            ),
        )
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.hasMonitoredManga)
        job.cancel()
        store.clear()
    }

    @Test
    fun selectedMangaStatusAndFavoriteActionsApplyToTheWholeSelection() = runTest {
        val repository = TestMangaRepository(flowOf(emptyList()))
        val viewModel = LibraryViewModel(
            repository,
            TestLibraryPreferencesRepository,
            checkMonitoredManga = { error("Not used in this test") },
        )
        val store = ViewModelStore().apply { put("library", viewModel) }
        val job = launch(StandardTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        viewModel.selectManga("manga-1")
        viewModel.selectManga("manga-2")
        viewModel.updateSelectedStatus(MangaStatus.PAUSED)
        advanceUntilIdle()

        assertEquals(setOf("manga-1", "manga-2"), repository.updatedMangaIds)
        assertEquals(MangaStatus.PAUSED, repository.updatedStatus)
        assertEquals(null, repository.updatedFavorite)
        assertTrue(viewModel.uiState.value.selectedMangaIds.isEmpty())

        viewModel.selectManga("manga-1")
        viewModel.selectManga("manga-2")
        viewModel.favoriteSelected()
        advanceUntilIdle()

        assertEquals(setOf("manga-1", "manga-2"), repository.updatedMangaIds)
        assertEquals(null, repository.updatedStatus)
        assertEquals(true, repository.updatedFavorite)
        assertTrue(viewModel.uiState.value.selectedMangaIds.isEmpty())
        job.cancel()
        store.clear()
    }

    @Test
    fun pausedAndCompletedMonitoringIsReactivatedAndReportedOnlyOnce() = runTest {
        TestLibraryPreferencesRepository.monitoringReactivationComplete = false
        val repository = TestMangaRepository(flowOf(emptyList())).apply {
            monitoringReactivationResult = MonitoringStatusReactivationResult(
                mangaIdsToSchedule = setOf("paused-manga", "completed-manga"),
                reactivatedCount = 2,
            )
        }
        val scheduler = RecordingMonitoringScheduler()
        val viewModel = LibraryViewModel(
            mangaRepository = repository,
            preferencesRepository = TestLibraryPreferencesRepository,
            monitoringScheduler = scheduler,
            checkMonitoredManga = { error("Not used in this test") },
        )
        val store = ViewModelStore().apply { put("library", viewModel) }
        val job = launch(StandardTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        assertEquals(1, repository.monitoringReactivationCalls)
        assertEquals(setOf("paused-manga", "completed-manga"), scheduler.rescheduledMangaIds)
        assertEquals(2, viewModel.uiState.value.monitoringReactivatedCount)
        assertTrue(TestLibraryPreferencesRepository.monitoringReactivationComplete)

        val secondRepository = TestMangaRepository(flowOf(emptyList()))
        val secondViewModel = LibraryViewModel(
            mangaRepository = secondRepository,
            preferencesRepository = TestLibraryPreferencesRepository,
            monitoringScheduler = RecordingMonitoringScheduler(),
            checkMonitoredManga = { error("Not used in this test") },
        )
        val secondStore = ViewModelStore().apply { put("library-second", secondViewModel) }
        val secondJob = launch(StandardTestDispatcher(testScheduler)) {
            secondViewModel.uiState.collect()
        }
        advanceUntilIdle()
        assertEquals(0, secondRepository.monitoringReactivationCalls)

        secondJob.cancel()
        secondStore.clear()
        job.cancel()
        store.clear()
        TestLibraryPreferencesRepository.monitoringReactivationComplete = true
    }

    @Test
    fun repositoryFailureIsPublishedInsteadOfAnEmptySuccess() = runTest {
        val viewModel = LibraryViewModel(
            TestMangaRepository(flow {
                throw IllegalStateException("Local database unavailable")
            }),
            TestLibraryPreferencesRepository,
            checkMonitoredManga = { error("Not used in this test") },
        )
        val store = ViewModelStore()
        store.put("library", viewModel)
        val job = launch(StandardTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        advanceUntilIdle()

        assertEquals(
            "Não foi possível carregar a biblioteca.",
            viewModel.uiState.value.error,
        )
        assertFalse(viewModel.uiState.value.isLoading)
        job.cancel()
        store.clear()
    }

    @Test
    fun selectedMangaCanBeReadOrRemovedAndItsBackgroundWorkIsCancelled() = runTest {
        val repository = TestMangaRepository(flowOf(emptyList()))
        val scheduler = RecordingMonitoringScheduler()
        val notificationPublisher = RecordingChapterNotificationPublisher()
        val viewModel = LibraryViewModel(
            mangaRepository = repository,
            preferencesRepository = TestLibraryPreferencesRepository,
            monitoringScheduler = scheduler,
            notificationPublisher = notificationPublisher,
            checkMonitoredManga = { error("Not used in this test") },
        )
        val store = ViewModelStore()
        store.put("library", viewModel)
        val job = launch(StandardTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        viewModel.selectManga("manga-1")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSelectionMode)

        viewModel.markSelectedAsRead()
        advanceUntilIdle()
        assertEquals(setOf("manga-1"), repository.lastReadMangaIds)
        assertEquals(ReadingAction.READ, repository.lastReadAction)
        assertEquals(ReadingActionOrigin.LIBRARY_BULK_ACTION, repository.lastReadOrigin)
        assertFalse(viewModel.uiState.value.isSelectionMode)

        viewModel.selectManga("manga-1")
        advanceUntilIdle()
        viewModel.markSelectedAsUnread()
        advanceUntilIdle()
        assertEquals(ReadingAction.UNREAD, repository.lastReadAction)
        assertFalse(viewModel.uiState.value.isSelectionMode)

        viewModel.selectManga("manga-1")
        advanceUntilIdle()
        viewModel.removeSelectedMangas()
        advanceUntilIdle()
        assertEquals(setOf("manga-1"), repository.removedMangaIds)
        assertEquals(listOf("manga-1"), scheduler.cancelledMangaIds)
        assertEquals(setOf("manga-1"), notificationPublisher.cancelledMangaIds)
        assertFalse(viewModel.uiState.value.isSelectionMode)

        job.cancel()
        store.clear()
    }

    @Test
    fun refreshChecksOnlyMonitoredMangaAsynchronouslyAndSummarizesResults() = runTest {
        val library = MutableStateFlow(
            listOf(
                MangaSummary(
                    id = "monitored-success",
                    title = "Monitored Success",
                    originalCoverUrl = null,
                    monitoringEnabled = true,
                ),
                MangaSummary(
                    id = "paused",
                    title = "Paused",
                    originalCoverUrl = null,
                    monitoringEnabled = false,
                ),
                MangaSummary(
                    id = "monitored-failure",
                    title = "Monitored Failure",
                    originalCoverUrl = null,
                    monitoringEnabled = true,
                ),
            ),
        )
        val checkCalls = mutableListOf<String>()
        val firstCheckGate = CompletableDeferred<Unit>()
        val viewModel = LibraryViewModel(
            mangaRepository = TestMangaRepository(library),
            preferencesRepository = TestLibraryPreferencesRepository,
            checkMonitoredManga = { mangaId ->
                checkCalls += mangaId
                if (mangaId == "monitored-success") {
                    firstCheckGate.await()
                    MangaCheckResult.Success(
                        mangaId = mangaId,
                        normalizedHost = "example.com",
                        newChapterCount = 1,
                        checkedAtEpochMillis = 1L,
                    )
                } else {
                    MangaCheckResult.Failure(
                        mangaId = mangaId,
                        normalizedHost = "example.com",
                        errorCode = "PARSE_FAILED",
                        message = "Could not parse page",
                        retryable = false,
                    )
                }
            },
        )
        val store = ViewModelStore().apply { put("library", viewModel) }
        val job = launch(StandardTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        viewModel.refreshAllMonitoredManga()
        runCurrent()

        assertTrue(viewModel.uiState.value.isRefreshing)
        assertEquals(listOf("monitored-success"), checkCalls)

        firstCheckGate.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("monitored-success", "monitored-failure"), checkCalls)
        assertEquals(
            LibraryRefreshSummary(updatedCount = 1, failedCount = 1),
            viewModel.uiState.value.refreshSummary,
        )
        assertFalse(viewModel.uiState.value.isRefreshing)
        job.cancel()
        store.clear()
    }

    private class TestMangaRepository(
        private val library: Flow<List<MangaSummary>>,
    ) : MangaRepository {
        var lastReadMangaIds: Set<String>? = null
        var lastReadAction: ReadingAction? = null
        var lastReadOrigin: ReadingActionOrigin? = null
        var removedMangaIds: Set<String>? = null
        var updatedMangaIds: Set<String>? = null
        var updatedStatus: MangaStatus? = null
        var updatedFavorite: Boolean? = null
        var monitoringReactivationCalls = 0
        var monitoringReactivationResult = MonitoringStatusReactivationResult(emptySet(), 0)

        override suspend fun createBackupSnapshot(exportedAtEpochMillis: Long) =
            error("Not used in this test")

        override suspend fun restoreBackup(snapshot: MangaBackupSnapshot) =
            error("Not used in this test")

        override fun observeLibrary(): Flow<List<MangaSummary>> = library

        override fun observeManga(mangaId: String): Flow<Manga?> = emptyFlow()

        override suspend fun saveManga(manga: Manga) = error("Not used in this test")

        override suspend fun setCustomCoverUri(mangaId: String, uri: String?): Boolean = true

        override suspend fun updateMangaTrackingState(
            mangaId: String,
            status: com.sanzenkai.mangatracker.core.domain.model.MangaStatus,
            isFavorite: Boolean,
        ): Boolean = false

        override suspend fun updateMangaTrackingStates(
            mangaIds: Set<String>,
            status: MangaStatus?,
            isFavorite: Boolean?,
        ): Int {
            updatedMangaIds = mangaIds
            updatedStatus = status
            updatedFavorite = isFavorite
            return mangaIds.size
        }

        override suspend fun setMangaRating(mangaId: String, rating: Int?): Boolean = false

        override suspend fun reactivateMonitoringForPausedOrCompleted():
            MonitoringStatusReactivationResult {
            monitoringReactivationCalls++
            return monitoringReactivationResult
        }

        override suspend fun fillMissingMangaMetadata(
            mangaId: String,
            metadata: MangaMetadataUpdate,
            updatedAtEpochMillis: Long,
        ): Boolean = error("Not used in this test")

        override suspend fun registerManga(
            manga: Manga,
            initialChapters: List<DiscoveredChapter>,
            detectedAtEpochMillis: Long,
            monitoringEnabled: Boolean,
        ): MangaRegistrationResult = error("Not used in this test")

        override suspend fun replaceMangaSource(
            mangaId: String,
            source: MangaSourceUpdate,
            snapshot: ValidatedChapterSnapshot,
            detectedAtEpochMillis: Long,
        ): MangaSourceReplacementResult = error("Not used in this test")

        override fun observeChapters(mangaId: String): Flow<List<TrackedChapter>> = emptyFlow()

        override fun observeRecentlyFoundChapters(
            sinceEpochMillis: Long,
        ): Flow<List<RecentlyFoundChapter>> = emptyFlow()

        override fun observeUnreadCount(mangaId: String): Flow<Int> = emptyFlow()

        override suspend fun saveFoundChapters(
            mangaId: String,
            snapshot: ValidatedChapterSnapshot,
            detectedAtEpochMillis: Long,
        ): ChapterSyncResult = error("Not used in this test")

        override suspend fun recordSuccessfulCheck(
            mangaId: String,
            snapshot: ValidatedChapterSnapshot,
            attempt: CheckAttempt,
            notificationChapterKeys: Set<String>?,
        ): ChapterSyncResult = error("Not used in this test")

        override suspend fun setChapterReadState(
            chapterId: String,
            action: ReadingAction,
            origin: ReadingActionOrigin,
            occurredAtEpochMillis: Long,
        ): Boolean = error("Not used in this test")

        override suspend fun setChapterReadStates(
            chapterIds: List<String>,
            action: ReadingAction,
            origin: ReadingActionOrigin,
            occurredAtEpochMillis: Long,
        ): List<String> = error("Not used in this test")

        override suspend fun setMangaReadState(
            mangaIds: Set<String>,
            action: ReadingAction,
            origin: ReadingActionOrigin,
            occurredAtEpochMillis: Long,
        ): Int {
            lastReadMangaIds = mangaIds
            lastReadAction = action
            lastReadOrigin = origin
            return mangaIds.size
        }

        override suspend fun removeMangas(mangaIds: Set<String>): Int {
            removedMangaIds = mangaIds
            return mangaIds.size
        }

        override suspend fun markChapterNotificationPosted(
            chapterId: String,
            postedAtEpochMillis: Long,
        ): Boolean = error("Not used in this test")

        override suspend fun getPendingChapterNotifications(mangaId: String): List<TrackedChapter> =
            error("Not used in this test")

        override fun observeReadingHistory(chapterId: String): Flow<List<ReadingHistoryEntry>> =
            emptyFlow()

        override suspend fun saveSiteConfiguration(configuration: SiteConfiguration) =
            error("Not used in this test")

        override suspend fun getSiteConfiguration(normalizedHost: String): SiteConfiguration? =
            error("Not used in this test")

        override fun observeMonitoringSettings(mangaId: String): Flow<MonitoringSettings?> =
            emptyFlow()

        override suspend fun saveMonitoringSettings(settings: MonitoringSettings) =
            error("Not used in this test")

        override suspend fun setMonitoringEnabled(mangaId: String, isEnabled: Boolean) =
            error("Not used in this test")

        override fun observeCheckAttempts(mangaId: String): Flow<List<CheckAttempt>> =
            emptyFlow()

        override fun observeMonitoringProblem(mangaId: String): Flow<MonitoringProblemSignals> =
            flowOf(MonitoringProblemSignals.empty(mangaId))

        override suspend fun recordCheckAttempt(attempt: CheckAttempt) =
            error("Not used in this test")
    }

    private object TestLibraryPreferencesRepository : LibraryPreferencesRepository {
        var monitoringReactivationComplete = true

        override fun observeLayout(): Flow<LibraryLayout> = flowOf(LibraryLayout.LIST)

        override suspend fun setLayout(layout: LibraryLayout) = Unit

        override fun observeSecretAreaLayout(): Flow<LibraryLayout> = flowOf(LibraryLayout.LIST)

        override suspend fun setSecretAreaLayout(layout: LibraryLayout) = Unit

        override fun observeSortOrder(): Flow<LibrarySortOrder> =
            flowOf(LibrarySortOrder.TITLE)

        override suspend fun setSortOrder(sortOrder: LibrarySortOrder) = Unit

        override fun observeThemeMode(): Flow<AppThemeMode> = flowOf(AppThemeMode.SYSTEM)

        override suspend fun setThemeMode(themeMode: AppThemeMode) = Unit

        override fun observeMonitoringInterval(): Flow<MonitoringInterval> =
            flowOf(MonitoringInterval.DEFAULT)

        override suspend fun setMonitoringInterval(interval: MonitoringInterval) = Unit

        override fun observeUnmeteredOnly(): Flow<Boolean> = flowOf(false)

        override suspend fun setUnmeteredOnly(isEnabled: Boolean) = Unit

        override fun observeQuietHours(): Flow<QuietHours> = flowOf(QuietHours.DISABLED)

        override suspend fun setQuietHours(quietHours: QuietHours) = Unit

        override suspend fun hasCompletedPausedOrCompletedMonitoringReactivation() =
            monitoringReactivationComplete

        override suspend fun markPausedOrCompletedMonitoringReactivationComplete() {
            monitoringReactivationComplete = true
        }
    }

    private class RecordingMonitoringScheduler : MonitoringScheduler {
        val cancelledMangaIds = mutableListOf<String>()
        var rescheduledMangaIds: Set<String> = emptySet()

        override fun ensurePeriodicMonitoring() = Unit

        override suspend fun enqueueAutomaticMangaCheck(mangaId: String) = Unit

        override suspend fun rescheduleAutomaticMangaChecks(mangaIds: Set<String>) {
            rescheduledMangaIds = mangaIds
        }

        override fun cancelAutomaticMangaCheck(mangaId: String) {
            cancelledMangaIds += mangaId
        }
    }

    private class RecordingChapterNotificationPublisher : ChapterNotificationPublisher {
        var cancelledMangaIds: Set<String> = emptySet()

        override suspend fun publishNewChapters(
            manga: Manga,
            chapters: List<TrackedChapter>,
        ): Set<String> = emptySet()

        override fun ensureChannel() = Unit

        override fun cancelChapter(chapterId: String) = Unit

        override fun cancelMangaNotifications(mangaIds: Set<String>) {
            cancelledMangaIds = mangaIds
        }
    }

    class MainDispatcherRule : TestWatcher() {
        private val dispatcher = StandardTestDispatcher()

        override fun starting(description: Description) {
            Dispatchers.setMain(dispatcher)
        }

        override fun finished(description: Description) {
            Dispatchers.resetMain()
        }
    }
}
