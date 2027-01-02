package com.sanzenkai.mangatracker.core.data.preferences

import com.sanzenkai.mangatracker.core.domain.model.AppThemeMode
import com.sanzenkai.mangatracker.core.domain.model.AutomaticBackupStatus
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.LibrarySortOrder
import com.sanzenkai.mangatracker.core.domain.model.MonitoringInterval
import com.sanzenkai.mangatracker.core.domain.model.QuietHours
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DataStoreLibraryPreferencesRepositoryTest {
    @Test
    fun secretAreaLayoutDefaultsToListAndPersistsSeparatelyFromLibraryLayout() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repository = DataStoreLibraryPreferencesRepository(context)

        assertEquals(LibraryLayout.LIST, repository.observeSecretAreaLayout().first())

        repository.setLayout(LibraryLayout.LIST)
        repository.setSecretAreaLayout(LibraryLayout.GRID)

        val reopenedRepository = DataStoreLibraryPreferencesRepository(context)
        assertEquals(LibraryLayout.GRID, reopenedRepository.observeSecretAreaLayout().first())
        assertEquals(LibraryLayout.LIST, reopenedRepository.observeLayout().first())
    }

    @Test
    fun themeModeDefaultsToSystemAndPersistsAcrossRepositoryInstances() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repository = DataStoreLibraryPreferencesRepository(context)

        assertEquals(AppThemeMode.SYSTEM, repository.observeThemeMode().first())

        repository.setThemeMode(AppThemeMode.DARK)

        assertEquals(
            AppThemeMode.DARK,
            DataStoreLibraryPreferencesRepository(context).observeThemeMode().first(),
        )
    }

    @Test
    fun monitoringIntervalDefaultsToOneHourAndPersistsAcrossRepositoryInstances() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repository = DataStoreLibraryPreferencesRepository(context)

        assertEquals(MonitoringInterval.ONE_HOUR, repository.observeMonitoringInterval().first())

        repository.setMonitoringInterval(MonitoringInterval.SIX_HOURS)

        assertEquals(
            MonitoringInterval.SIX_HOURS,
            DataStoreLibraryPreferencesRepository(context).observeMonitoringInterval().first(),
        )
    }

    @Test
    fun librarySortOrderPersistsAcrossRepositoryInstances() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repository = DataStoreLibraryPreferencesRepository(context)

        repository.setSortOrder(LibrarySortOrder.UNREAD_COUNT)

        assertEquals(
            LibrarySortOrder.UNREAD_COUNT,
            DataStoreLibraryPreferencesRepository(context).observeSortOrder().first(),
        )
    }

    @Test
    fun unmeteredOnlyPreferencePersistsAcrossRepositoryInstances() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repository = DataStoreLibraryPreferencesRepository(context)

        assertEquals(false, repository.observeUnmeteredOnly().first())
        repository.setUnmeteredOnly(true)

        assertEquals(
            true,
            DataStoreLibraryPreferencesRepository(context).observeUnmeteredOnly().first(),
        )
    }

    @Test
    fun quietHoursPersistAcrossRepositoryInstances() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repository = DataStoreLibraryPreferencesRepository(context)
        val quietHours = QuietHours(
            isEnabled = true,
            startMinuteOfDay = 21 * QuietHours.MINUTES_PER_HOUR + 30,
            endMinuteOfDay = 7 * QuietHours.MINUTES_PER_HOUR,
        )

        repository.setQuietHours(quietHours)

        assertEquals(
            quietHours,
            DataStoreLibraryPreferencesRepository(context).observeQuietHours().first(),
        )
    }

    @Test
    fun pausedOrCompletedMonitoringReactivationMarkerPersists() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repository = DataStoreLibraryPreferencesRepository(context)

        repository.markPausedOrCompletedMonitoringReactivationComplete()

        assertEquals(
            true,
            DataStoreLibraryPreferencesRepository(context)
                .hasCompletedPausedOrCompletedMonitoringReactivation(),
        )
        repository.markPausedOrCompletedMonitoringReactivationComplete()
        assertEquals(
            true,
            repository.hasCompletedPausedOrCompletedMonitoringReactivation(),
        )
    }

    @Test
    fun automaticBackupFolderAndStatusPersistAndSuccessClearsFailure() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repository = DataStoreLibraryPreferencesRepository(context)
        val folderUri = "content://com.android.externalstorage.documents/tree/primary%3ADocuments"

        repository.recordAutomaticBackupSuccess(1_700_000_000_000L)
        repository.setAutomaticBackupFolder(folderUri)
        repository.recordAutomaticBackupFailure()

        assertEquals(
            AutomaticBackupStatus(
                folderUri = folderUri,
                lastSuccessfulBackupAtEpochMillis = 1_700_000_000_000L,
                lastAttemptFailed = true,
            ),
            DataStoreLibraryPreferencesRepository(context)
                .observeAutomaticBackupStatus()
                .first(),
        )

        repository.recordAutomaticBackupSuccess(1_800_000_000_000L)

        assertEquals(
            AutomaticBackupStatus(
                folderUri = folderUri,
                lastSuccessfulBackupAtEpochMillis = 1_800_000_000_000L,
                lastAttemptFailed = false,
            ),
            DataStoreLibraryPreferencesRepository(context)
                .observeAutomaticBackupStatus()
                .first(),
        )
    }
}
