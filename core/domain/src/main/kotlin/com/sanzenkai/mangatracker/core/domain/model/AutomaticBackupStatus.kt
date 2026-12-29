package com.sanzenkai.mangatracker.core.domain.model

data class AutomaticBackupStatus(
    val folderUri: String? = null,
    val lastSuccessfulBackupAtEpochMillis: Long? = null,
    val lastAttemptFailed: Boolean = false,
)
