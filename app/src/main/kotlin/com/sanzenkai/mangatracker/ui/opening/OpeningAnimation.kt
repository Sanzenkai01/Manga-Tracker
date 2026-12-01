package com.sanzenkai.mangatracker.ui.opening

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sanzenkai.mangatracker.R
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
    checkingUpdates: Boolean,
    onStarted: () -> Unit,
    onFinished: () -> Unit,
) {
    val iconOffsetY = remember { Animatable(0f) }
    val density = LocalDensity.current.density
    val overlayAlpha = remember { Animatable(1f) }
    var skipRequested by remember { mutableStateOf(false) }
    var isExiting by remember { mutableStateOf(false) }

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

        isExiting = true
        overlayAlpha.animateTo(0f, tween(durationMillis = 300))
        onFinished()
    }

    LaunchedEffect(checkingUpdates, isExiting) {
        if (checkingUpdates && !isExiting) {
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(colorResource(R.color.ic_launcher_background))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val isTap = event.changes.any { it.changedToUpIgnoreConsumed() }
                        event.changes.forEach { it.consume() }
                        if (isTap && !isExiting) skipRequested = true
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
            if (checkingUpdates) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.opening_checking_updates),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
            }
        }
    }
}

private const val OPENING_DURATION_MILLIS = 1_000L
private const val BOING_INTERVAL_MILLIS = 500L
private const val BOING_HEIGHT_DP = 20f
