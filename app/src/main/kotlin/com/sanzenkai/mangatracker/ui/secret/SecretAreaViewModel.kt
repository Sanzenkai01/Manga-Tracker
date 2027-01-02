package com.sanzenkai.mangatracker.ui.secret

import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sanzenkai.mangatracker.core.domain.model.CheckAttempt
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.MonitoringSettings
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import com.sanzenkai.mangatracker.core.domain.repository.LibraryPreferencesRepository
import com.sanzenkai.mangatracker.core.domain.repository.SecretMangaRepository
import com.sanzenkai.mangatracker.data.backup.SecretMangaBackupExporter
import com.sanzenkai.mangatracker.data.backup.SecretMangaBackupImporter
import com.sanzenkai.mangatracker.monitoring.SecretSiteCheckResult
import com.sanzenkai.mangatracker.monitoring.SecretSiteUpdateCoordinator
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException

data class SecretSiteUiState(
    val manga: Manga,
    val settings: MonitoringSettings?,
    val chapters: List<TrackedChapter>,
    val latestAttempt: CheckAttempt?,
    val isSupported: Boolean,
)

data class SecretAreaUiState(
    val isUnlocked: Boolean = false,
    val hasPin: Boolean = false,
    val isLoading: Boolean = false,
    val isPinBusy: Boolean = false,
    val pinError: Boolean = false,
    val contentError: Boolean = false,
    val privateAreaLayout: LibraryLayout = LibraryLayout.LIST,
    val layoutPreferenceError: Boolean = false,
    val operationBusy: Boolean = false,
    val operationError: Boolean = false,
    val secretManga: List<MangaSummary> = emptyList(),
    val sites: List<SecretSiteUiState> = emptyList(),
    val checkingSourceKey: String? = null,
    val lastCheckResult: SecretSiteCheckResult? = null,
    val secretBackupInProgress: Boolean = false,
    val secretBackupSucceeded: Boolean = false,
    val secretBackupFailed: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SecretAreaViewModel(
    private val secretMangaRepository: SecretMangaRepository,
    private val preferencesRepository: LibraryPreferencesRepository,
    private val security: SecretAreaSecurity,
    private val updateCoordinator: SecretSiteUpdateCoordinator,
    private val backupExporter: SecretMangaBackupExporter,
    private val backupImporter: SecretMangaBackupImporter,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(
        SecretAreaUiState(hasPin = security.hasPin),
    )
    val uiState: StateFlow<SecretAreaUiState> = mutableUiState

    private val secretContent = security.isUnlocked.flatMapLatest { unlocked ->
        if (!unlocked) {
            flowOf(SecretContent())
        } else {
            secretMangaRepository.observeSecretLibrary().flatMapLatest { library ->
                secretMangaRepository.observeSecretSites().flatMapLatest { sites ->
                    val siteFlows = sites.map { manga ->
                        combine(
                            secretMangaRepository.observeSecretMonitoringSettings(manga.id),
                            secretMangaRepository.observeSecretChapters(manga.id),
                            secretMangaRepository.observeSecretCheckAttempts(manga.id),
                        ) { settings, chapters, attempts ->
                            SecretSiteUiState(
                                manga = manga,
                                settings = settings,
                                chapters = chapters,
                                latestAttempt = attempts.firstOrNull(),
                                isSupported = updateCoordinator.supportsSource(manga.secretSiteKey),
                            )
                        }
                    }
                    val sitesFlow = if (siteFlows.isEmpty()) {
                        flowOf(emptyList())
                    } else {
                        combine(siteFlows) { sourceStates -> sourceStates.toList() }
                    }
                    sitesFlow.map { siteStates ->
                        SecretContent(
                            secretManga = library.filter { it.secretSiteKey == null },
                            sites = siteStates,
                        )
                    }
                }
            }
        }
    }.catch { error ->
        when (error) {
            is SQLiteException,
            is IllegalStateException,
            -> emit(SecretContent(error = true))
            else -> throw error
        }
    }

    init {
        viewModelScope.launch {
            preferencesRepository.observeSecretAreaLayout()
                .catch { error ->
                    if (error is IOException) {
                        mutableUiState.update { it.copy(layoutPreferenceError = true) }
                    } else {
                        throw error
                    }
                }
                .collect { layout ->
                    mutableUiState.update {
                        it.copy(
                            privateAreaLayout = layout,
                            layoutPreferenceError = false,
                        )
                    }
                }
        }
        viewModelScope.launch {
            security.isUnlocked.collect { unlocked ->
                mutableUiState.update {
                    it.copy(
                        isUnlocked = unlocked,
                        hasPin = security.hasPin,
                        isLoading = unlocked,
                        secretManga = if (unlocked) it.secretManga else emptyList(),
                        sites = if (unlocked) it.sites else emptyList(),
                        contentError = false,
                    )
                }
            }
        }
        viewModelScope.launch {
            secretContent.collect { content ->
                mutableUiState.update {
                    it.copy(
                        isLoading = false,
                        contentError = content.error,
                        secretManga = content.secretManga,
                        sites = content.sites,
                    )
                }
            }
        }
    }

    fun submitPin(pin: String, confirmation: String? = null) {
        if (!security.hasPin && confirmation != pin) {
            mutableUiState.update { it.copy(pinError = true) }
            return
        }
        mutableUiState.update { it.copy(isPinBusy = true, pinError = false) }
        viewModelScope.launch {
            val accepted = try {
                withContext(Dispatchers.Default) {
                    if (security.hasPin) security.unlock(pin) else security.createPin(pin)
                }
            } catch (_: java.security.GeneralSecurityException) {
                false
            }
            mutableUiState.update {
                it.copy(
                    isPinBusy = false,
                    pinError = !accepted,
                    hasPin = security.hasPin,
                )
            }
        }
    }

    fun lock() = security.lock()

    fun setPrivateAreaLayout(layout: LibraryLayout) {
        viewModelScope.launch {
            try {
                preferencesRepository.setSecretAreaLayout(layout)
                mutableUiState.update {
                    it.copy(
                        privateAreaLayout = layout,
                        layoutPreferenceError = false,
                    )
                }
            } catch (_: IOException) {
                mutableUiState.update { it.copy(layoutPreferenceError = true) }
            }
        }
    }

    fun unlockWithBiometric() {
        if (security.unlockWithBiometric()) {
            mutableUiState.update { it.copy(hasPin = true, pinError = false) }
        }
    }

    fun setMonitoringEnabled(sourceKey: String, enabled: Boolean) {
        performOperation {
            secretMangaRepository.setSecretSiteMonitoringEnabled(sourceKey, enabled)
        }
    }

    fun checkSite(sourceKey: String) {
        mutableUiState.update {
            it.copy(checkingSourceKey = sourceKey, operationError = false)
        }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    updateCoordinator.checkManually(sourceKey)
                }
                mutableUiState.update {
                    it.copy(checkingSourceKey = null, lastCheckResult = result)
                }
            } catch (_: IOException) {
                mutableUiState.update {
                    it.copy(checkingSourceKey = null, operationError = true)
                }
            } catch (_: SQLiteException) {
                mutableUiState.update {
                    it.copy(checkingSourceKey = null, operationError = true)
                }
            } catch (_: IllegalStateException) {
                mutableUiState.update {
                    it.copy(checkingSourceKey = null, operationError = true)
                }
            }
        }
    }

    fun removeSite(sourceKey: String) {
        performOperation { secretMangaRepository.removeSecretSite(sourceKey) }
    }

    fun setChapterMuted(mangaId: String, chapterId: String, isMuted: Boolean) {
        performOperation {
            check(secretMangaRepository.setSecretChapterMuted(mangaId, chapterId, isMuted)) {
                "The secret release could not be updated."
            }
        }
    }

    fun setMangaMuted(mangaId: String, isMuted: Boolean) {
        performOperation {
            check(secretMangaRepository.setSecretMangaMuted(mangaId, isMuted)) {
                "The private manga could not be updated."
            }
        }
    }

    fun moveMangaToNormalLibrary(mangaId: String) {
        performOperation {
            check(secretMangaRepository.setMangaSecret(mangaId, false)) {
                "The secret manga could not be moved to the normal library."
            }
        }
    }

    fun deleteAllSecretData() {
        performOperation {
            secretMangaRepository.deleteAllSecretData()
            security.lock()
        }
    }

    fun exportSecretBackup(destination: Uri, password: String) {
        runSecretBackup {
            backupExporter.export(destination, password)
        }
    }

    fun importSecretBackup(source: Uri, password: String) {
        runSecretBackup {
            backupImporter.importBackup(source, password)
        }
    }

    private fun runSecretBackup(action: suspend () -> Unit) {
        mutableUiState.update {
            it.copy(
                secretBackupInProgress = true,
                secretBackupSucceeded = false,
                secretBackupFailed = false,
            )
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    action()
                }
                mutableUiState.update {
                    it.copy(secretBackupInProgress = false, secretBackupSucceeded = true)
                }
            } catch (_: IOException) {
                finishSecretBackupWithFailure()
            } catch (_: GeneralSecurityException) {
                finishSecretBackupWithFailure()
            } catch (_: IllegalArgumentException) {
                finishSecretBackupWithFailure()
            } catch (_: JSONException) {
                finishSecretBackupWithFailure()
            } catch (_: SQLiteException) {
                finishSecretBackupWithFailure()
            } catch (_: IllegalStateException) {
                finishSecretBackupWithFailure()
            } catch (_: SecurityException) {
                finishSecretBackupWithFailure()
            }
        }
    }

    private fun finishSecretBackupWithFailure() {
        mutableUiState.update {
            it.copy(secretBackupInProgress = false, secretBackupFailed = true)
        }
    }

    private fun performOperation(action: suspend () -> Unit) {
        mutableUiState.update { it.copy(operationBusy = true, operationError = false) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
                mutableUiState.update { it.copy(operationBusy = false) }
            } catch (_: SQLiteException) {
                mutableUiState.update { it.copy(operationBusy = false, operationError = true) }
            } catch (_: IllegalStateException) {
                mutableUiState.update { it.copy(operationBusy = false, operationError = true) }
            }
        }
    }

    private data class SecretContent(
        val secretManga: List<MangaSummary> = emptyList(),
        val sites: List<SecretSiteUiState> = emptyList(),
        val error: Boolean = false,
    )
}

class SecretAreaViewModelFactory(
    private val repository: SecretMangaRepository,
    private val preferencesRepository: LibraryPreferencesRepository,
    private val security: SecretAreaSecurity,
    private val updateCoordinator: SecretSiteUpdateCoordinator,
    private val backupExporter: SecretMangaBackupExporter,
    private val backupImporter: SecretMangaBackupImporter,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SecretAreaViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SecretAreaViewModel(
                secretMangaRepository = repository,
                preferencesRepository = preferencesRepository,
                security = security,
                updateCoordinator = updateCoordinator,
                backupExporter = backupExporter,
                backupImporter = backupImporter,
            ) as T
        }
        throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
    }
}
