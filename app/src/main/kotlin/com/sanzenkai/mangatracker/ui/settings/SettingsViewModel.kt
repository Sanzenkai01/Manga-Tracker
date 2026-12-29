package com.sanzenkai.mangatracker.ui.settings

import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanzenkai.mangatracker.core.localization.localizedMessage
import com.sanzenkai.mangatracker.core.domain.model.AppThemeMode
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.MonitoringInterval
import com.sanzenkai.mangatracker.core.domain.model.QuietHours
import com.sanzenkai.mangatracker.core.domain.repository.LibraryPreferencesRepository
import com.sanzenkai.mangatracker.data.backup.AutomaticBackupManager
import com.sanzenkai.mangatracker.data.backup.MangaBackupExporter
import com.sanzenkai.mangatracker.data.backup.MangaBackupImporter
import com.sanzenkai.mangatracker.data.backup.NoOpAutomaticBackupManager
import com.sanzenkai.mangatracker.monitoring.MonitoringScheduler
import com.sanzenkai.mangatracker.monitoring.NoOpMonitoringScheduler
import com.sanzenkai.mangatracker.notifications.NoOpPendingChapterNotificationScheduler
import com.sanzenkai.mangatracker.notifications.PendingChapterNotificationScheduler
import com.sanzenkai.mangatracker.update.AppUpdate
import com.sanzenkai.mangatracker.update.AppUpdateCheckResult
import com.sanzenkai.mangatracker.update.AppUpdateDownloadProgress
import com.sanzenkai.mangatracker.update.AppUpdater
import com.sanzenkai.mangatracker.update.AppUpdateInstaller
import com.sanzenkai.mangatracker.update.NoOpAppUpdater
import java.io.IOException
import java.time.ZonedDateTime
import org.json.JSONException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

class SettingsViewModel(
    private val preferencesRepository: LibraryPreferencesRepository,
    private val mangaBackupExporter: MangaBackupExporter,
    private val mangaBackupImporter: MangaBackupImporter,
    private val monitoringScheduler: MonitoringScheduler = NoOpMonitoringScheduler,
    private val appUpdater: AppUpdater = NoOpAppUpdater,
    private val appVersionName: String = "0.1.0",
    private val pendingChapterNotificationScheduler: PendingChapterNotificationScheduler =
        NoOpPendingChapterNotificationScheduler,
    private val activeMonitoredMangaIds: suspend () -> Set<String> = { emptySet() },
    private val automaticBackupManager: AutomaticBackupManager = NoOpAutomaticBackupManager,
) : ViewModel() {
    private val actionError = MutableStateFlow<String?>(null)
    private val backupState = MutableStateFlow(BackupUiState())
    private val appUpdateState = MutableStateFlow(AppUpdateUiState())
    private val navigationEvents = Channel<SettingsEvent>(Channel.BUFFERED)

    val events = navigationEvents.receiveAsFlow()

    init {
        checkForAppUpdate(isStartupCheck = true)
    }

    private val preferencesState = combine(
        preferencesRepository.observeLayout(),
        preferencesRepository.observeThemeMode(),
        preferencesRepository.observeMonitoringInterval(),
    ) { layout, themeMode, monitoringInterval ->
        SettingsPreferencesState(
            libraryLayout = layout,
            themeMode = themeMode,
            monitoringInterval = monitoringInterval,
        )
    }
        .combine(preferencesRepository.observeUnmeteredOnly()) { state, unmeteredOnly ->
            state.copy(unmeteredOnly = unmeteredOnly)
        }
        .combine(preferencesRepository.observeQuietHours()) { state, quietHours ->
            state.copy(quietHours = quietHours)
        }

    val uiState = combine(
        preferencesState,
        actionError,
        backupState,
    ) { preferences, error, backup ->
        SettingsUiState(
            isLoading = false,
            isThemePreferenceLoaded = true,
            libraryLayout = preferences.libraryLayout,
            themeMode = preferences.themeMode,
            monitoringInterval = preferences.monitoringInterval,
            unmeteredOnly = preferences.unmeteredOnly,
            quietHours = preferences.quietHours,
            error = error,
            isBackupInProgress = backup.isInProgress,
            isBackupImporting = backup.isImporting,
            backupMessage = backup.message,
            isBackupError = backup.isError,
        )
    }
        .combine(automaticBackupManager.observeStatus()) { state, automaticBackup ->
            state.copy(
                automaticBackupFolderConfigured = automaticBackup.folderUri != null,
                lastAutomaticBackupAtEpochMillis =
                    automaticBackup.lastSuccessfulBackupAtEpochMillis,
                lastAutomaticBackupFailed = automaticBackup.lastAttemptFailed,
            )
        }
        .combine(appUpdateState) { state, appUpdate ->
            state.copy(
                appUpdate = appUpdate.update,
                isAppUpdateChecking = appUpdate.isChecking,
                isAppUpdateDownloading = appUpdate.isDownloading,
                isAppUpdatePromptDismissed = appUpdate.isPromptDismissed,
                isStartupAppUpdateFlow = appUpdate.isStartupFlow,
                appUpdateDownloadProgress = appUpdate.progress,
                appUpdateDownloadedFile = appUpdate.downloadedFile,
                appUpdateMessage = appUpdate.message,
                isAppUpdateError = appUpdate.isError,
                appVersionName = appVersionName,
            )
        }
        .catch { error ->
            emit(
                SettingsUiState(
                    isLoading = false,
                    error = localizedMessage(
                        english = "Settings could not be loaded.",
                        portugueseBrazilian = "Não foi possível carregar as configurações.",
                    ),
                ),
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState(),
        )

    fun setLibraryLayout(layout: LibraryLayout) {
        viewModelScope.launch {
            try {
                preferencesRepository.setLayout(layout)
                actionError.value = null
            } catch (error: IOException) {
                actionError.value = localizedMessage(
                    english = "The library layout could not be saved.",
                    portugueseBrazilian = "Não foi possível salvar a visualização da biblioteca.",
                )
            }
        }
    }

    fun setThemeMode(themeMode: AppThemeMode) {
        viewModelScope.launch {
            try {
                preferencesRepository.setThemeMode(themeMode)
                actionError.value = null
            } catch (error: IOException) {
                actionError.value = localizedMessage(
                    english = "The app theme could not be saved.",
                    portugueseBrazilian = "Não foi possível salvar o tema do aplicativo.",
                )
            }
        }
    }

    fun setMonitoringInterval(interval: MonitoringInterval) {
        viewModelScope.launch {
            try {
                preferencesRepository.setMonitoringInterval(interval)
            } catch (error: IOException) {
                actionError.value = localizedMessage(
                    english = "The monitoring interval could not be saved.",
                    portugueseBrazilian = "Não foi possível salvar o intervalo de monitoramento.",
                )
                return@launch
            }
            try {
                monitoringScheduler.ensurePeriodicMonitoring(interval)
                actionError.value = null
            } catch (error: IllegalStateException) {
                actionError.value = localizedMessage(
                    english = "The interval was saved, but the periodic schedule could not be updated.",
                    portugueseBrazilian = "O intervalo foi salvo, mas não foi possível atualizar o agendamento periódico.",
                )
            }
        }
    }

    fun setUnmeteredOnly(isEnabled: Boolean) {
        viewModelScope.launch {
            try {
                preferencesRepository.setUnmeteredOnly(isEnabled)
            } catch (error: IOException) {
                actionError.value = localizedMessage(
                    english = "The unmetered-network preference could not be saved.",
                    portugueseBrazilian = "Não foi possível salvar a preferência de rede não tarifada.",
                )
                return@launch
            }
            try {
                monitoringScheduler.rescheduleAutomaticMangaChecks(activeMonitoredMangaIds())
                actionError.value = null
            } catch (error: IOException) {
                actionError.value = localizedMessage(
                    english = "The preference was saved, but automatic checks could not be rescheduled.",
                    portugueseBrazilian = "A preferência foi salva, mas não foi possível reagendar as buscas automáticas.",
                )
            } catch (error: SQLiteException) {
                actionError.value = localizedMessage(
                    english = "The preference was saved, but automatic checks could not be rescheduled.",
                    portugueseBrazilian = "A preferência foi salva, mas não foi possível reagendar as buscas automáticas.",
                )
            } catch (error: IllegalStateException) {
                actionError.value = localizedMessage(
                    english = "The preference was saved, but automatic checks could not be rescheduled.",
                    portugueseBrazilian = "A preferência foi salva, mas não foi possível reagendar as buscas automáticas.",
                )
            }
        }
    }

    fun setQuietHours(quietHours: QuietHours) {
        viewModelScope.launch {
            try {
                preferencesRepository.setQuietHours(quietHours)
            } catch (error: IOException) {
                actionError.value = localizedMessage(
                    english = "Quiet hours could not be saved.",
                    portugueseBrazilian = "Não foi possível salvar o horário silencioso.",
                )
                return@launch
            }
            try {
                pendingChapterNotificationScheduler.schedulePendingDelivery(
                    quietHours.delayUntilEndMillis(ZonedDateTime.now()),
                )
                actionError.value = null
            } catch (error: IllegalStateException) {
                actionError.value = localizedMessage(
                    english = "Quiet hours were saved, but pending notifications could not be scheduled.",
                    portugueseBrazilian = "O horário silencioso foi salvo, mas não foi possível agendar os avisos pendentes.",
                )
            }
        }
    }

    fun checkForAppUpdate() {
        checkForAppUpdate(isStartupCheck = false)
    }

    private fun checkForAppUpdate(isStartupCheck: Boolean) {
        if (appUpdateState.value.isChecking || appUpdateState.value.isDownloading) return
        appUpdateState.value = AppUpdateUiState(
            isChecking = true,
            isStartupFlow = isStartupCheck,
        )
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val nextState = try {
                when (val result = appUpdater.check()) {
                    is AppUpdateCheckResult.Available ->
                        AppUpdateUiState(
                            update = result.update,
                            isStartupFlow = isStartupCheck,
                        )
                    AppUpdateCheckResult.UpToDate ->
                        AppUpdateUiState(
                            message = localizedMessage(
                                english = "Manga Tracker is up to date.",
                                portugueseBrazilian = "O Manga Tracker está atualizado.",
                            ),
                            isStartupFlow = isStartupCheck,
                        )
                    AppUpdateCheckResult.RateLimited ->
                        AppUpdateUiState(
                            message = localizedMessage(
                                english = "GitHub update checks are temporarily limited. Try again later.",
                                portugueseBrazilian = "As verificações no GitHub estão temporariamente limitadas. Tente novamente mais tarde.",
                            ),
                            isError = true,
                            isStartupFlow = isStartupCheck,
                        )
                    is AppUpdateCheckResult.Error ->
                        AppUpdateUiState(
                            message = result.message,
                            isError = true,
                            isStartupFlow = isStartupCheck,
                        )
                }
            } catch (_: IOException) {
                AppUpdateUiState(
                    message = localizedMessage(
                        english = "The update could not be checked.",
                        portugueseBrazilian = "Não foi possível verificar a atualização.",
                    ),
                    isError = true,
                    isStartupFlow = isStartupCheck,
                )
            } catch (_: JSONException) {
                AppUpdateUiState(
                    message = localizedMessage(
                        english = "GitHub returned an invalid update response.",
                        portugueseBrazilian = "O GitHub retornou uma resposta de atualização inválida.",
                    ),
                    isError = true,
                    isStartupFlow = isStartupCheck,
                )
            } catch (_: IllegalArgumentException) {
                AppUpdateUiState(
                    message = localizedMessage(
                        english = "GitHub returned an unsupported update.",
                        portugueseBrazilian = "O GitHub retornou uma atualização incompatível.",
                    ),
                    isError = true,
                    isStartupFlow = isStartupCheck,
                )
            }
            val elapsed = System.currentTimeMillis() - startedAt
            delay((MIN_APP_UPDATE_CHECK_DISPLAY_MILLIS - elapsed).coerceAtLeast(0L))
            appUpdateState.value = nextState
        }
    }

    private companion object {
        const val MIN_APP_UPDATE_CHECK_DISPLAY_MILLIS = 800L
    }

    fun downloadAppUpdate(update: AppUpdate) {
        val currentState = appUpdateState.value
        if (currentState.isDownloading || currentState.downloadedFile != null) return
        appUpdateState.value = currentState.copy(
            update = update,
            isDownloading = true,
            progress = AppUpdateDownloadProgress(0L, 0L, 0L),
            message = null,
            isError = false,
        )
        viewModelScope.launch {
            try {
                val file = appUpdater.download(update) { progress ->
                    appUpdateState.value = appUpdateState.value.copy(progress = progress)
                }
                appUpdateState.value = appUpdateState.value.copy(
                    isDownloading = false,
                    downloadedFile = file,
                    message = null,
                )
            } catch (error: IOException) {
                appUpdateState.value = appUpdateState.value.copy(
                    isDownloading = false,
                    message = error.message ?: localizedMessage(
                        english = "The update could not be downloaded.",
                        portugueseBrazilian = "Não foi possível baixar a atualização.",
                    ),
                    isError = true,
                )
            } catch (_: IllegalStateException) {
                appUpdateState.value = appUpdateState.value.copy(
                    isDownloading = false,
                    message = localizedMessage(
                        english = "The update could not be downloaded.",
                        portugueseBrazilian = "Não foi possível baixar a atualização.",
                    ),
                    isError = true,
                )
            }
        }
    }

    fun dismissAppUpdatePrompt() {
        if (appUpdateState.value.update != null) {
            appUpdateState.value = appUpdateState.value.copy(isPromptDismissed = true)
        }
    }

    fun dismissAppUpdate() {
        appUpdateState.value = AppUpdateUiState()
    }

    fun exportBackup(destination: Uri) {
        if (backupState.value.isInProgress) return
        backupState.value = BackupUiState(isInProgress = true)
        viewModelScope.launch {
            try {
                mangaBackupExporter.export(destination)
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "Backup saved.",
                        portugueseBrazilian = "Backup salvo.",
                    ),
                )
            } catch (error: IOException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The backup could not be saved. Choose another location and try again.",
                        portugueseBrazilian = "Não foi possível salvar o backup. Escolha outro local e tente novamente.",
                    ),
                    isError = true,
                )
            } catch (error: SecurityException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The selected location did not allow the backup to be saved.",
                        portugueseBrazilian = "O local escolhido não permitiu salvar o backup.",
                    ),
                    isError = true,
                )
            } catch (error: SQLiteException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The saved library could not be read for the backup.",
                        portugueseBrazilian = "Não foi possível ler a biblioteca salva para criar o backup.",
                    ),
                    isError = true,
                )
            } catch (error: JSONException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The backup file could not be created.",
                        portugueseBrazilian = "Não foi possível criar o arquivo de backup.",
                    ),
                    isError = true,
                )
            } catch (error: IllegalArgumentException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The selected location could not be used for the backup.",
                        portugueseBrazilian = "Não foi possível usar o local escolhido para o backup.",
                    ),
                    isError = true,
                )
            } catch (error: IllegalStateException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The saved library could not be read for the backup.",
                        portugueseBrazilian = "Não foi possível ler a biblioteca salva para criar o backup.",
                    ),
                    isError = true,
                )
            }
        }
    }

    fun chooseAutomaticBackupFolder(folder: Uri) {
        viewModelScope.launch {
            try {
                automaticBackupManager.selectFolder(folder)
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "Weekly automatic backups are enabled for this folder.",
                        portugueseBrazilian = "Os backups automáticos semanais foram ativados nesta pasta.",
                    ),
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: IOException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The folder could not be saved for automatic backups.",
                        portugueseBrazilian = "Não foi possível salvar a pasta para os backups automáticos.",
                    ),
                    isError = true,
                )
            } catch (error: SecurityException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The app could not keep access to that folder. Choose it again.",
                        portugueseBrazilian = "O app não conseguiu manter o acesso a essa pasta. Escolha-a novamente.",
                    ),
                    isError = true,
                )
            } catch (error: IllegalArgumentException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "That folder cannot be used for automatic backups.",
                        portugueseBrazilian = "Essa pasta não pode ser usada para backups automáticos.",
                    ),
                    isError = true,
                )
            } catch (error: IllegalStateException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The weekly backup could not be scheduled.",
                        portugueseBrazilian = "Não foi possível agendar o backup semanal.",
                    ),
                    isError = true,
                )
            }
        }
    }

    fun importBackup(source: Uri) {
        if (backupState.value.isInProgress) return
        backupState.value = BackupUiState(isInProgress = true, isImporting = true)
        viewModelScope.launch {
            try {
                mangaBackupImporter.importBackup(source)
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "Backup loaded. Existing library data was preserved and merged.",
                        portugueseBrazilian = "Backup carregado. Os dados existentes foram mantidos e mesclados.",
                    ),
                )
                navigationEvents.send(SettingsEvent.BACKUP_IMPORT_SUCCEEDED)
            } catch (error: IOException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The backup could not be opened. No library data was changed.",
                        portugueseBrazilian = "Não foi possível abrir o backup. Nenhum dado da biblioteca foi alterado.",
                    ),
                    isError = true,
                )
            } catch (error: SecurityException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The selected file could not be accessed. No library data was changed.",
                        portugueseBrazilian = "Não foi possível acessar o arquivo selecionado. Nenhum dado da biblioteca foi alterado.",
                    ),
                    isError = true,
                )
            } catch (error: SQLiteException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The backup could not be merged. Your current library was kept unchanged.",
                        portugueseBrazilian = "Não foi possível mesclar o backup. Sua biblioteca atual foi mantida sem alterações.",
                    ),
                    isError = true,
                )
            } catch (error: JSONException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The file is not a valid Manga Tracker backup. No library data was changed.",
                        portugueseBrazilian = "O arquivo não é um backup válido do Manga Tracker. Nenhum dado da biblioteca foi alterado.",
                    ),
                    isError = true,
                )
            } catch (error: IllegalArgumentException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The backup is invalid or unsupported. No library data was changed.",
                        portugueseBrazilian = "O backup é inválido ou incompatível. Nenhum dado da biblioteca foi alterado.",
                    ),
                    isError = true,
                )
            } catch (error: IllegalStateException) {
                backupState.value = BackupUiState(
                    message = localizedMessage(
                        english = "The backup could not be merged. Your current library was kept unchanged.",
                        portugueseBrazilian = "Não foi possível mesclar o backup. Sua biblioteca atual foi mantida sem alterações.",
                    ),
                    isError = true,
                )
            }

        }
    }

    private data class BackupUiState(
        val isInProgress: Boolean = false,
        val isImporting: Boolean = false,
        val message: String? = null,
        val isError: Boolean = false,
    )

    private data class SettingsPreferencesState(
        val libraryLayout: LibraryLayout,
        val themeMode: AppThemeMode,
        val monitoringInterval: MonitoringInterval,
        val unmeteredOnly: Boolean = false,
        val quietHours: QuietHours = QuietHours.DISABLED,
    )

    private data class AppUpdateUiState(
        val update: AppUpdate? = null,
        val isChecking: Boolean = false,
        val isDownloading: Boolean = false,
        val isPromptDismissed: Boolean = false,
        val isStartupFlow: Boolean = false,
        val progress: AppUpdateDownloadProgress =
            AppUpdateDownloadProgress(0L, 0L, 0L),
        val downloadedFile: java.io.File? = null,
        val message: String? = null,
        val isError: Boolean = false,
    )
}

enum class SettingsEvent {
    BACKUP_IMPORT_SUCCEEDED,
}
