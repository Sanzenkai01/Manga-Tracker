package com.sanzenkai.mangatracker.core.domain.repository

import com.sanzenkai.mangatracker.core.domain.model.MangaBackupSnapshot

interface SecretMangaBackupRepository {
    suspend fun createSecretBackupSnapshot(exportedAtEpochMillis: Long): MangaBackupSnapshot

    suspend fun restoreSecretBackup(snapshot: MangaBackupSnapshot)
}
