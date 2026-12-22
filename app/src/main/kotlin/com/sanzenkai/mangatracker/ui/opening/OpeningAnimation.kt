package com.sanzenkai.mangatracker.ui.opening

import android.text.format.Formatter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.update.AppUpdate
import com.sanzenkai.mangatracker.update.AppUpdateDownloadProgress
import java.io.File
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select

@Composable
fun OpeningAnimation(
    skipEntrance: Boolean,
    animateIcon: Boolean,
    checkingUpdates: Boolean,
    update: AppUpdate?,
    isDownloadingUpdate: Boolean,
    downloadProgress: AppUpdateDownloadProgress,
    downloadedFile: File?,
    updateMessage: String?,
    isUpdateError: Boolean,
    shouldHoldForUpdate: Boolean,
    onDownloadUpdate: () -> Unit,
    onDismissUpdate: () -> Unit,
    onInstallUpdate: (File) -> Unit,
    onStarted: () -> Unit,
    onFinished: () -> Unit,
) {
    val iconOffsetY = remember { Animatable(0f) }
    val density = LocalDensity.current.density
    val overlayAlpha = remember { Animatable(1f) }
    val shouldHoldForUpdateState = rememberUpdatedState(shouldHoldForUpdate)
    var skipRequested by remember { mutableStateOf(false) }
    var isExiting by remember { mutableStateOf(false) }
    val isUpdateOffer = update != null &&
        !checkingUpdates &&
        !isDownloadingUpdate &&
        downloadedFile == null

    LaunchedEffect(Unit) {
        onStarted()
        if (!skipEntrance) {
            coroutineScope {
                val entrance = launch { delay(OPENING_DURATION_MILLIS) }
                val skipWatcher = async {
                    snapshotFlow { skipRequested }.first { it }
                }
                select<Unit> {
                    entrance.onJoin {}
                    skipWatcher.onAwait {}
                }
                entrance.cancel()
                skipWatcher.cancel()
            }
        }

        snapshotFlow { shouldHoldForUpdateState.value }.first { !it }
        isExiting = true
        overlayAlpha.animateTo(0f, tween(durationMillis = 300))
        onFinished()
    }

    LaunchedEffect(animateIcon, shouldHoldForUpdate, isExiting) {
        if (animateIcon && shouldHoldForUpdate && !isExiting) {
            while (true) {
                iconOffsetY.animateTo(
                    targetValue = -BOING_HEIGHT_DP,
                    animationSpec = tween(durationMillis = 160),
                )
                iconOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.3f,
                        stiffness = 500f,
                    ),
                )
                delay(BOING_INTERVAL_MILLIS)
            }
        }
    }

    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(colorResource(R.color.ic_launcher_background))
            .clickable(
                enabled = !isUpdateOffer && downloadedFile == null,
                onClick = { skipRequested = true },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher),
                contentDescription = stringResource(R.string.opening_animation_content_description),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(128.dp)
                    .graphicsLayer {
                        translationY = iconOffsetY.value * density
                    },
            )
            when {
                checkingUpdates -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = Color.White,
                        )
                        Text(
                            text = stringResource(R.string.opening_checking_updates),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                    }
                }
                isDownloadingUpdate -> {
                    update?.let {
                        Text(
                            text = stringResource(R.string.app_update_available, it.versionName),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                    }
                    Text(
                        text = downloadProgress.percentage?.let { percentage ->
                            stringResource(R.string.opening_downloading_update, percentage)
                        } ?: stringResource(R.string.opening_downloading_update_indeterminate),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                    )
                    if (downloadProgress.percentage == null) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(
                            progress = { downloadProgress.fraction },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.app_update_downloaded_amount,
                            Formatter.formatShortFileSize(context, downloadProgress.downloadedBytes),
                            if (downloadProgress.totalBytes > 0L) {
                                Formatter.formatShortFileSize(context, downloadProgress.totalBytes)
                            } else {
                                stringResource(R.string.app_update_unknown_size)
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                    )
                    Text(
                        text = stringResource(
                            R.string.app_update_download_speed,
                            "${Formatter.formatShortFileSize(context, downloadProgress.speedBytesPerSecond)}/s",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                    )
                }
                downloadedFile != null -> {
                    Text(
                        text = updateMessage ?: stringResource(R.string.app_update_ready),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Button(
                        onClick = { onInstallUpdate(downloadedFile) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.app_update_install_action))
                    }
                    TextButton(
                        onClick = onDismissUpdate,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.app_update_later))
                    }
                }
                update != null -> {
                    Text(
                        text = stringResource(R.string.app_update_available, update.versionName),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    if (update.notes.isNotBlank()) {
                        Text(
                            text = update.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            maxLines = 6,
                        )
                    }
                    updateMessage?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isUpdateError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                Color.White
                            },
                        )
                    }
                    Button(
                        onClick = onDownloadUpdate,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.app_update_download_action))
                    }
                    TextButton(
                        onClick = onDismissUpdate,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.app_update_later))
                    }
                }
            }
        }
    }
}

private const val OPENING_DURATION_MILLIS = 1_000L
private const val BOING_INTERVAL_MILLIS = 500L
private const val BOING_HEIGHT_DP = 20f
