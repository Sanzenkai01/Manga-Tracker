package com.sanzenkai.mangatracker.core.domain.repository

import com.sanzenkai.mangatracker.core.domain.model.AutomaticBackupStatus
import kotlinx.coroutines.flow.Flow

interface AutomaticBackupPreferencesRepository {
    fun observeAutomaticBackupStatus(): Flow<AutomaticBackupStatus>

    suspend fun setAutomaticBackupFolder(uri: String)

    suspend fun recordAutomaticBackupSuccess(atEpochMillis: Long)

    suspend fun recordAutomaticBackupFailure()
}
