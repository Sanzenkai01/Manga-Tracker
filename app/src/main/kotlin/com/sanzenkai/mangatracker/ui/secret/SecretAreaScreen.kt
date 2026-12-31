package com.sanzenkai.mangatracker.ui.secret

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sanzenkai.mangatracker.R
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
    val activity = context as? Activity
    var pin by remember { mutableStateOf("") }
    var pinConfirmation by remember { mutableStateOf("") }
    var backupPassword by remember { mutableStateOf("") }
    var sitePendingRemoval by remember { mutableStateOf<SecretSiteUiState?>(null) }
    var showDeleteAllConfirmation by remember { mutableStateOf(false) }
    var showMutedReleases by remember { mutableStateOf(false) }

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
        if (!state.isUnlocked) backupPassword = ""
        if (state.isUnlocked) {
            pin = ""
            pinConfirmation = ""
        }
    }

    BackHandler(enabled = state.isUnlocked) {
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
                navigationIcon = {
                    IconButton(onClick = {
                        if (state.isUnlocked) viewModel.lock()
                        onBack()
                    }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_action),
                        )
                    }
                },
                actions = {
                    if (state.isUnlocked) {
                        IconButton(onClick = viewModel::lock) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = stringResource(R.string.secret_area_lock),
                            )
                        }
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
private fun SecretContent(
    state: SecretAreaUiState,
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
    val visibleContent = state.sites.isNotEmpty() || state.secretManga.isNotEmpty()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!visibleContent) {
            item { Text(stringResource(R.string.secret_area_empty)) }
        }
        if (state.sites.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.secret_area_sources),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(state.sites, key = { "site:${it.manga.id}" }) { site ->
                SecretSiteCard(
                    site = site,
                    isChecking = state.checkingSourceKey == site.manga.secretSiteKey,
                    onCheck = { site.manga.secretSiteKey?.let(onCheckSite) },
                    onToggleMonitoring = { enabled ->
                        site.manga.secretSiteKey?.let { onSetMonitoringEnabled(it, enabled) }
                    },
                    onRemove = { onRemoveSite(site) },
                    onMute = { onMuteManga(site.manga.id, !site.manga.isMuted) },
                )
            }
            items(
                state.sites.flatMap { site ->
                    site.chapters
                        .filter { !site.manga.isMuted && (showMutedReleases || !it.isMuted) }
                        .map { chapter -> site.manga.id to chapter }
                },
                key = { (mangaId, chapter) -> "release:$mangaId:${chapter.id}" },
            ) { (mangaId, chapter) ->
                SecretReleaseCard(
                    chapter = chapter,
                    onOpen = { onOpenRelease(chapter.url) },
                    onMute = { onMuteChapter(mangaId, chapter.id, !chapter.isMuted) },
                )
            }
            item {
                TextButton(onClick = onToggleMutedReleases) {
                    Text(
                        stringResource(
                            if (showMutedReleases) {
                                R.string.secret_area_hide_muted
                            } else {
                                R.string.secret_area_show_muted
                            },
                        ),
                    )
                }
            }
        }
        if (state.secretManga.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.secret_area_manga),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(state.secretManga, key = { "manga:${it.id}" }) { manga ->
                SecretMangaCard(
                    manga = manga,
                    onMute = { onMuteManga(manga.id, !manga.isMuted) },
                    onMoveToLibrary = { onMoveMangaToLibrary(manga.id) },
                )
            }
        }
        if (state.operationError || state.lastCheckResult?.failureCode != null) {
            item {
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
            item { Text(stringResource(R.string.secret_area_check_complete)) }
        }
        item {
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
        item {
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
    isChecking: Boolean,
    onCheck: () -> Unit,
    onToggleMonitoring: (Boolean) -> Unit,
    onRemove: () -> Unit,
    onMute: () -> Unit,
) {
    val enabled = site.settings?.isEnabled == true
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(site.manga.title, style = MaterialTheme.typography.titleMedium)
            site.latestAttempt?.let { attempt ->
                if (attempt.outcome == "FAILURE") {
                    Text(
                        stringResource(
                            R.string.secret_area_error_code,
                            attempt.errorCode ?: "UNKNOWN",
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (!enabled) Text(stringResource(R.string.secret_area_site_paused))
            if (!site.isSupported) {
                Text(
                    stringResource(R.string.secret_area_site_unsupported),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            TextButton(onClick = onMute) {
                Text(
                    stringResource(
                        if (site.manga.isMuted) {
                            R.string.secret_area_unmute_work
                        } else {
                            R.string.secret_area_mute_work
                        },
                    ),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (site.isSupported) {
                    OutlinedButton(onClick = onCheck, enabled = !isChecking) {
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
                    TextButton(onClick = { onToggleMonitoring(!enabled) }) {
                        Text(
                            stringResource(
                                if (enabled) {
                                    R.string.secret_area_pause
                                } else {
                                    R.string.secret_area_resume
                                },
                            ),
                        )
                    }
                }
                TextButton(onClick = onRemove) {
                    Text(stringResource(R.string.secret_area_remove_site))
                }
            }
        }
    }
}

@Composable
private fun SecretReleaseCard(
    chapter: TrackedChapter,
    onOpen: () -> Unit,
    onMute: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            TextButton(onClick = onOpen, contentPadding = PaddingValues(0.dp)) {
                Text(chapter.label, modifier = Modifier.fillMaxWidth())
            }
            HorizontalDivider()
            TextButton(onClick = onMute) {
                Text(
                    stringResource(
                        if (chapter.isMuted) {
                            R.string.secret_area_unmute
                        } else {
                            R.string.secret_area_mute
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun SecretMangaCard(
    manga: MangaSummary,
    onMute: () -> Unit,
    onMoveToLibrary: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(manga.title, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onMute) {
                Text(
                    stringResource(
                        if (manga.isMuted) {
                            R.string.secret_area_unmute_work
                        } else {
                            R.string.secret_area_mute_work
                        },
                    ),
                )
            }
            TextButton(onClick = onMoveToLibrary) {
                Text(stringResource(R.string.secret_area_move_to_library))
            }
        }
    }
}

private const val PIN_LENGTH = 6
