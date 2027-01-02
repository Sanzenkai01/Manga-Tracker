package com.sanzenkai.mangatracker.ui.settings

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModelStore
import com.sanzenkai.mangatracker.core.domain.model.AppThemeMode
import com.sanzenkai.mangatracker.core.domain.model.AutomaticBackupStatus
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.LibrarySortOrder
import com.sanzenkai.mangatracker.core.domain.model.MonitoringInterval
import com.sanzenkai.mangatracker.core.domain.model.QuietHours
import com.sanzenkai.mangatracker.core.domain.repository.LibraryPreferencesRepository
import com.sanzenkai.mangatracker.data.backup.MangaBackupExporter
import com.sanzenkai.mangatracker.data.backup.MangaBackupImporter
import com.sanzenkai.mangatracker.data.backup.AutomaticBackupManager
import com.sanzenkai.mangatracker.monitoring.MonitoringScheduler
import com.sanzenkai.mangatracker.notifications.PendingChapterNotificationScheduler
import com.sanzenkai.mangatracker.update.AppUpdate
import com.sanzenkai.mangatracker.update.AppUpdateCheckResult
import com.sanzenkai.mangatracker.update.AppUpdateDownloadProgress
import com.sanzenkai.mangatracker.update.AppUpdater
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE, application = Application::class)
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = SettingsMainDispatcherRule()

    @Test
    fun startupUpdateWaitsForUserBeforeDownloading() = runTest {
        val updater = FakeAppUpdater()
        val viewModel = SettingsViewModel(
            FakeLibraryPreferencesRepository(),
            FakeMangaBackupExporter(),
            FakeMangaBackupImporter(),
            appUpdater = updater,
        )
        val viewModelStore = ViewModelStore().apply { put("settings", viewModel) }
        var collection: Job? = null
        try {
            collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            assertEquals(false, updater.downloadCalled)
            assertEquals(true, viewModel.uiState.value.shouldShowStartupAppUpdateFlow)
            val update = requireNotNull(viewModel.uiState.value.appUpdate)
            assertEquals("0.1.3", update.versionName)

            viewModel.downloadAppUpdate(update)
            advanceUntilIdle()

            assertEquals(true, updater.downloadCalled)
            assertEquals(false, viewModel.uiState.value.isAppUpdateDownloading)
            assertEquals(true, viewModel.uiState.value.appUpdateDownloadedFile != null)
            assertEquals(true, viewModel.uiState.value.shouldShowStartupAppUpdateFlow)
        } finally {
            viewModel.uiState.value.appUpdateDownloadedFile?.delete()
            collection?.cancel()
            viewModelStore.clear()
        }
    }

    @Test
    fun dismissingStartupOfferKeepsUpdateAvailableInSettings() = runTest {
        val updater = FakeAppUpdater()
        val viewModel = SettingsViewModel(
            FakeLibraryPreferencesRepository(),
            FakeMangaBackupExporter(),
            FakeMangaBackupImporter(),
            appUpdater = updater,
        )
        val viewModelStore = ViewModelStore().apply { put("settings", viewModel) }
        var collection: Job? = null
        try {
            collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            viewModel.dismissAppUpdatePrompt()
            advanceUntilIdle()

            assertEquals(false, viewModel.uiState.value.shouldShowStartupAppUpdateFlow)
            assertEquals("0.1.3", viewModel.uiState.value.appUpdate?.versionName)
            assertEquals(false, updater.downloadCalled)
        } finally {
            collection?.cancel()
            viewModelStore.clear()
        }
    }

    @Test
    fun selectedThemeIsPersistedAndPublishedInUiState() = runTest {
        val preferences = FakeLibraryPreferencesRepository()
        val viewModel = SettingsViewModel(
            preferences,
            FakeMangaBackupExporter(),
            FakeMangaBackupImporter(),
        )
        val viewModelStore = ViewModelStore().apply { put("settings", viewModel) }
        var collection: Job? = null
        try {
            collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            assertEquals(AppThemeMode.SYSTEM, viewModel.uiState.value.themeMode)

            viewModel.setThemeMode(AppThemeMode.DARK)
            advanceUntilIdle()

            assertEquals(AppThemeMode.DARK, preferences.themeMode.value)
            assertEquals(AppThemeMode.DARK, viewModel.uiState.value.themeMode)
        } finally {
            collection?.cancel()
            viewModelStore.clear()
        }
    }

    @Test
    fun selectedMonitoringIntervalIsPersistedAndReschedulesPeriodicWork() = runTest {
        val preferences = FakeLibraryPreferencesRepository()
        val scheduler = RecordingMonitoringScheduler()
        val viewModel = SettingsViewModel(
            preferences,
            FakeMangaBackupExporter(),
            FakeMangaBackupImporter(),
            scheduler,
        )
        val viewModelStore = ViewModelStore().apply { put("settings", viewModel) }
        var collection: Job? = null
        try {
            collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            viewModel.setMonitoringInterval(MonitoringInterval.TWELVE_HOURS)
            advanceUntilIdle()

            assertEquals(MonitoringInterval.TWELVE_HOURS, preferences.monitoringInterval.value)
            assertEquals(MonitoringInterval.TWELVE_HOURS, viewModel.uiState.value.monitoringInterval)
            assertEquals(listOf(MonitoringInterval.TWELVE_HOURS), scheduler.scheduledIntervals)
        } finally {
            collection?.cancel()
            viewModelStore.clear()
        }
    }

    @Test
    fun unmeteredOnlyPreferenceReschedulesActiveAutomaticChecks() = runTest {
        val preferences = FakeLibraryPreferencesRepository()
        val scheduler = RecordingMonitoringScheduler()
        val viewModel = SettingsViewModel(
            preferences,
            FakeMangaBackupExporter(),
            FakeMangaBackupImporter(),
            monitoringScheduler = scheduler,
            activeMonitoredMangaIds = { setOf("manga-1", "manga-2") },
        )
        val viewModelStore = ViewModelStore().apply { put("settings", viewModel) }
        var collection: Job? = null
        try {
            collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            viewModel.setUnmeteredOnly(true)
            advanceUntilIdle()

            assertEquals(true, preferences.unmeteredOnly.value)
            assertEquals(true, viewModel.uiState.value.unmeteredOnly)
            assertEquals(setOf("manga-1", "manga-2"), scheduler.rescheduledMangaIds)
        } finally {
            collection?.cancel()
            viewModelStore.clear()
        }
    }

    @Test
    fun quietHoursPreferenceSchedulesPendingNotificationDelivery() = runTest {
        val preferences = FakeLibraryPreferencesRepository()
        val deliveryScheduler = RecordingPendingChapterNotificationScheduler()
        val viewModel = SettingsViewModel(
            preferences,
            FakeMangaBackupExporter(),
            FakeMangaBackupImporter(),
            pendingChapterNotificationScheduler = deliveryScheduler,
        )
        val viewModelStore = ViewModelStore().apply { put("settings", viewModel) }
        var collection: Job? = null
        try {
            collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }

            @Test
            fun choosingAutomaticBackupFolderShowsPersistedDateAndFailureStatus() = runTest {
                val automaticBackupManager = RecordingAutomaticBackupManager().apply {
                    status.value = AutomaticBackupStatus(
                        lastSuccessfulBackupAtEpochMillis = 1_800_000_000_000L,
                        lastAttemptFailed = true,
                    )
                }
                val viewModel = SettingsViewModel(
                    FakeLibraryPreferencesRepository(),
                    FakeMangaBackupExporter(),
                    FakeMangaBackupImporter(),
                    automaticBackupManager = automaticBackupManager,
                )
                val viewModelStore = ViewModelStore().apply { put("settings", viewModel) }
                var collection: Job? = null
                try {
                    collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                        viewModel.uiState.collect()
                    }
                    advanceUntilIdle()

                    val folder = Uri.parse("content://backup/tree/library")
                    viewModel.chooseAutomaticBackupFolder(folder)
                    advanceUntilIdle()

                    assertEquals(folder, automaticBackupManager.selectedFolder)
                    assertEquals(true, viewModel.uiState.value.automaticBackupFolderConfigured)
                    assertEquals(
                        1_800_000_000_000L,
                        viewModel.uiState.value.lastAutomaticBackupAtEpochMillis,
                    )
                    assertEquals(true, viewModel.uiState.value.lastAutomaticBackupFailed)
                    assertEquals(false, viewModel.uiState.value.isBackupError)
                } finally {
                    collection?.cancel()
                    viewModelStore.clear()
                }
            }
            advanceUntilIdle()

            val quietHours = QuietHours(isEnabled = false, startMinuteOfDay = 21 * 60, endMinuteOfDay = 7 * 60)
            viewModel.setQuietHours(quietHours)
            advanceUntilIdle()

            assertEquals(quietHours, preferences.quietHours.value)
            assertEquals(quietHours, viewModel.uiState.value.quietHours)
            assertEquals(listOf(0L), deliveryScheduler.scheduledDelays)
        } finally {
            collection?.cancel()
            viewModelStore.clear()
        }
    }

    @Test
    fun backupExportReportsSuccessForSelectedDestination() = runTest {
        val exporter = FakeMangaBackupExporter()
        val viewModel = SettingsViewModel(
            FakeLibraryPreferencesRepository(),
            exporter,
            FakeMangaBackupImporter(),
        )
        val viewModelStore = ViewModelStore().apply { put("settings", viewModel) }
        val destination = Uri.parse("content://backup/test.json")
        var collection: Job? = null
        try {
            collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            viewModel.exportBackup(destination)
            advanceUntilIdle()

            assertEquals(destination, exporter.destination)
            assertEquals(false, viewModel.uiState.value.isBackupInProgress)
            assertEquals(false, viewModel.uiState.value.isBackupError)
            org.junit.Assert.assertNotNull(viewModel.uiState.value.backupMessage)
        } finally {
            collection?.cancel()
            viewModelStore.clear()
        }
    }

    @Test
    fun backupExportReportsFailureWhenSavingFails() = runTest {
        val exporter = FakeMangaBackupExporter().apply { failure = IOException() }
        val viewModel = SettingsViewModel(
            FakeLibraryPreferencesRepository(),
            exporter,
            FakeMangaBackupImporter(),
        )
        val viewModelStore = ViewModelStore().apply { put("settings", viewModel) }
        var collection: Job? = null
        try {
            collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            viewModel.exportBackup(Uri.parse("content://backup/test.json"))
            advanceUntilIdle()

            assertEquals(false, viewModel.uiState.value.isBackupInProgress)
            assertEquals(true, viewModel.uiState.value.isBackupError)
            org.junit.Assert.assertNotNull(viewModel.uiState.value.backupMessage)
        } finally {
            collection?.cancel()
            viewModelStore.clear()
        }
    }

    @Test
    fun backupImportReportsSuccessForSelectedSource() = runTest {
        val importer = FakeMangaBackupImporter()
        val viewModel = SettingsViewModel(
            FakeLibraryPreferencesRepository(),
            FakeMangaBackupExporter(),
            importer,
        )
        val viewModelStore = ViewModelStore().apply { put("settings", viewModel) }
        val source = Uri.parse("content://backup/source.json")
        val events = mutableListOf<SettingsEvent>()
        var collection: Job? = null
        var eventCollection: Job? = null
        try {
            collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            eventCollection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.events.collect { event -> events.add(event) }
            }
            advanceUntilIdle()

            viewModel.importBackup(source)
            advanceUntilIdle()

            assertEquals(source, importer.source)
            assertEquals(false, viewModel.uiState.value.isBackupInProgress)
            assertEquals(true, viewModel.uiState.value.backupMessage?.contains("merged") == true)
            assertEquals(false, viewModel.uiState.value.isBackupError)
            assertEquals(listOf(SettingsEvent.BACKUP_IMPORT_SUCCEEDED), events)
        } finally {
            collection?.cancel()
            eventCollection?.cancel()
            viewModelStore.clear()
        }
    }

    @Test
    fun invalidBackupImportReportsFailureWithoutSuccessMessage() = runTest {
        val importer = FakeMangaBackupImporter().apply {
            failure = IllegalArgumentException("Invalid backup.")
        }
        val viewModel = SettingsViewModel(
            FakeLibraryPreferencesRepository(),
            FakeMangaBackupExporter(),
            importer,
        )
        val viewModelStore = ViewModelStore().apply { put("settings", viewModel) }
        val events = mutableListOf<SettingsEvent>()
        var collection: Job? = null
        var eventCollection: Job? = null
        try {
            collection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            eventCollection = backgroundScope.launch(StandardTestDispatcher(testScheduler)) {
                viewModel.events.collect { event -> events.add(event) }
            }
            advanceUntilIdle()

            viewModel.importBackup(Uri.parse("content://backup/invalid.json"))
            advanceUntilIdle()

            assertEquals(false, viewModel.uiState.value.isBackupInProgress)
            assertEquals(true, viewModel.uiState.value.isBackupError)
            org.junit.Assert.assertNotNull(viewModel.uiState.value.backupMessage)
            assertEquals(emptyList<SettingsEvent>(), events)
        } finally {
            collection?.cancel()
            eventCollection?.cancel()
            viewModelStore.clear()
        }
    }

    private class FakeLibraryPreferencesRepository : LibraryPreferencesRepository {
        val layout = MutableStateFlow(LibraryLayout.LIST)
        val secretAreaLayout = MutableStateFlow(LibraryLayout.LIST)
        val themeMode = MutableStateFlow(AppThemeMode.SYSTEM)
        val monitoringInterval = MutableStateFlow(MonitoringInterval.DEFAULT)
        val unmeteredOnly = MutableStateFlow(false)
        val quietHours = MutableStateFlow(QuietHours.DISABLED)

        override fun observeLayout(): Flow<LibraryLayout> = layout

        override suspend fun setLayout(layout: LibraryLayout) {
            this.layout.value = layout
        }

        override fun observeSecretAreaLayout(): Flow<LibraryLayout> = secretAreaLayout

        override suspend fun setSecretAreaLayout(layout: LibraryLayout) {
            secretAreaLayout.value = layout
        }

        override fun observeSortOrder(): Flow<LibrarySortOrder> =
            MutableStateFlow(LibrarySortOrder.TITLE)

        override suspend fun setSortOrder(sortOrder: LibrarySortOrder) = Unit

        override fun observeThemeMode(): Flow<AppThemeMode> = themeMode

        override suspend fun setThemeMode(themeMode: AppThemeMode) {
            this.themeMode.value = themeMode
        }

        override fun observeMonitoringInterval(): Flow<MonitoringInterval> = monitoringInterval

        override suspend fun setMonitoringInterval(interval: MonitoringInterval) {
            monitoringInterval.value = interval
        }

        override fun observeUnmeteredOnly(): Flow<Boolean> = unmeteredOnly

        override suspend fun setUnmeteredOnly(isEnabled: Boolean) {
            unmeteredOnly.value = isEnabled
        }

        override fun observeQuietHours(): Flow<QuietHours> = quietHours

        override suspend fun setQuietHours(quietHours: QuietHours) {
            this.quietHours.value = quietHours
        }

        override suspend fun hasCompletedPausedOrCompletedMonitoringReactivation(): Boolean = true

        override suspend fun markPausedOrCompletedMonitoringReactivationComplete() = Unit
    }

    private class RecordingMonitoringScheduler : MonitoringScheduler {
        val scheduledIntervals = mutableListOf<MonitoringInterval>()
        var rescheduledMangaIds: Set<String> = emptySet()

        override fun ensurePeriodicMonitoring() = Unit

        override fun ensurePeriodicMonitoring(interval: MonitoringInterval) {
            scheduledIntervals += interval
        }

        override suspend fun enqueueAutomaticMangaCheck(mangaId: String) = Unit

        override suspend fun rescheduleAutomaticMangaChecks(mangaIds: Set<String>) {
            rescheduledMangaIds = mangaIds
        }

        override fun cancelAutomaticMangaCheck(mangaId: String) = Unit
    }

    private class RecordingPendingChapterNotificationScheduler :
        PendingChapterNotificationScheduler {
        val scheduledDelays = mutableListOf<Long>()

        override fun schedulePendingDelivery(delayMillis: Long) {
            scheduledDelays += delayMillis
        }
    }

    private class RecordingAutomaticBackupManager : AutomaticBackupManager {
        val status = MutableStateFlow(AutomaticBackupStatus())
        var selectedFolder: Uri? = null

        override fun observeStatus(): Flow<AutomaticBackupStatus> = status

        override suspend fun selectFolder(uri: Uri) {
            selectedFolder = uri
            status.value = status.value.copy(folderUri = uri.toString())
        }

        override suspend fun runWeeklyBackup() = Unit
    }

    private class FakeMangaBackupExporter : MangaBackupExporter {
        var destination: Uri? = null
        var failure: IOException? = null

        override suspend fun export(destination: Uri) {
            this.destination = destination
            failure?.let { throw it }
        }
    }

    private class FakeMangaBackupImporter : MangaBackupImporter {
        var source: Uri? = null
        var failure: Exception? = null

        override suspend fun importBackup(source: Uri) {
            this.source = source
            failure?.let { throw it }
        }
    }

    private class FakeAppUpdater : AppUpdater {
        var downloadCalled = false

        override suspend fun check(): AppUpdateCheckResult =
            AppUpdateCheckResult.Available(
                AppUpdate(
                    versionName = "0.1.3",
                    publishedAt = null,
                    notes = "Test update",
                    apkUrl = "https://github.com/Sanzenkai01/Manga-Tracker/releases/download/v0.1.3/manga-tracker.apk",
                    checksumUrl = "https://github.com/Sanzenkai01/Manga-Tracker/releases/download/v0.1.3/manga-tracker.apk.sha256",
                ),
            )

        override suspend fun download(
            update: AppUpdate,
            onProgress: (AppUpdateDownloadProgress) -> Unit,
        ): java.io.File {
            downloadCalled = true
            onProgress(
                AppUpdateDownloadProgress(
                    downloadedBytes = 100L,
                    totalBytes = 100L,
                    speedBytesPerSecond = 100L,
                ),
            )
            return java.io.File.createTempFile("manga-tracker-test", ".apk")
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    class SettingsMainDispatcherRule : TestWatcher() {
        private val dispatcher = StandardTestDispatcher()

        override fun starting(description: Description) {
            Dispatchers.setMain(dispatcher)
        }

        override fun finished(description: Description) {
            Dispatchers.resetMain()
        }
    }
}
