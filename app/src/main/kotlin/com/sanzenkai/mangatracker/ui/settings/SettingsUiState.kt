package com.sanzenkai.mangatracker.ui.settings

import com.sanzenkai.mangatracker.core.domain.model.AppThemeMode
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.MonitoringInterval
import com.sanzenkai.mangatracker.core.domain.model.QuietHours
import com.sanzenkai.mangatracker.update.AppUpdate
import com.sanzenkai.mangatracker.update.AppUpdateDownloadProgress
import java.io.File

data class SettingsUiState(
    val isLoading: Boolean = true,
    val isThemePreferenceLoaded: Boolean = false,
    val libraryLayout: LibraryLayout = LibraryLayout.LIST,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val monitoringInterval: MonitoringInterval = MonitoringInterval.DEFAULT,
    val unmeteredOnly: Boolean = false,
    val quietHours: QuietHours = QuietHours.DISABLED,
    val error: String? = null,
    val isBackupInProgress: Boolean = false,
    val isBackupImporting: Boolean = false,
    val backupMessage: String? = null,
    val isBackupError: Boolean = false,
    val automaticBackupFolderConfigured: Boolean = false,
    val lastAutomaticBackupAtEpochMillis: Long? = null,
    val lastAutomaticBackupFailed: Boolean = false,
    val appUpdate: AppUpdate? = null,
    val isAppUpdateChecking: Boolean = false,
    val isAppUpdateDownloading: Boolean = false,
    val isAppUpdatePromptDismissed: Boolean = false,
    val isStartupAppUpdateFlow: Boolean = false,
    val appUpdateDownloadProgress: AppUpdateDownloadProgress =
        AppUpdateDownloadProgress(0L, 0L, 0L),
    val appUpdateDownloadedFile: File? = null,
    val appUpdateMessage: String? = null,
    val isAppUpdateError: Boolean = false,
    val appVersionName: String = "0.1.0",
) {
    val shouldShowStartupAppUpdateFlow: Boolean
        get() = isStartupAppUpdateFlow &&
            !isAppUpdatePromptDismissed &&
            (isAppUpdateChecking || isAppUpdateDownloading || appUpdate != null)
}
