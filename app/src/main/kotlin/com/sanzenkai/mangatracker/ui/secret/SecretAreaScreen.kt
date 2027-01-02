package com.sanzenkai.mangatracker.ui.secret

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun SecretAreaScreen(
    viewModel: SecretAreaViewModel,
    onBack: () -> Unit,
    onCheckSite: (String) -> Unit,
    onSetMonitoringEnabled: (String, Boolean) -> Unit,
    onRemoveSite: (String) -> Unit,
    onMuteChapter: (String, String, Boolean) -> Unit,
    onMuteManga: (String, Boolean) -> Unit,
    onMoveMangaToLibrary: (String) -> Unit,
    onDeleteAll: () -> Unit,
    onOpenRelease: (String) -> Unit,
    onExportBackup: (String) -> Unit,
    onImportBackup: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val fragmentActivity = remember(context) { context.findFragmentActivity() }
    val activity = fragmentActivity ?: context as? Activity
    var pin by remember { mutableStateOf("") }
    var pinConfirmation by remember { mutableStateOf("") }
    var backupPassword by remember { mutableStateOf("") }
    var selectedSiteKey by remember { mutableStateOf<String?>(null) }
    val isGridLayout = state.privateAreaLayout == LibraryLayout.GRID
    var sitePendingRemoval by remember { mutableStateOf<SecretSiteUiState?>(null) }
    var showDeleteAllConfirmation by remember { mutableStateOf(false) }
    var showMutedReleases by remember { mutableStateOf(false) }
    val biometricAvailable = remember(fragmentActivity) {
        fragmentActivity != null &&
            BiometricManager.from(fragmentActivity)
                .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }
    val biometricPrompt = remember(fragmentActivity, viewModel) {
        fragmentActivity?.let { host ->
            BiometricPrompt(
                host,
                ContextCompat.getMainExecutor(host),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult,
                    ) {
                        viewModel.unlockWithBiometric()
                    }
                },
            )
        }
    }
    val biometricPromptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle(stringResource(R.string.secret_area_biometric_title))
        .setSubtitle(stringResource(R.string.secret_area_biometric_message))
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        .setNegativeButtonText(stringResource(R.string.secret_area_biometric_use_pin))
        .build()

    DisposableEffect(activity) {
        val window = activity?.window
        val hadSecureFlag = (window?.attributes?.flags
            ?.and(WindowManager.LayoutParams.FLAG_SECURE) ?: 0) != 0
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (window != null && !hadSecureFlag) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    LaunchedEffect(state.isUnlocked) {
        if (!state.isUnlocked) {
            backupPassword = ""
            selectedSiteKey = null
        }
        if (state.isUnlocked) {
            pin = ""
            pinConfirmation = ""
        }
    }

    LaunchedEffect(state.isUnlocked, state.hasPin, biometricAvailable) {
        if (!state.isUnlocked && state.hasPin && biometricAvailable) {
            biometricPrompt?.authenticate(biometricPromptInfo)
        }
    }

    BackHandler(enabled = state.isUnlocked && selectedSiteKey != null) {
        selectedSiteKey = null
    }

    BackHandler(enabled = state.isUnlocked && selectedSiteKey == null) {
        viewModel.lock()
        onBack()
    }

    sitePendingRemoval?.let { site ->
        AlertDialog(
            onDismissRequest = { sitePendingRemoval = null },
            title = { Text(stringResource(R.string.secret_area_remove_site_title)) },
            text = { Text(stringResource(R.string.secret_area_remove_site_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveSite(site.manga.secretSiteKey.orEmpty())
                        sitePendingRemoval = null
                    },
                ) {
                    Text(stringResource(R.string.secret_area_remove_site))
                }
            },
            dismissButton = {
                TextButton(onClick = { sitePendingRemoval = null }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }

    if (showDeleteAllConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirmation = false },
            title = { Text(stringResource(R.string.secret_area_delete_all_title)) },
            text = { Text(stringResource(R.string.secret_area_delete_all_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteAll()
                        showDeleteAllConfirmation = false
                    },
                ) {
                    Text(stringResource(R.string.secret_area_delete_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllConfirmation = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.secret_area_title)) },
                actions = {
                    if (state.isUnlocked && !state.isLoading && !state.contentError) {
                        SecretAreaLayoutAction(
                            isGridLayout = isGridLayout,
                            onLayoutChanged = { isGrid ->
                                viewModel.setPrivateAreaLayout(
                                    if (isGrid) LibraryLayout.GRID else LibraryLayout.LIST,
                                )
                            },
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selectedSiteKey != null) {
                            selectedSiteKey = null
                        } else {
                            if (state.isUnlocked) viewModel.lock()
                            onBack()
                        }
                    }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_action),
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        if (!state.isUnlocked) {
            PinGate(
                state = state,
                pin = pin,
                onPinChanged = { pin = it.take(PIN_LENGTH).filter { char -> char in '0'..'9' } },
                confirmation = pinConfirmation,
                onConfirmationChanged = {
                    pinConfirmation = it.take(PIN_LENGTH).filter { char -> char in '0'..'9' }
                },
                onSubmit = {
                    viewModel.submitPin(
                        pin = pin,
                        confirmation = pinConfirmation.takeUnless { state.hasPin },
                    )
                },
                modifier = Modifier.padding(contentPadding),
            )
        } else if (state.isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
            }
        } else if (state.contentError) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.secret_area_content_error))
            }
        } else {
            SecretContent(
                state = state,
                selectedSiteKey = selectedSiteKey,
                onOpenSite = { selectedSiteKey = it },
                onCloseSite = { selectedSiteKey = null },
                contentPadding = contentPadding,
                showMutedReleases = showMutedReleases,
                onToggleMutedReleases = { showMutedReleases = !showMutedReleases },
                onCheckSite = onCheckSite,
                onSetMonitoringEnabled = onSetMonitoringEnabled,
                onRemoveSite = { sitePendingRemoval = it },
                onMuteChapter = onMuteChapter,
                onMuteManga = onMuteManga,
                onMoveMangaToLibrary = onMoveMangaToLibrary,
                onDeleteAll = { showDeleteAllConfirmation = true },
                onOpenRelease = onOpenRelease,
                backupPassword = backupPassword,
                onBackupPasswordChanged = { backupPassword = it },
                onExportBackup = {
                    onExportBackup(backupPassword)
                    backupPassword = ""
                },
                onImportBackup = {
                    onImportBackup(backupPassword)
                    backupPassword = ""
                },
            )
        }
    }
}

@Composable
private fun PinGate(
    state: SecretAreaUiState,
    pin: String,
    onPinChanged: (String) -> Unit,
    confirmation: String,
    onConfirmationChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(
                if (state.hasPin) {
                    R.string.secret_area_title
                } else {
                    R.string.secret_area_pin_setup_title
                },
            ),
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(
                if (state.hasPin) {
                    R.string.secret_area_pin_unlock_message
                } else {
                    R.string.secret_area_pin_setup_message
                },
            ),
        )
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = onPinChanged,
            label = { Text(stringResource(R.string.secret_area_pin_label)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            enabled = !state.isPinBusy,
        )
        if (!state.hasPin) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = confirmation,
                onValueChange = onConfirmationChanged,
                label = { Text(stringResource(R.string.secret_area_pin_confirm_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                enabled = !state.isPinBusy,
            )
        }
        if (state.pinError) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.secret_area_pin_error),
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onSubmit,
            enabled = !state.isPinBusy && pin.length == PIN_LENGTH &&
                (state.hasPin || confirmation.length == PIN_LENGTH),
        ) {
            if (state.isPinBusy) {
                CircularProgressIndicator()
            } else {
                Text(stringResource(R.string.secret_area_pin_submit))
            }
        }
    }
}

@Composable
internal fun SecretContent(
    state: SecretAreaUiState,
    selectedSiteKey: String?,
    onOpenSite: (String) -> Unit,
    onCloseSite: () -> Unit,
    contentPadding: PaddingValues,
    showMutedReleases: Boolean,
    onToggleMutedReleases: () -> Unit,
    onCheckSite: (String) -> Unit,
    onSetMonitoringEnabled: (String, Boolean) -> Unit,
    onRemoveSite: (SecretSiteUiState) -> Unit,
    onMuteChapter: (String, String, Boolean) -> Unit,
    onMuteManga: (String, Boolean) -> Unit,
    onMoveMangaToLibrary: (String) -> Unit,
    onDeleteAll: () -> Unit,
    onOpenRelease: (String) -> Unit,
    backupPassword: String,
    onBackupPasswordChanged: (String) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    val isGridLayout = state.privateAreaLayout == LibraryLayout.GRID
    val selectedSite = state.sites.firstOrNull { it.manga.secretSiteKey == selectedSiteKey }
    if (selectedSite != null) {
        SecretSiteDetails(
            site = selectedSite,
            isGridLayout = isGridLayout,
            layoutPreferenceError = state.layoutPreferenceError,
            contentPadding = contentPadding,
            privateManga = state.secretManga.filter {
                it.normalizedDomain == selectedSite.manga.normalizedDomain
            },
            isChecking = state.checkingSourceKey == selectedSite.manga.secretSiteKey,
            showMutedReleases = showMutedReleases,
            onBack = onCloseSite,
            onCheck = {
                selectedSite.manga.secretSiteKey?.let(onCheckSite)
            },
            onSetMonitoringEnabled = { enabled ->
                selectedSite.manga.secretSiteKey?.let {
                    onSetMonitoringEnabled(it, enabled)
                }
            },
            onRemoveSite = { onRemoveSite(selectedSite) },
            onMuteManga = onMuteManga,
            onMuteChapter = onMuteChapter,
            onMoveMangaToLibrary = onMoveMangaToLibrary,
            onOpenRelease = onOpenRelease,
            onToggleMutedReleases = onToggleMutedReleases,
        )
        return
    }
    val visibleContent = state.sites.isNotEmpty() || state.secretManga.isNotEmpty()
    LazyVerticalGrid(
        columns = if (isGridLayout) {
            GridCells.Adaptive(minSize = PRIVATE_GRID_MIN_SIZE)
        } else {
            GridCells.Fixed(1)
        },
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.layoutPreferenceError) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.secret_area_layout_save_failed),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        if (!visibleContent) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(R.string.secret_area_empty))
            }
        }
        if (state.sites.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.secret_area_sources),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(state.sites, key = { "site:${it.manga.id}" }) { site ->
                SecretSiteCard(
                    site = site,
                    isGridLayout = isGridLayout,
                    onClick = { site.manga.secretSiteKey?.let(onOpenSite) },
                )
            }
        }
        if (state.secretManga.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.secret_area_manga),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(state.secretManga, key = { "manga:${it.id}" }) { manga ->
                SecretMangaCard(
                    manga = manga,
                    isGridLayout = isGridLayout,
                    onMute = { onMuteManga(manga.id, !manga.isMuted) },
                    onMoveToLibrary = { onMoveMangaToLibrary(manga.id) },
                )
            }
        }
        if (state.operationError || state.lastCheckResult?.failureCode != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(
                        if (state.operationError) {
                            R.string.secret_area_operation_failed
                        } else {
                            R.string.secret_area_check_failed
                        },
                    ),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        } else if (state.lastCheckResult != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(R.string.secret_area_check_complete))
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            OutlinedButton(
                onClick = onDeleteAll,
                enabled = !state.operationBusy && state.checkingSourceKey == null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null)
                Text(
                    stringResource(R.string.secret_area_delete_all),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider()
                Text(
                    stringResource(R.string.secret_area_backup_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(stringResource(R.string.secret_area_backup_message))
                OutlinedTextField(
                    value = backupPassword,
                    onValueChange = onBackupPasswordChanged,
                    label = { Text(stringResource(R.string.secret_area_backup_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    enabled = !state.secretBackupInProgress,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportBackup,
                        enabled = !state.secretBackupInProgress && backupPassword.length >= 8,
                    ) {
                        Text(stringResource(R.string.secret_area_backup_export))
                    }
                    OutlinedButton(
                        onClick = onImportBackup,
                        enabled = !state.secretBackupInProgress && backupPassword.length >= 8,
                    ) {
                        Text(stringResource(R.string.secret_area_backup_import))
                    }
                }
                if (state.secretBackupInProgress) {
                    CircularProgressIndicator()
                } else if (state.secretBackupFailed) {
                    Text(
                        stringResource(R.string.secret_area_backup_failed),
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (state.secretBackupSucceeded) {
                    Text(stringResource(R.string.secret_area_backup_succeeded))
                }
            }
        }
    }
}

@Composable
private fun SecretSiteCard(
    site: SecretSiteUiState,
    isGridLayout: Boolean,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag(SECRET_SITE_CARD_TAG),
    ) {
        if (isGridLayout) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrivateCoverImage(
                    title = site.manga.title,
                    imageUrl = site.manga.coverImageUri,
                    modifier = Modifier.fillMaxWidth().aspectRatio(PRIVATE_COVER_ASPECT_RATIO),
                )
                SecretSiteCardText(site)
            }
        } else {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrivateCoverImage(
                    title = site.manga.title,
                    imageUrl = site.manga.coverImageUri,
                    modifier = Modifier.width(64.dp).height(88.dp),
                )
                SecretSiteCardText(site)
            }
        }
    }
}

@Composable
private fun SecretSiteCardText(site: SecretSiteUiState) {
    val latestRelease = site.chapters.firstOrNull()?.label
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(site.manga.title, style = MaterialTheme.typography.titleMedium)
        Text(
            latestRelease?.let {
                stringResource(R.string.secret_area_latest_release, it)
            } ?: stringResource(R.string.secret_area_source_empty),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
        )
        if (site.latestAttempt?.outcome == "FAILURE") {
            Text(
                stringResource(
                    R.string.secret_area_error_code,
                    site.latestAttempt.errorCode ?: "UNKNOWN",
                ),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun SecretSiteDetails(
    site: SecretSiteUiState,
    isGridLayout: Boolean,
    layoutPreferenceError: Boolean,
    contentPadding: PaddingValues,
    privateManga: List<MangaSummary>,
    isChecking: Boolean,
    showMutedReleases: Boolean,
    onBack: () -> Unit,
    onCheck: () -> Unit,
    onSetMonitoringEnabled: (Boolean) -> Unit,
    onRemoveSite: () -> Unit,
    onMuteManga: (String, Boolean) -> Unit,
    onMuteChapter: (String, String, Boolean) -> Unit,
    onMoveMangaToLibrary: (String) -> Unit,
    onOpenRelease: (String) -> Unit,
    onToggleMutedReleases: () -> Unit,
) {
    val enabled = site.settings?.isEnabled == true
    LazyVerticalGrid(
        columns = if (isGridLayout) {
            GridCells.Adaptive(minSize = PRIVATE_GRID_MIN_SIZE)
        } else {
            GridCells.Fixed(1)
        },
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (layoutPreferenceError) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.secret_area_layout_save_failed),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrivateCoverImage(
                    title = site.manga.title,
                    imageUrl = site.manga.coverImageUri,
                    modifier = Modifier.width(80.dp).height(112.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(site.manga.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        site.manga.normalizedDomain ?: site.manga.title,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (site.isSupported) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = onCheck,
                            enabled = !isChecking,
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator()
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Text(
                                    stringResource(R.string.secret_area_refresh),
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = { onSetMonitoringEnabled(!enabled) },
                        ) {
                            Icon(
                                imageVector = if (enabled) {
                                    Icons.Filled.Pause
                                } else {
                                    Icons.Filled.PlayArrow
                                },
                                contentDescription = null,
                                modifier = Modifier.testTag("secret_site_monitoring_action_icon"),
                            )
                            Text(
                                stringResource(
                                    if (enabled) R.string.secret_area_pause
                                    else R.string.secret_area_resume,
                                ),
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                }
                if (!enabled) Text(stringResource(R.string.secret_area_site_paused))
                if (!site.isSupported) {
                    Text(
                        stringResource(R.string.secret_area_site_unsupported),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                site.latestAttempt?.takeIf { it.outcome == "FAILURE" }?.let { attempt ->
                    Text(
                        stringResource(
                            R.string.secret_area_error_code,
                            attempt.errorCode ?: "UNKNOWN",
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onMuteManga(site.manga.id, !site.manga.isMuted)
                        },
                    ) {
                        Icon(
                            imageVector = if (site.manga.isMuted) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.AutoMirrored.Filled.VolumeOff
                            },
                            contentDescription = null,
                            modifier = Modifier.testTag("secret_site_mute_action_icon"),
                        )
                        Text(
                            stringResource(
                                if (site.manga.isMuted) R.string.secret_area_unmute_work
                                else R.string.secret_area_mute_work,
                            ),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = onRemoveSite,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.testTag("secret_site_remove_action_icon"),
                        )
                        Text(
                            stringResource(R.string.secret_area_remove_site),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                stringResource(R.string.secret_area_site_releases),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        val visibleChapters = site.chapters.filter {
            !site.manga.isMuted && (showMutedReleases || !it.isMuted)
        }
        if (visibleChapters.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(R.string.secret_area_source_empty))
            }
        } else {
            items(
                visibleChapters,
                key = { "release:${site.manga.id}:${it.id}" },
            ) { chapter ->
                SecretReleaseCard(
                    chapter = chapter,
                    isGridLayout = isGridLayout,
                    onOpen = { onOpenRelease(chapter.url) },
                )
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            TextButton(onClick = onToggleMutedReleases) {
                Text(
                    stringResource(
                        if (showMutedReleases) R.string.secret_area_hide_muted
                        else R.string.secret_area_show_muted,
                    ),
                )
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                stringResource(R.string.secret_area_manga),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        if (privateManga.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(R.string.secret_area_no_site_manga))
            }
        } else {
            items(privateManga, key = { "manga:${it.id}" }) { manga ->
                SecretMangaCard(
                    manga = manga.copy(
                        originalCoverUrl = manga.coverImageUri
                            ?: privateMangaPreviewUrl(manga, site.chapters),
                    ),
                    isGridLayout = isGridLayout,
                    onMute = { onMuteManga(manga.id, !manga.isMuted) },
                    onMoveToLibrary = { onMoveMangaToLibrary(manga.id) },
                )
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.back_action)) }
        }
    }
}

@Composable
private fun SecretReleaseCard(
    chapter: TrackedChapter,
    isGridLayout: Boolean,
    onOpen: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        if (isGridLayout) {
            Column {
                PrivateCoverImage(
                    title = chapter.label,
                    imageUrl = chapter.previewImageUrl,
                    modifier = Modifier.fillMaxWidth().aspectRatio(PRIVATE_COVER_ASPECT_RATIO),
                )
                SecretReleaseCardActions(chapter, onOpen)
            }
        } else {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrivateCoverImage(
                    title = chapter.label,
                    imageUrl = chapter.previewImageUrl,
                    modifier = Modifier.width(64.dp).height(88.dp),
                )
                SecretReleaseCardActions(chapter, onOpen)
            }
        }
    }
}

@Composable
private fun SecretReleaseCardActions(
    chapter: TrackedChapter,
    onOpen: () -> Unit,
) {
    Column(Modifier.padding(12.dp)) {
        TextButton(onClick = onOpen, contentPadding = PaddingValues(0.dp)) {
            Text(chapter.label, modifier = Modifier.fillMaxWidth())
        }
        HorizontalDivider()
        TextButton(onClick = onOpen) {
            Text(stringResource(R.string.secret_area_read_manga))
        }
    }
}

@Composable
private fun SecretMangaCard(
    manga: MangaSummary,
    isGridLayout: Boolean,
    onMute: () -> Unit,
    onMoveToLibrary: () -> Unit,
) {
    Card(
        Modifier
            .fillMaxWidth()
            .testTag(SECRET_MANGA_CARD_TAG),
    ) {
        if (isGridLayout) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrivateCoverImage(
                    title = manga.title,
                    imageUrl = manga.coverImageUri,
                    modifier = Modifier.fillMaxWidth().aspectRatio(PRIVATE_COVER_ASPECT_RATIO),
                )
                SecretMangaCardDetails(manga, onMute, onMoveToLibrary)
            }
        } else {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrivateCoverImage(
                    title = manga.title,
                    imageUrl = manga.coverImageUri,
                    modifier = Modifier.width(64.dp).height(88.dp),
                )
                SecretMangaCardDetails(manga, onMute, onMoveToLibrary)
            }
        }
    }
}

@Composable
private fun SecretMangaCardDetails(
    manga: MangaSummary,
    onMute: () -> Unit,
    onMoveToLibrary: () -> Unit,
) {
    Column {
        Text(manga.title, style = MaterialTheme.typography.titleMedium)
        Text(
            manga.latestChapterNumber?.let {
                stringResource(R.string.secret_area_latest_chapter, it)
            } ?: stringResource(R.string.secret_area_no_numbered_chapter),
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = onMute) {
            Text(
                stringResource(
                    if (manga.isMuted) R.string.secret_area_unmute_work
                    else R.string.secret_area_mute_work,
                ),
            )
        }
        TextButton(onClick = onMoveToLibrary) {
            Text(stringResource(R.string.secret_area_move_to_library))
        }
    }
}

@Composable
internal fun SecretAreaLayoutAction(
    isGridLayout: Boolean,
    onLayoutChanged: (Boolean) -> Unit,
) {
    IconButton(onClick = { onLayoutChanged(!isGridLayout) }) {
        Icon(
            imageVector = if (isGridLayout) {
                Icons.AutoMirrored.Filled.ViewList
            } else {
                Icons.Filled.GridView
            },
            contentDescription = stringResource(
                if (isGridLayout) {
                    R.string.library_layout_switch_to_list
                } else {
                    R.string.library_layout_switch_to_grid
                },
            ),
        )
    }
}

private fun privateMangaPreviewUrl(
    manga: MangaSummary,
    chapters: List<TrackedChapter>,
): String? {
    val normalizedMangaTitle = normalizePrivateMangaTitle(manga.title)
    if (normalizedMangaTitle.isEmpty()) return null
    val exact = chapters.firstOrNull { chapter ->
        chapter.previewImageUrl != null &&
            normalizePrivateMangaTitle(chapter.label) == normalizedMangaTitle
    }
    if (exact != null) return exact.previewImageUrl
    return chapters.firstOrNull { chapter ->
        val normalizedChapterTitle = normalizePrivateMangaTitle(chapter.label)
        chapter.previewImageUrl != null &&
            (normalizedChapterTitle.contains(normalizedMangaTitle) ||
                normalizedMangaTitle.contains(normalizedChapterTitle))
    }?.previewImageUrl
}

private fun normalizePrivateMangaTitle(title: String): String =
    title
        .replace(Regex("^\\[[^]]+]\\s*"), "")
        .lowercase()
        .replace(Regex("\\s+"), " ")
        .trim()

@Composable
private fun PrivateCoverImage(
    title: String,
    imageUrl: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            title.take(1),
            modifier = Modifier.widthIn(max = 64.dp),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (imageUrl != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .memoryCachePolicy(CachePolicy.DISABLED)
                    .diskCachePolicy(CachePolicy.DISABLED)
                    .build(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? =
    when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.findFragmentActivity()
        else -> null
    }

private const val PIN_LENGTH = 6
internal const val SECRET_MANGA_CARD_TAG = "secret_manga_card"
internal const val SECRET_SITE_CARD_TAG = "secret_site_card"
private val PRIVATE_GRID_MIN_SIZE = 150.dp
private const val PRIVATE_COVER_ASPECT_RATIO = 0.72f
