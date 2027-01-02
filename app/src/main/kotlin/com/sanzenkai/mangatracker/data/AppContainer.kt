package com.sanzenkai.mangatracker.data

import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.sanzenkai.mangatracker.core.data.DataContainer
import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.domain.repository.LibraryPreferencesRepository
import com.sanzenkai.mangatracker.core.domain.repository.MangaRepository
import com.sanzenkai.mangatracker.core.domain.repository.SecretMangaRepository
import com.sanzenkai.mangatracker.core.domain.repository.SecretMangaBackupRepository
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.data.backup.JsonMangaBackupExporter
import com.sanzenkai.mangatracker.data.backup.JsonMangaBackupImporter
import com.sanzenkai.mangatracker.data.backup.JsonSecretMangaBackupExporter
import com.sanzenkai.mangatracker.data.backup.JsonSecretMangaBackupImporter
import com.sanzenkai.mangatracker.data.backup.AutomaticBackupManager
import com.sanzenkai.mangatracker.data.backup.DefaultAutomaticBackupManager
import com.sanzenkai.mangatracker.data.backup.MangaBackupExporter
import com.sanzenkai.mangatracker.data.backup.MangaBackupImporter
import com.sanzenkai.mangatracker.data.backup.SecretMangaBackupExporter
import com.sanzenkai.mangatracker.data.backup.SecretMangaBackupImporter
import com.sanzenkai.mangatracker.data.backup.SafAutomaticBackupDocumentStore
import com.sanzenkai.mangatracker.data.backup.WorkManagerAutomaticBackupScheduler
import com.sanzenkai.mangatracker.core.parser.engine.ParserRegistry
import com.sanzenkai.mangatracker.core.parser.engine.SiteDiscoveryEngine
import com.sanzenkai.mangatracker.parsers.site.MangaSiteParsers
import com.sanzenkai.mangatracker.ui.details.MangaDetailViewModel
import com.sanzenkai.mangatracker.ui.calendar.ReleaseCalendarViewModelFactory
import com.sanzenkai.mangatracker.ui.discovery.SiteDiscoveryViewModel
import com.sanzenkai.mangatracker.ui.library.LibraryViewModel
import com.sanzenkai.mangatracker.ui.novelties.NoveltiesViewModel
import com.sanzenkai.mangatracker.monitoring.MangaCheckCoordinator
import com.sanzenkai.mangatracker.monitoring.MangaCheckResult
import com.sanzenkai.mangatracker.monitoring.SecretSiteUpdateCoordinator
import com.sanzenkai.mangatracker.monitoring.MonitoringScheduler
import com.sanzenkai.mangatracker.monitoring.WorkManagerMonitoringScheduler
import com.sanzenkai.mangatracker.notifications.ChapterNotificationActionHandler
import com.sanzenkai.mangatracker.notifications.ChapterNotificationManager
import com.sanzenkai.mangatracker.notifications.ChapterNotificationPublisher
import com.sanzenkai.mangatracker.notifications.PendingChapterNotificationDelivery
import com.sanzenkai.mangatracker.notifications.PendingChapterNotificationScheduler
import com.sanzenkai.mangatracker.ui.settings.SettingsViewModel
import com.sanzenkai.mangatracker.ui.sitehealth.SiteHealthViewModel
import com.sanzenkai.mangatracker.ui.secret.SecretAreaSecurity
import com.sanzenkai.mangatracker.ui.secret.SecretAreaViewModelFactory
import com.sanzenkai.mangatracker.update.GitHubAppUpdater
import com.sanzenkai.mangatracker.update.AppUpdater
import com.sanzenkai.mangatracker.widget.UnreadMangaWidgetProvider
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appVersionName =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.1.0"
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dataContainer = DataContainer(context)
    private val discoveryEngine = SiteDiscoveryEngine(
        registry = ParserRegistry(MangaSiteParsers.default()),
        models = MangaSiteParsers.models(),
    )
    private val siteDocumentFetcher = SiteDocumentFetcherRegistry.create(
        fallbackHtmlFetcher = dataContainer.safeHtmlFetcher,
        defaultJsonFetcher = dataContainer.safeJsonFetcher,
        appVersionName = appVersionName,
        deviceLanguage = Locale.getDefault().language,
    )
    val mangaRepository: MangaRepository = dataContainer.mangaRepository
    val secretMangaRepository: SecretMangaRepository = dataContainer.secretMangaRepository
    private val secretMangaBackupRepository: SecretMangaBackupRepository =
        dataContainer.secretMangaBackupRepository
    val secretAreaSecurity = SecretAreaSecurity(context)
    val secretSiteUpdateCoordinator = SecretSiteUpdateCoordinator(
        mangaRepository = secretMangaRepository,
        htmlFetcher = dataContainer.safeHtmlFetcher,
    )
    private val siteProblemNotificationRepository = dataContainer.siteProblemNotificationRepository
    val libraryPreferencesRepository: LibraryPreferencesRepository =
        dataContainer.libraryPreferencesRepository
    private val mangaBackupExporter: MangaBackupExporter = JsonMangaBackupExporter(
        mangaRepository = mangaRepository,
        contentResolver = context.contentResolver,
        libraryPreferencesRepository = libraryPreferencesRepository,
    )
    private val mangaBackupImporter: MangaBackupImporter = JsonMangaBackupImporter(
        mangaRepository = mangaRepository,
        contentResolver = context.contentResolver,
        libraryPreferencesRepository = libraryPreferencesRepository,
    )
    private val secretMangaBackupExporter: SecretMangaBackupExporter =
        JsonSecretMangaBackupExporter(
            repository = secretMangaBackupRepository,
            contentResolver = context.contentResolver,
        )
    private val secretMangaBackupImporter: SecretMangaBackupImporter =
        JsonSecretMangaBackupImporter(
            repository = secretMangaBackupRepository,
            contentResolver = context.contentResolver,
        )
    private val automaticBackupScheduler = WorkManagerAutomaticBackupScheduler(context)
    val automaticBackupManager: AutomaticBackupManager = DefaultAutomaticBackupManager(
        contentResolver = context.contentResolver,
        preferencesRepository = dataContainer.automaticBackupPreferencesRepository,
        backupScheduler = automaticBackupScheduler,
        documentStore = SafAutomaticBackupDocumentStore(context.contentResolver),
        backupExporter = mangaBackupExporter,
    )
    private val workManagerScheduler = WorkManagerMonitoringScheduler(context) {
        libraryPreferencesRepository.observeUnmeteredOnly().first()
    }
    val monitoringScheduler: MonitoringScheduler = workManagerScheduler
    val pendingChapterNotificationScheduler: PendingChapterNotificationScheduler =
        workManagerScheduler
    val chapterNotificationPublisher = ChapterNotificationManager(context)
    val pendingChapterNotificationDelivery = PendingChapterNotificationDelivery(
        mangaRepository,
        chapterNotificationPublisher,
        siteProblemNotificationRepository,
    )
    val chapterNotificationActionHandler = ChapterNotificationActionHandler(
        updateChapterReadState = mangaRepository::setChapterReadState,
        notificationPublisher = chapterNotificationPublisher,
    )
    val mangaCheckCoordinator = MangaCheckCoordinator(
        mangaRepository = mangaRepository,
        htmlFetcher = siteDocumentFetcher,
        discoveryEngine = discoveryEngine,
        notificationPublisher = chapterNotificationPublisher,
        siteProblemNotificationRepository = siteProblemNotificationRepository,
        quietHoursProvider = { libraryPreferencesRepository.observeQuietHours().first() },
        pendingChapterNotificationScheduler = pendingChapterNotificationScheduler,
    )
    val siteDiscoveryViewModelFactory: ViewModelProvider.Factory =
        SiteDiscoveryViewModelFactory(
            mangaRepository = mangaRepository,
            htmlFetcher = siteDocumentFetcher,
            discoveryEngine = discoveryEngine,
            monitoringScheduler = monitoringScheduler,
        )
    val libraryViewModelFactory: ViewModelProvider.Factory =
            LibraryViewModelFactory(
                mangaRepository = mangaRepository,
                preferencesRepository = libraryPreferencesRepository,
                monitoringScheduler = monitoringScheduler,
                notificationPublisher = chapterNotificationPublisher,
                mangaCheckCoordinator = mangaCheckCoordinator,
            )
    val noveltiesViewModelFactory: ViewModelProvider.Factory =
        NoveltiesViewModelFactory(mangaRepository)
    val releaseCalendarViewModelFactory: ViewModelProvider.Factory =
        ReleaseCalendarViewModelFactory(mangaRepository)
    val settingsViewModelFactory: ViewModelProvider.Factory =
        SettingsViewModelFactory(
            libraryPreferencesRepository,
            mangaBackupExporter,
            mangaBackupImporter,
            monitoringScheduler,
            pendingChapterNotificationScheduler,
            GitHubAppUpdater(context),
            appVersionName,
            automaticBackupManager,
            activeMonitoredMangaIds = {
                mangaRepository.observeLibrary().first()
                    .filter { it.monitoringEnabled }
                    .mapTo(mutableSetOf()) { it.id }
            },
        )
    val siteHealthViewModelFactory: ViewModelProvider.Factory =
        SiteHealthViewModelFactory(
            observeLibrary = mangaRepository::observeLibrary,
            retryCheck = { mangaId ->
                mangaCheckCoordinator.check(
                    mangaId = mangaId,
                    trigger = "MANUAL",
                    requireMonitoringEnabled = true,
                )
            },
        )
    val secretAreaViewModelFactory: ViewModelProvider.Factory =
        SecretAreaViewModelFactory(
            repository = secretMangaRepository,
            preferencesRepository = libraryPreferencesRepository,
            security = secretAreaSecurity,
            updateCoordinator = secretSiteUpdateCoordinator,
            backupExporter = secretMangaBackupExporter,
            backupImporter = secretMangaBackupImporter,
        )

    fun mangaDetailViewModelFactory(mangaId: String): ViewModelProvider.Factory =
        MangaDetailViewModelFactory(
            mangaId = mangaId,
            mangaRepository = mangaRepository,
            secretMangaRepository = secretMangaRepository,
            mangaCheckCoordinator = mangaCheckCoordinator,
            monitoringScheduler = monitoringScheduler,
        )

    fun ensureMonitoringScheduled() {
        applicationScope.launch {
            try {
                monitoringScheduler.ensurePeriodicMonitoring(
                    libraryPreferencesRepository.observeMonitoringInterval().first(),
                )
                val quietHours = libraryPreferencesRepository.observeQuietHours().first()
                pendingChapterNotificationScheduler.schedulePendingDelivery(
                    quietHours.delayUntilEndMillis(java.time.ZonedDateTime.now()),
                )
                if (
                    dataContainer.automaticBackupPreferencesRepository
                        .observeAutomaticBackupStatus()
                        .first()
                        .folderUri == null
                ) {
                    automaticBackupScheduler.cancelWeeklyBackup()
                } else {
                    automaticBackupScheduler.ensureWeeklyBackup()
                }
            } catch (error: IOException) {
                Log.e(TAG, "Could not load the saved monitoring interval.", error)
            } catch (error: IllegalStateException) {
                Log.e(TAG, "Could not schedule periodic monitoring.", error)
            }
        }
    }

    fun observeLibraryForWidget(context: Context) {
        applicationScope.launch {
            mangaRepository.observeLibrary()
                .distinctUntilChanged()
                .collect { mangas -> UnreadMangaWidgetProvider.updateWidgets(context, mangas) }
        }
    }

    fun ensureNotificationChannel() {
        chapterNotificationPublisher.ensureChannel()
    }

    fun clearSecretNotifications() {
        applicationScope.launch {
            try {
                val secretIds = secretMangaRepository.observeSecretLibrary().first()
                    .mapTo(mutableSetOf()) { it.id }
                chapterNotificationPublisher.cancelMangaNotifications(secretIds)
            } catch (error: SQLiteException) {
                Log.w(TAG, "Could not clear notifications for private content.", error)
            }
        }
    }

    private companion object {
        const val TAG = "MangaTrackerApp"
    }
}

private class LibraryViewModelFactory(
    private val mangaRepository: MangaRepository,
    private val preferencesRepository: LibraryPreferencesRepository,
    private val monitoringScheduler: MonitoringScheduler,
    private val notificationPublisher: ChapterNotificationPublisher,
    private val mangaCheckCoordinator: MangaCheckCoordinator,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LibraryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return LibraryViewModel(
                mangaRepository = mangaRepository,
                preferencesRepository = preferencesRepository,
                monitoringScheduler = monitoringScheduler,
                notificationPublisher = notificationPublisher,
                checkMonitoredManga = { mangaId ->
                    mangaCheckCoordinator.check(
                        mangaId = mangaId,
                        trigger = "MANUAL",
                        requireMonitoringEnabled = true,
                    )
                },
            ) as T
        }
        throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
    }
}

private class SettingsViewModelFactory(
    private val preferencesRepository: LibraryPreferencesRepository,
    private val mangaBackupExporter: MangaBackupExporter,
    private val mangaBackupImporter: MangaBackupImporter,
    private val monitoringScheduler: MonitoringScheduler,
    private val pendingChapterNotificationScheduler: PendingChapterNotificationScheduler,
    private val appUpdater: AppUpdater,
    private val appVersionName: String,
    private val automaticBackupManager: AutomaticBackupManager,
    private val activeMonitoredMangaIds: suspend () -> Set<String>,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SettingsViewModel(
                preferencesRepository,
                mangaBackupExporter,
                mangaBackupImporter,
                monitoringScheduler,
                appUpdater,
                appVersionName,
                pendingChapterNotificationScheduler,
                activeMonitoredMangaIds,
                automaticBackupManager,
            ) as T
        }
        throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
    }
}

private class NoveltiesViewModelFactory(
    private val mangaRepository: MangaRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(NoveltiesViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return NoveltiesViewModel(mangaRepository) as T
        }
        throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
    }
}

private class SiteHealthViewModelFactory(
    private val observeLibrary: () -> Flow<List<MangaSummary>>,
    private val retryCheck: suspend (String) -> MangaCheckResult,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SiteHealthViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SiteHealthViewModel(observeLibrary, retryCheck) as T
        }
        throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
    }
}

private class MangaDetailViewModelFactory(
    private val mangaId: String,
    private val mangaRepository: MangaRepository,
    private val secretMangaRepository: SecretMangaRepository,
    private val mangaCheckCoordinator: MangaCheckCoordinator,
    private val monitoringScheduler: MonitoringScheduler,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MangaDetailViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MangaDetailViewModel(
                mangaId = mangaId,
                mangaRepository = mangaRepository,
                secretMangaRepository = secretMangaRepository,
                mangaCheckCoordinator = mangaCheckCoordinator,
                monitoringScheduler = monitoringScheduler,
            ) as T
        }
        throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
    }
}

private class SiteDiscoveryViewModelFactory(
    private val mangaRepository: MangaRepository,
    private val htmlFetcher: HtmlDocumentFetcher,
    private val discoveryEngine: SiteDiscoveryEngine,
    private val monitoringScheduler: MonitoringScheduler,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SiteDiscoveryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SiteDiscoveryViewModel(
                mangaRepository = mangaRepository,
                htmlFetcher = htmlFetcher,
                discoveryEngine = discoveryEngine,
                monitoringScheduler = monitoringScheduler,
            ) as T
        }
        throw IllegalArgumentException("Unsupported ViewModel: ${modelClass.name}")
    }
}
