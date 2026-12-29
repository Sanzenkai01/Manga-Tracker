package com.sanzenkai.mangatracker.data.backup

import android.net.Uri
import com.sanzenkai.mangatracker.core.domain.model.AutomaticBackupStatus
import com.sanzenkai.mangatracker.core.domain.repository.AutomaticBackupPreferencesRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE, application = android.app.Application::class)
class AutomaticBackupManagerTest {
    @Test
    fun successfulWeeklyBackupRetainsOnlyTheThreeNewestFiles() = runBlocking {
        val folderUri = Uri.parse("content://backup/tree/library")
        val documentStore = RecordingAutomaticBackupDocumentStore(
            listOf(
                "manga-tracker-auto-backup-2026-01-01_00-00-00.000.json",
                "manga-tracker-auto-backup-2026-01-02_00-00-00.000.json",
                "manga-tracker-auto-backup-2026-01-03_00-00-00.000.json",
                "manga-tracker-auto-backup-2026-01-04_00-00-00.000.json",
            ),
        )
        val preferences = RecordingAutomaticBackupPreferences(folderUri)
        val manager = manager(
            preferences = preferences,
            documentStore = documentStore,
            nowEpochMillis = { 1_800_000_000_000L },
        )

        manager.runWeeklyBackup()

        assertEquals(3, documentStore.backups.size)
        assertTrue(
            documentStore.backups.any {
                it.name == "manga-tracker-auto-backup-2026-01-04_00-00-00.000.json"
            },
        )
        assertTrue(
            documentStore.backups.any {
                it.name == "manga-tracker-auto-backup-2027-01-15_08-00-00.000.json"
            },
        )
        assertFalse(
            documentStore.backups.any {
                it.name == "manga-tracker-auto-backup-2026-01-02_00-00-00.000.json"
            },
        )
        assertEquals(1_800_000_000_000L, preferences.observeAutomaticBackupStatus().first()
            .lastSuccessfulBackupAtEpochMillis)
        assertFalse(preferences.observeAutomaticBackupStatus().first().lastAttemptFailed)
    }

    @Test
    fun exportFailureDeletesPartialFileAndPersistsFailureStatus() = runBlocking {
        val folderUri = Uri.parse("content://backup/tree/library")
        val documentStore = RecordingAutomaticBackupDocumentStore()
        val preferences = RecordingAutomaticBackupPreferences(folderUri)
        val manager = manager(
            preferences = preferences,
            documentStore = documentStore,
            exporter = object : MangaBackupExporter {
                override suspend fun export(destination: Uri) {
                    throw IOException("The document provider rejected the write.")
                }
            },
        )

        try {
            manager.runWeeklyBackup()
            throw AssertionError("Expected the export failure to propagate.")
        } catch (_: IOException) {
            assertTrue(documentStore.backups.isEmpty())
            assertTrue(preferences.observeAutomaticBackupStatus().first().lastAttemptFailed)
        }
    }

    private fun manager(
        preferences: RecordingAutomaticBackupPreferences,
        documentStore: RecordingAutomaticBackupDocumentStore,
        exporter: MangaBackupExporter = object : MangaBackupExporter {
            override suspend fun export(destination: Uri) = Unit
        },
        nowEpochMillis: () -> Long = { 1_800_000_000_000L },
    ) = DefaultAutomaticBackupManager(
        contentResolver = RuntimeEnvironment.getApplication().contentResolver,
        preferencesRepository = preferences,
        backupScheduler = RecordingAutomaticBackupScheduler(),
        documentStore = documentStore,
        backupExporter = exporter,
        nowEpochMillis = nowEpochMillis,
    )

    private class RecordingAutomaticBackupPreferences(folderUri: Uri) :
        AutomaticBackupPreferencesRepository {
        private val status = MutableStateFlow(
            AutomaticBackupStatus(folderUri = folderUri.toString()),
        )

        override fun observeAutomaticBackupStatus(): Flow<AutomaticBackupStatus> = status

        override suspend fun setAutomaticBackupFolder(uri: String) {
            status.value = status.value.copy(folderUri = uri)
        }

        override suspend fun recordAutomaticBackupSuccess(atEpochMillis: Long) {
            status.value = status.value.copy(
                lastSuccessfulBackupAtEpochMillis = atEpochMillis,
                lastAttemptFailed = false,
            )
        }

        override suspend fun recordAutomaticBackupFailure() {
            status.value = status.value.copy(lastAttemptFailed = true)
        }
    }

    private class RecordingAutomaticBackupScheduler : AutomaticBackupScheduler {
        override fun ensureWeeklyBackup() = Unit

        override fun cancelWeeklyBackup() = Unit
    }

    private class RecordingAutomaticBackupDocumentStore(
        initialNames: List<String> = emptyList(),
    ) : AutomaticBackupDocumentStore {
        val backups = initialNames.mapIndexed { index, name ->
            AutomaticBackupDocument(name, Uri.parse("content://backup/$index"))
        }.toMutableList()

        override fun createBackup(folderUri: Uri, name: String): Uri {
            val uri = Uri.parse("content://backup/${backups.size}")
            backups += AutomaticBackupDocument(name, uri)
            return uri
        }

        override fun listBackups(folderUri: Uri): List<AutomaticBackupDocument> =
            backups.toList()

        override fun deleteBackup(uri: Uri) {
            backups.removeAll { it.uri == uri }
        }
    }
}
