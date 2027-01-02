package com.sanzenkai.mangatracker.navigation

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import android.net.Uri
import android.os.Build
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sanzenkai.mangatracker.ui.settings.SettingsEvent
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.data.AppContainer
import com.sanzenkai.mangatracker.notifications.hasMonitoringProblemNotificationPermission
import com.sanzenkai.mangatracker.notifications.hasNotificationPermission
import com.sanzenkai.mangatracker.notifications.NotificationPermissionPromptStore
import com.sanzenkai.mangatracker.notifications.openAppNotificationSettings
import com.sanzenkai.mangatracker.ui.details.MangaDetailScreen
import com.sanzenkai.mangatracker.ui.details.MangaDetailViewModel
import com.sanzenkai.mangatracker.ui.calendar.ReleaseCalendarScreen
import com.sanzenkai.mangatracker.ui.calendar.ReleaseCalendarViewModel
import com.sanzenkai.mangatracker.ui.discovery.SiteDiscoveryScreen
import com.sanzenkai.mangatracker.ui.discovery.SiteDiscoveryViewModel
import com.sanzenkai.mangatracker.ui.library.LibraryScreen
import com.sanzenkai.mangatracker.ui.library.LibraryViewModel
import com.sanzenkai.mangatracker.ui.novelties.NoveltiesScreen
import com.sanzenkai.mangatracker.ui.novelties.NoveltiesViewModel
import com.sanzenkai.mangatracker.ui.settings.SettingsScreen
import com.sanzenkai.mangatracker.ui.settings.SettingsViewModel
import com.sanzenkai.mangatracker.ui.sitehealth.SiteHealthScreen
import com.sanzenkai.mangatracker.ui.sitehealth.SiteHealthViewModel
import com.sanzenkai.mangatracker.ui.secret.SecretAreaScreen
import com.sanzenkai.mangatracker.ui.secret.SecretAreaViewModel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow

private const val LIBRARY_ROUTE = "library"
private const val SITE_DISCOVERY_ROUTE = "site-discovery"
private const val SETTINGS_ROUTE = "settings"
private const val SITE_HEALTH_ROUTE = "site-health"
private const val NOVELTIES_ROUTE = "novelties"
private const val RELEASE_CALENDAR_ROUTE = "release-calendar"
private const val DETAIL_ROUTE = "manga/{mangaId}"
private const val SECRET_AREA_ROUTE = "private-area"

@Composable
fun MangaTrackerNavigation(
    container: AppContainer,
    settingsViewModel: SettingsViewModel,
    onInstallAppUpdate: (File) -> Unit,
    sharedUrlUpdates: StateFlow<String?>,
    onSharedUrlConsumed: (String) -> Unit,
    widgetMangaIdUpdates: StateFlow<String?>,
    onWidgetMangaIdConsumed: (String) -> Unit,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val notificationPromptStore = remember(context) {
        NotificationPermissionPromptStore(context)
    }
    var notificationsAvailable by remember(context) {
        mutableStateOf(hasNotificationPermission(context))
    }
    var monitoringProblemNotificationsAvailable by remember(context) {
        mutableStateOf(hasMonitoringProblemNotificationPermission(context))
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        notificationsAvailable = hasNotificationPermission(context)
        monitoringProblemNotificationsAvailable = hasMonitoringProblemNotificationPermission(context)
    }
    var showNotificationPermissionRationale by rememberSaveable {
        mutableStateOf(false)
    }
    var pendingRegistrationMangaId by rememberSaveable {
        mutableStateOf<String?>(null)
    }
    var pendingSharedUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSiteConfigurationUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSourceReplacementMangaId by rememberSaveable { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(sharedUrlUpdates) {
        sharedUrlUpdates.collect { url ->
            if (url != null) {
                pendingSharedUrl = url
                navController.popBackStack(SITE_DISCOVERY_ROUTE, inclusive = false)
                navController.navigate(SITE_DISCOVERY_ROUTE) {
                    launchSingleTop = true
                }
                onSharedUrlConsumed(url)
            }
        }
    }

    LaunchedEffect(settingsViewModel, navController) {
        settingsViewModel.events.collect { event ->
            if (event == SettingsEvent.BACKUP_IMPORT_SUCCEEDED) {
                navController.popBackStack(LIBRARY_ROUTE, inclusive = false)
            }
        }
    }

    fun navigateToManga(mangaId: String) {
        navController.navigate("manga/${Uri.encode(mangaId)}") {
            popUpTo(SITE_DISCOVERY_ROUTE) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun navigateToSecretArea() {
        navController.navigate(SECRET_AREA_ROUTE) {
            popUpTo(LIBRARY_ROUTE) { inclusive = false }
            launchSingleTop = true
        }
    }

    LaunchedEffect(widgetMangaIdUpdates) {
        widgetMangaIdUpdates.collect { mangaId ->
            if (mangaId != null) {
                navigateToManga(mangaId)
                onWidgetMangaIdConsumed(mangaId)
            }
        }
    }

    fun finishPendingRegistration() {
        val mangaId = pendingRegistrationMangaId
        pendingRegistrationMangaId = null
        showNotificationPermissionRationale = false
        if (mangaId != null) {
            navigateToManga(mangaId)
        }
    }

    fun openNotificationSettings() {
        notificationPromptStore.markPrompted()
        openAppNotificationSettings(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsAvailable = hasNotificationPermission(context)
                monitoringProblemNotificationsAvailable =
                    hasMonitoringProblemNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    NavHost(
        navController = navController,
        startDestination = LIBRARY_ROUTE,
    ) {
        composable(LIBRARY_ROUTE) {
            val viewModel: LibraryViewModel = viewModel(
                factory = container.libraryViewModelFactory,
            )
            val state = viewModel.uiState.collectAsStateWithLifecycle()
            LibraryScreen(
                state = state.value,
                notificationsAvailable = notificationsAvailable &&
                    monitoringProblemNotificationsAvailable,
                onDiscoverSites = { navController.navigate(SITE_DISCOVERY_ROUTE) },
                onOpenSettings = { navController.navigate(SETTINGS_ROUTE) },
                onOpenSiteHealth = { navController.navigate(SITE_HEALTH_ROUTE) },
                onOpenNotificationSettings = ::openNotificationSettings,
                onLayoutChanged = viewModel::setLayout,
                onReadFilterChanged = viewModel::setReadFilter,
                onStatusFilterChanged = viewModel::setStatusFilter,
                onFavoriteFilterChanged = viewModel::setFavoriteOnly,
                onRatingFilterChanged = viewModel::setRatingFilter,
                onClearFilters = viewModel::clearFilters,
                onSearchQueryChanged = viewModel::setSearchQuery,
                onSortOrderChanged = viewModel::setSortOrder,
                onRefreshSummaryDismissed = viewModel::dismissRefreshSummary,
                onMonitoringReactivationSummaryDismissed =
                    viewModel::dismissMonitoringReactivationSummary,
                onRefreshAll = viewModel::refreshAllMonitoredManga,
                onMangaLongPress = viewModel::selectManga,
                onMangaSelectionToggle = viewModel::toggleMangaSelection,
                onClearSelection = viewModel::clearSelection,
                onMarkSelectedAsRead = viewModel::markSelectedAsRead,
                onMarkSelectedAsUnread = viewModel::markSelectedAsUnread,
                onUpdateSelectedStatus = viewModel::updateSelectedStatus,
                onFavoriteSelected = viewModel::favoriteSelected,
                onRemoveSelected = viewModel::removeSelectedMangas,
                onOpenNovelties = { navController.navigate(NOVELTIES_ROUTE) },
                onOpenCalendar = { navController.navigate(RELEASE_CALENDAR_ROUTE) },
                onMangaClick = { mangaId ->
                    navController.navigate("manga/${Uri.encode(mangaId)}")
                },
                onOpenSecretArea = ::navigateToSecretArea,
            )
        }
        composable(SECRET_AREA_ROUTE) {
            val viewModel: SecretAreaViewModel = viewModel(
                factory = container.secretAreaViewModelFactory,
            )
            var pendingSecretBackupPassword by remember { mutableStateOf("") }
            val exportSecretBackupLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json"),
            ) { uri ->
                val password = pendingSecretBackupPassword
                pendingSecretBackupPassword = ""
                if (uri != null) viewModel.exportSecretBackup(uri, password)
            }
            val importSecretBackupLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument(),
            ) { uri ->
                val password = pendingSecretBackupPassword
                pendingSecretBackupPassword = ""
                if (uri != null) viewModel.importSecretBackup(uri, password)
            }
            SecretAreaScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onCheckSite = viewModel::checkSite,
                onSetMonitoringEnabled = viewModel::setMonitoringEnabled,
                onRemoveSite = viewModel::removeSite,
                onMuteChapter = viewModel::setChapterMuted,
                onMuteManga = viewModel::setMangaMuted,
                onMoveMangaToLibrary = viewModel::moveMangaToNormalLibrary,
                onDeleteAll = viewModel::deleteAllSecretData,
                onExportBackup = { password ->
                    pendingSecretBackupPassword = password
                    exportSecretBackupLauncher.launch("manga-tracker-private-backup.json")
                },
                onImportBackup = { password ->
                    pendingSecretBackupPassword = password
                    importSecretBackupLauncher.launch(arrayOf("application/json"))
                },
                onOpenRelease = { url ->
                    try {
                        CustomTabsIntent.Builder()
                            .build()
                            .launchUrl(context, url.toUri())
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(
                            context,
                            R.string.chapter_open_failed,
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                },
            )
        }
        composable(NOVELTIES_ROUTE) {
            val viewModel: NoveltiesViewModel = viewModel(
                factory = container.noveltiesViewModelFactory,
            )
            val state = viewModel.uiState.collectAsStateWithLifecycle()
            NoveltiesScreen(
                state = state.value,
                onBack = { navController.popBackStack() },
                onMarkAsRead = viewModel::markAsRead,
                onMarkMangaAsRead = viewModel::markMangaAsRead,
                onUndoMarkMangaAsRead = viewModel::undoMarkMangaAsRead,
                onDismissReadUndo = viewModel::dismissReadUndo,
                onOpenChapter = { url ->
                    try {
                        CustomTabsIntent.Builder()
                            .build()
                            .launchUrl(context, url.toUri())
                    } catch (_: ActivityNotFoundException) {
                        viewModel.reportOpenFailure()
                    }
                },
            )
        }
        composable(RELEASE_CALENDAR_ROUTE) {
            val viewModel: ReleaseCalendarViewModel = viewModel(
                factory = container.releaseCalendarViewModelFactory,
            )
            val state = viewModel.uiState.collectAsStateWithLifecycle()
            ReleaseCalendarScreen(
                state = state.value,
                onBack = { navController.popBackStack() },
                onMangaClick = { mangaId ->
                    navController.navigate("manga/${Uri.encode(mangaId)}") {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(SETTINGS_ROUTE) {
            val state = settingsViewModel.uiState.collectAsStateWithLifecycle()
            val backupDocumentLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json"),
            ) { uri ->
                uri?.let(settingsViewModel::exportBackup)
            }
            val backupOpenLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument(),
            ) { uri ->
                uri?.let(settingsViewModel::importBackup)
            }
            val automaticBackupFolderLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocumentTree(),
            ) { uri ->
                uri?.let(settingsViewModel::chooseAutomaticBackupFolder)
            }
            SettingsScreen(
                state = state.value,
                notificationsEnabled = notificationsAvailable,
                onBack = { navController.popBackStack() },
                onThemeModeChanged = settingsViewModel::setThemeMode,
                onMonitoringIntervalChanged = settingsViewModel::setMonitoringInterval,
                onUnmeteredOnlyChanged = settingsViewModel::setUnmeteredOnly,
                onQuietHoursChanged = settingsViewModel::setQuietHours,
                onEnableNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPromptStore.markPrompted()
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openNotificationSettings()
                    }
                },
                onOpenNotificationSettings = ::openNotificationSettings,
                onConfigureSite = { navController.navigate(SITE_DISCOVERY_ROUTE) },
                onChooseAutomaticBackupFolder = {
                    automaticBackupFolderLauncher.launch(null)
                },
                onExportBackup = {
                    backupDocumentLauncher.launch(
                        context.getString(R.string.settings_backup_file_name),
                    )
                },
                onImportBackup = {
                    backupOpenLauncher.launch(
                        arrayOf("application/json", "text/json", "application/octet-stream"),
                    )
                },
                onCheckAppUpdate = settingsViewModel::checkForAppUpdate,
                onDownloadAppUpdate = {
                    settingsViewModel.uiState.value.appUpdate?.let(
                        settingsViewModel::downloadAppUpdate,
                    )
                },
                onInstallAppUpdate = onInstallAppUpdate,
            )
        }
        composable(SITE_HEALTH_ROUTE) {
            val viewModel: SiteHealthViewModel = viewModel(
                factory = container.siteHealthViewModelFactory,
            )
            val state = viewModel.uiState.collectAsStateWithLifecycle()
            SiteHealthScreen(
                state = state.value,
                onBack = { navController.popBackStack() },
                onRetry = viewModel::retry,
                onConfigureSite = { url ->
                    pendingSiteConfigurationUrl = url
                    navController.navigate(SITE_DISCOVERY_ROUTE)
                },
                onOpenBrowser = { url ->
                    try {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                url.toUri(),
                            ).addCategory(Intent.CATEGORY_BROWSABLE),
                        )
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(
                            context,
                            R.string.open_site_in_browser_unavailable,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
        }
        composable(DETAIL_ROUTE) { backStackEntry ->
            val mangaId = requireNotNull(backStackEntry.arguments?.getString("mangaId"))
            val viewModel: MangaDetailViewModel = viewModel(
                factory = container.mangaDetailViewModelFactory(mangaId),
            )
            val state = viewModel.uiState.collectAsStateWithLifecycle()
            val coverPicker = rememberCoverImagePicker(
                onImageSelected = { _, uri ->
                    viewModel.setCustomCoverUri(uri.toString())
                },
                onPermissionFailure = {
                    viewModel.reportCoverSelectionFailure()
                },
            )
            MangaDetailScreen(
                state = state.value,
                onBack = { navController.popBackStack() },
                onRefresh = viewModel::refreshManually,
                onMonitoringChanged = viewModel::setMonitoringEnabled,
                onChapterReadChanged = viewModel::setChapterReadState,
                onMarkReadThrough = viewModel::markReadThrough,
                onUndoReadThrough = viewModel::undoReadThrough,
                onDismissReadThroughUndo = viewModel::dismissReadThroughUndo,
                onChangeCover = { coverPicker(mangaId) },
                onChangeSite = { id ->
                    pendingSourceReplacementMangaId = id
                    navController.navigate(SITE_DISCOVERY_ROUTE)
                },
                onOpenChapter = {},
                onOpenChapterSucceeded = { url ->
                    try {
                        CustomTabsIntent.Builder()
                            .build()
                            .launchUrl(context, url.toUri())
                        true
                    } catch (_: ActivityNotFoundException) {
                        viewModel.reportOpenFailure()
                        false
                    }
                },
                onOpenChapterExternally = { url ->
                    try {
                        val browserIntent = Intent(Intent.ACTION_VIEW, url.toUri())
                            .addCategory(Intent.CATEGORY_BROWSABLE)
                        context.startActivity(
                            Intent.createChooser(
                                browserIntent,
                                context.getString(R.string.chapter_choose_browser),
                            ),
                        )
                        true
                    } catch (_: ActivityNotFoundException) {
                        viewModel.reportOpenFailure()
                        false
                    }
                },
                onOpenSiteInBrowser = { url ->
                    try {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                url.toUri(),
                            ).addCategory(Intent.CATEGORY_BROWSABLE),
                        )
                    } catch (_: ActivityNotFoundException) {
                        viewModel.reportOpenSiteFailure()
                    }
                },
                onTrackingStateChanged = viewModel::updateTrackingState,
                onRatingChanged = viewModel::setRating,
                onMoveToPrivateArea = {
                    viewModel.moveToPrivateArea {
                        container.chapterNotificationPublisher
                            .cancelMangaNotifications(setOf(mangaId))
                        navController.popBackStack()
                    }
                },
            )
        }
        composable(SITE_DISCOVERY_ROUTE) {
            val viewModel: SiteDiscoveryViewModel = viewModel(
                factory = container.siteDiscoveryViewModelFactory,
            )
            val state = viewModel.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(pendingSharedUrl, viewModel) {
                pendingSharedUrl?.let { url ->
                    viewModel.onUrlChanged(url)
                    pendingSharedUrl = null
                }
            }
            LaunchedEffect(pendingSiteConfigurationUrl, viewModel) {
                pendingSiteConfigurationUrl?.let { url ->
                    viewModel.onUrlChanged(url)
                    viewModel.analyzePage()
                    pendingSiteConfigurationUrl = null
                }
            }
            LaunchedEffect(pendingSourceReplacementMangaId, viewModel) {
                pendingSourceReplacementMangaId?.let { mangaId ->
                    viewModel.prepareSourceReplacement(mangaId)
                    pendingSourceReplacementMangaId = null
                }
            }
            SiteDiscoveryScreen(
                state = state.value,
                onUrlChanged = viewModel::onUrlChanged,
                onSaveInPrivateAreaChanged = viewModel::setSaveInPrivateArea,
                onOpenSecretArea = ::navigateToSecretArea,
                onAnalyze = viewModel::analyzePage,
                onDynamicPageRendered = viewModel::onDynamicPageRendered,
                onDynamicPageRenderFailed = viewModel::onDynamicPageRenderFailed,
                onRetryDynamicRendering = viewModel::retryDynamicRendering,
                onCancelDynamicRendering = viewModel::cancelDynamicRendering,
                onConfigurationChanged = viewModel::onManualConfigurationChanged,
                onManualVisibilityChanged = viewModel::onManualConfigurationVisibilityChanged,
                onStartManualChapterSelection = viewModel::startManualChapterSelection,
                onCancelManualChapterSelection = viewModel::cancelManualChapterSelection,
                onManualChapterLinkSelected = viewModel::onManualChapterLinkSelected,
                onAdvancedManualConfigurationVisibilityChanged =
                    viewModel::onAdvancedManualConfigurationVisibilityChanged,
                onUseManualChapterSelector = viewModel::useManualChapterSelector,
                onSelectParserModel = viewModel::selectParserModel,
                onConfirmParserModel = viewModel::confirmParserModel,
                onTestConfiguration = viewModel::testManualConfiguration,
                onSaveConfiguration = viewModel::saveManualConfiguration,
                onRegisterManga = viewModel::registerManga,
                onReplaceMangaSource = viewModel::replaceMangaSource,
                onReplaceSimilarTitleSource = viewModel::replaceSimilarTitleMangaSource,
                onAddSimilarTitleAsNewManga = viewModel::addSimilarTitleAsNewManga,
                onDismissSimilarTitleWarning = viewModel::dismissSimilarTitleWarning,
                showNotificationPermissionRationale = showNotificationPermissionRationale,
                onRequestNotificationPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(
                            Manifest.permission.POST_NOTIFICATIONS,
                        )
                    }
                    finishPendingRegistration()
                },
                onDismissNotificationPermissionRationale = ::finishPendingRegistration,
                onMangaRegistered = { mangaId ->
                    if (state.value.saveInPrivateArea) {
                        container.chapterNotificationPublisher
                            .cancelMangaNotifications(setOf(mangaId))
                        navigateToSecretArea()
                    } else {
                        val shouldExplainPermission =
                            state.value.shouldPromptForNotificationPermission &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED &&
                                !notificationPromptStore.hasPrompted()
                        if (shouldExplainPermission) {
                            notificationPromptStore.markPrompted()
                            pendingRegistrationMangaId = mangaId
                            showNotificationPermissionRationale = true
                        } else {
                            navigateToManga(mangaId)
                        }
                    }
                },
                onSourceReplaced = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
            )
        }
    }
}

@Composable
private fun rememberCoverImagePicker(
    onImageSelected: (String, Uri) -> Unit,
    onPermissionFailure: (String) -> Unit,
): (String) -> Unit {
    val context = LocalContext.current
    var pendingMangaId by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val mangaId = pendingMangaId
        pendingMangaId = null
        if (uri == null || mangaId == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            onPermissionFailure(mangaId)
            return@rememberLauncherForActivityResult
        } catch (_: IllegalArgumentException) {
            onPermissionFailure(mangaId)
            return@rememberLauncherForActivityResult
        }
        onImageSelected(mangaId, uri)
    }
    return { mangaId ->
        pendingMangaId = mangaId
        launcher.launch(arrayOf("image/*"))
    }
}
