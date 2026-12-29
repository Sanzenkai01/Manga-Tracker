package com.sanzenkai.mangatracker.data.backup

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.sanzenkai.mangatracker.core.domain.model.AutomaticBackupStatus
import com.sanzenkai.mangatracker.core.domain.repository.AutomaticBackupPreferencesRepository
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf

interface AutomaticBackupManager {
    fun observeStatus(): Flow<AutomaticBackupStatus>

    suspend fun selectFolder(uri: Uri)

    suspend fun runWeeklyBackup()
}

object NoOpAutomaticBackupManager : AutomaticBackupManager {
    override fun observeStatus(): Flow<AutomaticBackupStatus> =
        flowOf(AutomaticBackupStatus())

    override suspend fun selectFolder(uri: Uri) {
        throw IOException("Automatic backups are not available.")
    }

    override suspend fun runWeeklyBackup() {
        throw IllegalStateException("Automatic backups are not available.")
    }
}

interface AutomaticBackupScheduler {
    fun ensureWeeklyBackup()

    fun cancelWeeklyBackup()
}

data class AutomaticBackupDocument(
    val name: String,
    val uri: Uri,
)

interface AutomaticBackupDocumentStore {
    fun createBackup(folderUri: Uri, name: String): Uri

    fun listBackups(folderUri: Uri): List<AutomaticBackupDocument>

    fun deleteBackup(uri: Uri)
}

class SafAutomaticBackupDocumentStore(
    private val contentResolver: ContentResolver,
) : AutomaticBackupDocumentStore {
    override fun createBackup(folderUri: Uri, name: String): Uri =
        DocumentsContract.createDocument(
            contentResolver,
            folderUri,
            "application/json",
            name,
        ) ?: throw IOException("The selected folder could not create a backup file.")

    override fun listBackups(folderUri: Uri): List<AutomaticBackupDocument> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            folderUri,
            DocumentsContract.getTreeDocumentId(folderUri),
        )
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        val cursor = contentResolver.query(childrenUri, columns, null, null, null)
            ?: throw IOException("The selected backup folder could not be read.")
        return cursor.use { result ->
            buildList {
                while (result.moveToNext()) {
                    val name = result.getString(
                        result.getColumnIndexOrThrow(
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        ),
                    ) ?: continue
                    val mimeType = result.getString(
                        result.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE),
                    )
                    if (
                        !name.startsWith(AUTOMATIC_BACKUP_PREFIX) ||
                        !name.endsWith(AUTOMATIC_BACKUP_SUFFIX) ||
                        mimeType == DocumentsContract.Document.MIME_TYPE_DIR
                    ) {
                        continue
                    }
                    val documentId = result.getString(
                        result.getColumnIndexOrThrow(
                            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        ),
                    ) ?: continue
                    add(
                        AutomaticBackupDocument(
                            name = name,
                            uri = DocumentsContract.buildDocumentUriUsingTree(folderUri, documentId),
                        ),
                    )
                }
            }
        }
    }

    override fun deleteBackup(uri: Uri) {
        if (contentResolver.delete(uri, null, null) <= 0) {
            throw IOException("An older automatic backup could not be removed.")
        }
    }

    private companion object {
        const val AUTOMATIC_BACKUP_PREFIX = "manga-tracker-auto-backup-"
        const val AUTOMATIC_BACKUP_SUFFIX = ".json"
    }
}

class DefaultAutomaticBackupManager(
    private val contentResolver: ContentResolver,
    private val preferencesRepository: AutomaticBackupPreferencesRepository,
    private val backupScheduler: AutomaticBackupScheduler,
    private val documentStore: AutomaticBackupDocumentStore,
    private val backupExporter: MangaBackupExporter,
    private val nowEpochMillis: () -> Long = { System.currentTimeMillis() },
) : AutomaticBackupManager {
    override fun observeStatus(): Flow<AutomaticBackupStatus> =
        preferencesRepository.observeAutomaticBackupStatus()

    override suspend fun selectFolder(uri: Uri) {
        val previousFolder = preferencesRepository.observeAutomaticBackupStatus()
            .first()
            .folderUri
            ?.let(Uri::parse)
        contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        preferencesRepository.setAutomaticBackupFolder(uri.toString())
        backupScheduler.ensureWeeklyBackup()
        if (previousFolder != null && previousFolder != uri) {
            try {
                contentResolver.releasePersistableUriPermission(
                    previousFolder,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (error: SecurityException) {
                Log.w(
                    TAG,
                    "The previous automatic backup folder permission could not be released.",
                    error,
                )
            }
        }
    }

    override suspend fun runWeeklyBackup() {
        var destination: Uri? = null
        var exportCompleted = false
        try {
            val folderUri = preferencesRepository.observeAutomaticBackupStatus()
                .first()
                .folderUri
                ?.let(Uri::parse)
                ?: throw IllegalStateException("Choose a folder for automatic backups first.")
            val createdDestination =
                documentStore.createBackup(folderUri, backupFileName(nowEpochMillis()))
            destination = createdDestination
            backupExporter.export(createdDestination)
            exportCompleted = true
            documentStore.listBackups(folderUri)
                .sortedByDescending(AutomaticBackupDocument::name)
                .drop(MAX_BACKUP_FILES)
                .forEach { documentStore.deleteBackup(it.uri) }
            preferencesRepository.recordAutomaticBackupSuccess(nowEpochMillis())
        } catch (error: CancellationException) {
            if (!exportCompleted) destination?.let { deletePartialBackup(it, error) }
            throw error
        } catch (error: Exception) {
            if (!exportCompleted) destination?.let { deletePartialBackup(it, error) }
            try {
                preferencesRepository.recordAutomaticBackupFailure()
            } catch (statusError: IOException) {
                error.addSuppressed(statusError)
            }
            throw error
        }
    }

    private fun deletePartialBackup(uri: Uri, failure: Exception) {
        try {
            documentStore.deleteBackup(uri)
        } catch (cleanupError: IOException) {
            failure.addSuppressed(cleanupError)
        } catch (cleanupError: SecurityException) {
            failure.addSuppressed(cleanupError)
        }
    }

    private fun backupFileName(epochMillis: Long): String =
        AUTOMATIC_BACKUP_PREFIX +
            FILE_TIMESTAMP_FORMATTER.format(Instant.ofEpochMilli(epochMillis)) +
            AUTOMATIC_BACKUP_SUFFIX

    private companion object {
        const val MAX_BACKUP_FILES = 3
        const val AUTOMATIC_BACKUP_PREFIX = "manga-tracker-auto-backup-"
        const val AUTOMATIC_BACKUP_SUFFIX = ".json"
        val FILE_TIMESTAMP_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss.SSS", Locale.ROOT)
                .withZone(ZoneOffset.UTC)
        const val TAG = "AutomaticBackupManager"
    }
}
