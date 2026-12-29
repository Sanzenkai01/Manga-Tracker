package com.sanzenkai.mangatracker.ui.settings

import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.AppThemeMode
import com.sanzenkai.mangatracker.core.domain.model.MonitoringInterval
import com.sanzenkai.mangatracker.core.domain.model.QuietHours
import java.io.File
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    notificationsEnabled: Boolean,
    onBack: () -> Unit,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onMonitoringIntervalChanged: (MonitoringInterval) -> Unit,
    onUnmeteredOnlyChanged: (Boolean) -> Unit,
    onQuietHoursChanged: (QuietHours) -> Unit,
    onEnableNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onConfigureSite: () -> Unit,
    onChooseAutomaticBackupFolder: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onDownloadAppUpdate: () -> Unit,
    onInstallAppUpdate: (File) -> Unit,
) {
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    var showIntervalDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_action),
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        when {
            state.isLoading -> SettingsCenteredContent(contentPadding) {
                CircularProgressIndicator()
            }
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                state.error?.let { error ->
                    Text(error, color = MaterialTheme.colorScheme.error)
                }
                SettingsSection(
                    title = stringResource(R.string.settings_section_appearance),
                ) {
                    SettingsValueRow(
                        icon = Icons.Filled.Palette,
                        title = stringResource(R.string.settings_theme_title),
                        value = stringResource(state.themeMode.labelResource()),
                        onClick = { showThemeDialog = true },
                    )
                }
                SettingsSection(
                    title = stringResource(R.string.settings_section_searches),
                ) {
                    SettingsValueRow(
                        icon = Icons.Filled.Schedule,
                        title = stringResource(R.string.settings_monitoring_interval_title),
                        value = stringResource(state.monitoringInterval.labelResource()),
                        description = stringResource(R.string.settings_monitoring_limitation),
                        onClick = { showIntervalDialog = true },
                    )
                    SettingsSwitchOption(
                        icon = Icons.Filled.Wifi,
                        title = stringResource(R.string.settings_unmetered_only_title),
                        description = stringResource(R.string.settings_unmetered_only_description),
                        checked = state.unmeteredOnly,
                        onCheckedChange = onUnmeteredOnlyChanged,
                    )
                    SettingsSwitchOption(
                        icon = Icons.Filled.Bedtime,
                        title = stringResource(R.string.settings_quiet_hours_title),
                        description = stringResource(R.string.settings_quiet_hours_description),
                        checked = state.quietHours.isEnabled,
                        onCheckedChange = { isEnabled ->
                            onQuietHoursChanged(state.quietHours.copy(isEnabled = isEnabled))
                        },
                    )
                    if (state.quietHours.isEnabled) {
                        val context = LocalContext.current
                        SettingsTimeOption(
                            icon = Icons.Filled.AccessTime,
                            title = stringResource(R.string.settings_quiet_hours_start),
                            time = formatMinuteOfDay(state.quietHours.startMinuteOfDay),
                            contentDescription = stringResource(
                                R.string.settings_quiet_hours_time_accessibility,
                                stringResource(R.string.settings_quiet_hours_start),
                                formatMinuteOfDay(state.quietHours.startMinuteOfDay),
                            ),
                            onClick = {
                                showQuietHoursPicker(
                                    context,
                                    state.quietHours.startMinuteOfDay,
                                ) { hour, minute ->
                                    onQuietHoursChanged(
                                        state.quietHours.copy(
                                            startMinuteOfDay = hour * QuietHours.MINUTES_PER_HOUR + minute,
                                        ),
                                    )
                                }
                            },
                        )
                        SettingsTimeOption(
                            icon = Icons.Filled.AccessTime,
                            title = stringResource(R.string.settings_quiet_hours_end),
                            time = formatMinuteOfDay(state.quietHours.endMinuteOfDay),
                            contentDescription = stringResource(
                                R.string.settings_quiet_hours_time_accessibility,
                                stringResource(R.string.settings_quiet_hours_end),
                                formatMinuteOfDay(state.quietHours.endMinuteOfDay),
                            ),
                            onClick = {
                                showQuietHoursPicker(
                                    context,
                                    state.quietHours.endMinuteOfDay,
                                ) { hour, minute ->
                                    onQuietHoursChanged(
                                        state.quietHours.copy(
                                            endMinuteOfDay = hour * QuietHours.MINUTES_PER_HOUR + minute,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                }
                SettingsSection(
                    title = stringResource(R.string.settings_section_notifications),
                ) {
                    SettingsInfoRow(
                        icon = if (notificationsEnabled) {
                            Icons.Filled.CheckCircle
                        } else {
                            Icons.Filled.NotificationsOff
                        },
                        title = stringResource(
                            if (notificationsEnabled) {
                                R.string.settings_notifications_status_enabled
                            } else {
                                R.string.settings_notifications_status_disabled
                            },
                        ),
                        description = stringResource(
                            if (notificationsEnabled) R.string.settings_notifications_enabled
                            else R.string.settings_notifications_disabled,
                        ),
                        tint = if (notificationsEnabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error,
                    )
                    if (!notificationsEnabled) {
                        SettingsActionRow(
                            icon = Icons.Filled.NotificationsActive,
                            title = stringResource(R.string.settings_enable_notifications),
                            onClick = onEnableNotifications,
                        )
                    }
                    SettingsActionRow(
                        icon = Icons.Filled.Notifications,
                        title = stringResource(R.string.settings_open_notification_settings),
                        description = stringResource(R.string.settings_notification_permission_help),
                        onClick = onOpenNotificationSettings,
                    )
                }
                SettingsSection(
                    title = stringResource(R.string.settings_section_backup),
                ) {
                    SettingsInfoRow(
                        icon = Icons.Filled.Info,
                        title = stringResource(R.string.settings_backup_title),
                        description = stringResource(R.string.settings_backup_description),
                    )
                    SettingsInfoRow(
                        icon = Icons.Filled.Backup,
                        title = stringResource(
                            R.string.settings_automatic_backup_last,
                            state.lastAutomaticBackupAtEpochMillis
                                ?.let(::formatAutomaticBackupDate)
                                ?: stringResource(R.string.settings_automatic_backup_never),
                        ),
                        description = stringResource(R.string.settings_automatic_backup_description),
                    )
                    if (state.lastAutomaticBackupFailed) {
                        SettingsInfoRow(
                            icon = Icons.Filled.Info,
                            title = stringResource(R.string.settings_automatic_backup_failed),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                    SettingsActionRow(
                        icon = Icons.Filled.FolderOpen,
                        title = stringResource(
                            if (state.automaticBackupFolderConfigured) {
                                R.string.settings_automatic_backup_change_folder
                            } else {
                                R.string.settings_automatic_backup_choose_folder
                            },
                        ),
                        onClick = onChooseAutomaticBackupFolder,
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.FileDownload,
                        title = stringResource(
                            if (state.isBackupInProgress && !state.isBackupImporting) {
                                R.string.settings_backup_in_progress
                            } else {
                                R.string.settings_backup_action
                            },
                        ),
                        enabled = !state.isBackupInProgress,
                        showProgress = state.isBackupInProgress && !state.isBackupImporting,
                        onClick = onExportBackup,
                    )
                    SettingsActionRow(
                        icon = Icons.Filled.FileUpload,
                        title = stringResource(
                            if (state.isBackupImporting) {
                                R.string.settings_backup_import_in_progress
                            } else {
                                R.string.settings_backup_import_action
                            },
                        ),
                        enabled = !state.isBackupInProgress,
                        showProgress = state.isBackupImporting,
                        onClick = onImportBackup,
                    )
                    state.backupMessage?.let { message ->
                        SettingsInfoRow(
                            icon = Icons.Filled.Info,
                            title = message,
                            tint = if (state.isBackupError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        )
                    }
                }
                SettingsSection(
                    title = stringResource(R.string.settings_section_sites),
                ) {
                    SettingsActionRow(
                        icon = Icons.Filled.Language,
                        title = stringResource(R.string.settings_configure_site),
                        onClick = onConfigureSite,
                    )
                }
                SettingsSection(
                    title = stringResource(R.string.settings_section_about),
                ) {
                    SettingsAppUpdateContent(
                        state = state,
                        onCheckAppUpdate = onCheckAppUpdate,
                        onDownloadAppUpdate = onDownloadAppUpdate,
                        onInstallAppUpdate = onInstallAppUpdate,
                    )
                }
            }
        }

        if (showThemeDialog) {
            AlertDialog(
                onDismissRequest = { showThemeDialog = false },
                title = { Text(stringResource(R.string.settings_theme_title)) },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState())
                            .selectableGroup(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            stringResource(R.string.settings_theme_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SettingsRadioOption(
                            title = stringResource(R.string.settings_theme_system),
                            description = stringResource(R.string.settings_theme_system_description),
                            selected = state.themeMode == AppThemeMode.SYSTEM,
                            onClick = {
                                showThemeDialog = false
                                onThemeModeChanged(AppThemeMode.SYSTEM)
                            },
                        )
                        SettingsRadioOption(
                            title = stringResource(R.string.settings_theme_light),
                            selected = state.themeMode == AppThemeMode.LIGHT,
                            onClick = {
                                showThemeDialog = false
                                onThemeModeChanged(AppThemeMode.LIGHT)
                            },
                        )
                        SettingsRadioOption(
                            title = stringResource(R.string.settings_theme_dark),
                            selected = state.themeMode == AppThemeMode.DARK,
                            onClick = {
                                showThemeDialog = false
                                onThemeModeChanged(AppThemeMode.DARK)
                            },
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showThemeDialog = false }) {
                        Text(stringResource(R.string.settings_dialog_close))
                    }
                },
            )
        }

        if (showIntervalDialog) {
            AlertDialog(
                onDismissRequest = { showIntervalDialog = false },
                title = { Text(stringResource(R.string.settings_monitoring_interval_title)) },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState())
                            .selectableGroup(),
                    ) {
                        MonitoringInterval.values().forEach { interval ->
                            SettingsRadioOption(
                                title = stringResource(interval.labelResource()),
                                selected = state.monitoringInterval == interval,
                                onClick = {
                                    showIntervalDialog = false
                                    onMonitoringIntervalChanged(interval)
                                },
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showIntervalDialog = false }) {
                        Text(stringResource(R.string.settings_dialog_close))
                    }
                },
            )
        }
    }
}

private fun MonitoringInterval.labelResource(): Int =
    when (this) {
        MonitoringInterval.ONE_HOUR -> R.string.settings_monitoring_interval_1h
        MonitoringInterval.THREE_HOURS -> R.string.settings_monitoring_interval_3h
        MonitoringInterval.SIX_HOURS -> R.string.settings_monitoring_interval_6h
        MonitoringInterval.TWELVE_HOURS -> R.string.settings_monitoring_interval_12h
        MonitoringInterval.TWENTY_FOUR_HOURS -> R.string.settings_monitoring_interval_24h
    }

@Composable
private fun AppThemeMode.labelResource(): Int =
    when (this) {
        AppThemeMode.SYSTEM -> R.string.settings_theme_system
        AppThemeMode.LIGHT -> R.string.settings_theme_light
        AppThemeMode.DARK -> R.string.settings_theme_dark
    }

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(content = content)
    }
}

@Composable
private fun SettingsValueRow(
    icon: ImageVector,
    title: String,
    value: String,
    description: String? = null,
    onClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                description?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = value,
                modifier = Modifier.weight(0.8f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
            )
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    description: String? = null,
    enabled: Boolean = true,
    showProgress: Boolean = false,
    onClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                description?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (showProgress) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun SettingsInfoRow(
    icon: ImageVector,
    title: String,
    description: String? = null,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tint,
                )
                description?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun SettingsAppUpdateContent(
    state: SettingsUiState,
    onCheckAppUpdate: () -> Unit,
    onDownloadAppUpdate: () -> Unit,
    onInstallAppUpdate: (File) -> Unit,
) {
    SettingsInfoRow(
        icon = Icons.Filled.SystemUpdate,
        title = stringResource(R.string.settings_app_update_title),
        description = stringResource(R.string.settings_app_update_description),
    )
    SettingsInfoRow(
        icon = Icons.Filled.Info,
        title = stringResource(R.string.settings_app_version, state.appVersionName),
    )
    when {
        state.isAppUpdateChecking -> {
            SettingsActionRow(
                icon = Icons.Filled.SystemUpdate,
                title = stringResource(R.string.app_update_checking),
                enabled = false,
                showProgress = true,
                onClick = {},
            )
        }
        state.isAppUpdateDownloading -> {
            AppDownloadProgress(
                downloadedBytes = state.appUpdateDownloadProgress.downloadedBytes,
                totalBytes = state.appUpdateDownloadProgress.totalBytes,
                speedBytesPerSecond = state.appUpdateDownloadProgress.speedBytesPerSecond,
                fraction = state.appUpdateDownloadProgress.fraction,
            )
        }
        state.appUpdateDownloadedFile != null -> {
            Text(
                text = state.appUpdateMessage ?: stringResource(R.string.app_update_ready),
                color = MaterialTheme.colorScheme.primary,
            )
            SettingsActionRow(
                icon = Icons.Filled.SystemUpdate,
                title = stringResource(R.string.app_update_install_action),
                onClick = { state.appUpdateDownloadedFile?.let(onInstallAppUpdate) },
            )
        }
        state.appUpdate != null -> {
            Text(
                text = stringResource(R.string.app_update_available, state.appUpdate.versionName),
                style = MaterialTheme.typography.titleSmall,
            )
            if (state.isAppUpdateError) {
                state.appUpdateMessage?.let { message ->
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
            }
            if (state.appUpdate.notes.isNotBlank()) {
                Text(
                    text = state.appUpdate.notes,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 8,
                )
            }
            SettingsActionRow(
                icon = Icons.Filled.FileDownload,
                title = stringResource(R.string.app_update_download_action),
                onClick = onDownloadAppUpdate,
            )
            SettingsActionRow(
                icon = Icons.Filled.SystemUpdate,
                title = stringResource(R.string.app_update_check_again),
                onClick = onCheckAppUpdate,
            )
        }
        else -> {
            state.appUpdateMessage?.let { message ->
                Text(
                    message,
                    color = if (state.isAppUpdateError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            SettingsActionRow(
                icon = Icons.Filled.SystemUpdate,
                title = stringResource(R.string.app_update_check_action),
                onClick = onCheckAppUpdate,
            )
        }
    }
}

@Composable
private fun SettingsRadioOption(
    title: String,
    description: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            description?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
private fun SettingsSwitchOption(
    icon: ImageVector,
    title: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .toggleable(
                    value = checked,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                )
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                description?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Switch(checked = checked, onCheckedChange = null)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun SettingsTimeOption(
    icon: ImageVector,
    title: String,
    time: String,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
            )
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier.semantics { this.contentDescription = contentDescription },
            ) {
                Text(time)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

private fun showQuietHoursPicker(
    context: Context,
    minuteOfDay: Int,
    onTimeSelected: (hour: Int, minute: Int) -> Unit,
) {
    TimePickerDialog(
        context,
        { _, hour, minute -> onTimeSelected(hour, minute) },
        minuteOfDay / QuietHours.MINUTES_PER_HOUR,
        minuteOfDay % QuietHours.MINUTES_PER_HOUR,
        DateFormat.is24HourFormat(context),
    ).show()
}

private fun formatMinuteOfDay(minuteOfDay: Int): String =
    LocalTime.of(
        minuteOfDay / QuietHours.MINUTES_PER_HOUR,
        minuteOfDay % QuietHours.MINUTES_PER_HOUR,
    ).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()))

private fun formatAutomaticBackupDate(epochMillis: Long): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
        .withLocale(Locale.getDefault())
        .format(
            java.time.Instant.ofEpochMilli(epochMillis)
                .atZone(java.time.ZoneId.systemDefault()),
        )

@Composable
private fun AppDownloadProgress(
    downloadedBytes: Long,
    totalBytes: Long,
    speedBytesPerSecond: Long,
    fraction: Float,
) {
    val progressColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val percentage = if (totalBytes > 0L) (fraction * 100f).toInt() else null
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier.size(88.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (percentage == null) {
                CircularProgressIndicator(modifier = Modifier.size(56.dp))
            } else {
                Canvas(modifier = Modifier.size(88.dp)) {
                    val stroke = 9.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = progressColor,
                        startAngle = -90f,
                        sweepAngle = 360f * fraction,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                Text(
                    text = "$percentage%",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(
                    R.string.app_update_downloaded_amount,
                    formatBytes(downloadedBytes),
                    if (totalBytes > 0L) {
                        formatBytes(totalBytes)
                    } else {
                        stringResource(R.string.app_update_unknown_size)
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(
                    R.string.app_update_download_speed,
                    formatBytes(speedBytesPerSecond) + "/s",
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024.0 && unit < units.lastIndex) {
        value /= 1024.0
        unit++
    }
    return if (unit == 0) {
        "$bytes ${units[unit]}"
    } else {
        String.format(Locale.US, "%.1f %s", value, units[unit])
    }
}

@Composable
private fun SettingsCenteredContent(
    contentPadding: PaddingValues,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
