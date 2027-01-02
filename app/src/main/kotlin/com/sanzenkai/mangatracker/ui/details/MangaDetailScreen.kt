package com.sanzenkai.mangatracker.ui.details

import android.animation.ValueAnimator
import android.text.format.DateUtils
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.core.domain.model.MonitoringSettings
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import com.sanzenkai.mangatracker.core.domain.model.ReleaseScheduleEstimator
import java.time.DayOfWeek
import com.sanzenkai.mangatracker.monitoring.MANGA_CHECK_OUTCOME_INCOMPLETE_LIST
import com.sanzenkai.mangatracker.ui.components.MangaCoverImage
import com.sanzenkai.mangatracker.ui.labelResource
import com.sanzenkai.mangatracker.ui.readingStatusAt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val chapterLabelPrefix = Regex(
    """^(?:chapter\s+|cap(?:\.\s*|\s+))""",
    RegexOption.IGNORE_CASE,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MangaDetailScreen(
    state: MangaDetailUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onMonitoringChanged: (Boolean) -> Unit,
    onChapterReadChanged: (String, Boolean) -> Unit,
    onMarkReadThrough: (String) -> Unit,
    onUndoReadThrough: () -> Unit,
    onDismissReadThroughUndo: () -> Unit,
    onOpenChapter: (String) -> Unit,
    onChangeCover: () -> Unit,
    onChangeSite: (String) -> Unit = {},
    onOpenChapterSucceeded: (String) -> Boolean = { url ->
        onOpenChapter(url)
        true
    },
    onOpenChapterExternally: (String) -> Boolean = onOpenChapterSucceeded,
    onTrackingStateChanged: (MangaStatus, Boolean) -> Unit = { _, _ -> },
    onRatingChanged: (Int?) -> Unit = {},
    onMoveToPrivateArea: () -> Unit = {},
    onOpenSiteInBrowser: (String) -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var ratingUndoJob by remember { mutableStateOf<Job?>(null) }
    var isActionsMenuExpanded by remember { mutableStateOf(false) }
    val pendingReadChapterIdState = remember { mutableStateOf<String?>(null) }
    var isReadConfirmationVisible by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var chapterWasOpened = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    chapterWasOpened = pendingReadChapterIdState.value != null
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (chapterWasOpened && pendingReadChapterIdState.value != null) {
                        isReadConfirmationVisible = true
                    }
                    chapterWasOpened = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val readThroughCount = state.undoReadChapterIds.size
    val readThroughMessage = pluralStringResource(
        R.plurals.chapters_marked_read_through,
        readThroughCount,
        readThroughCount,
    )
    val undoLabel = stringResource(R.string.undo_action)
    val ratingRemovedMessage = stringResource(R.string.manga_rating_removed)
    LaunchedEffect(state.undoReadChapterIds) {
        if (state.undoReadChapterIds.isEmpty()) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = readThroughMessage,
            actionLabel = undoLabel,
            withDismissAction = true,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
            onUndoReadThrough()
        } else {
            onDismissReadThroughUndo()
        }
    }
    val currentManga = state.manga
    val pendingReadChapter = state.chapters.firstOrNull {
        it.id == pendingReadChapterIdState.value
    }
    if (isReadConfirmationVisible && pendingReadChapter != null && !pendingReadChapter.isRead) {
        AlertDialog(
            onDismissRequest = {
                isReadConfirmationVisible = false
                pendingReadChapterIdState.value = null
            },
            title = { Text(stringResource(R.string.chapter_mark_read_after_open_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.chapter_mark_read_after_open_message,
                        localizeChapterLabel(pendingReadChapter.label),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onChapterReadChanged(pendingReadChapter.id, true)
                        isReadConfirmationVisible = false
                        pendingReadChapterIdState.value = null
                    },
                ) {
                    Text(stringResource(R.string.novelties_mark_read))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        isReadConfirmationVisible = false
                        pendingReadChapterIdState.value = null
                    },
                ) {
                    Text(stringResource(R.string.chapter_keep_unread_action))
                }
            },
        )
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(state.manga?.title ?: stringResource(R.string.manga_details_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_action),
                        )
                    }
                },
                actions = {
                    if (state.manga != null) {
                        IconButton(
                            onClick = onRefresh,
                            enabled = !state.isRefreshing,
                        ) {
                            if (state.isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.refresh_now),
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { isActionsMenuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription =
                                        stringResource(R.string.manga_details_more_actions),
                                )
                            }
                            DropdownMenu(
                                expanded = isActionsMenuExpanded,
                                onDismissRequest = { isActionsMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.manga_change_cover)) },
                                    onClick = {
                                        isActionsMenuExpanded = false
                                        onChangeCover()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.manga_change_site)) },
                                    onClick = {
                                        isActionsMenuExpanded = false
                                        state.manga?.id?.let(onChangeSite)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.manga_move_to_private_area)) },
                                    onClick = {
                                        isActionsMenuExpanded = false
                                        onMoveToPrivateArea()
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { contentPadding ->
        when {
            state.isLoading -> CenteredDetailContent(contentPadding) {
                CircularProgressIndicator()
            }
            state.manga == null -> CenteredDetailContent(contentPadding) {
                Text(
                    text = state.error ?: stringResource(R.string.manga_details_unavailable),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
            else -> MangaDetailsContent(
                manga = state.manga,
                chapters = state.chapters,
                monitoringSettings = state.monitoringSettings,
                state = state,
                contentPadding = contentPadding,
                onMonitoringChanged = onMonitoringChanged,
                onChapterReadChanged = onChapterReadChanged,
                onMarkReadThrough = onMarkReadThrough,
                onOpenChapter = { chapter ->
                    pendingReadChapterIdState.value = chapter.id.takeUnless { chapter.isRead }
                    isReadConfirmationVisible = false
                    val opened = onOpenChapterSucceeded(chapter.url)
                    if (!opened) pendingReadChapterIdState.value = null
                },
                onOpenChapterExternally = { chapter ->
                    pendingReadChapterIdState.value = chapter.id.takeUnless { chapter.isRead }
                    isReadConfirmationVisible = false
                    if (!onOpenChapterExternally(chapter.url)) pendingReadChapterIdState.value = null
                },
                onStatusChanged = { status ->
                    currentManga?.let { manga ->
                        onTrackingStateChanged(status, manga.isFavorite)
                    }
                },
                onFavoriteChanged = { isFavorite ->
                    state.manga?.let { manga ->
                        onTrackingStateChanged(manga.status, isFavorite)
                    }
                },
                onRatingChanged = { rating ->
                    val previousRating = state.manga?.rating
                    if (rating == null && previousRating != null) {
                        ratingUndoJob?.cancel()
                        onRatingChanged(null)
                        ratingUndoJob = coroutineScope.launch {
                            val result = snackbarHostState.showSnackbar(
                                message = ratingRemovedMessage,
                                actionLabel = undoLabel,
                                withDismissAction = true,
                                duration = SnackbarDuration.Long,
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                onRatingChanged(previousRating)
                            }
                            ratingUndoJob = null
                        }
                    } else {
                        ratingUndoJob?.cancel()
                        ratingUndoJob = null
                        onRatingChanged(rating)
                    }
                },
                onOpenSiteInBrowser = onOpenSiteInBrowser,
            )
        }
    }
}

@Composable
private fun MangaDetailsContent(
    manga: Manga,
    chapters: List<TrackedChapter>,
    monitoringSettings: MonitoringSettings?,
    state: MangaDetailUiState,
    contentPadding: PaddingValues,
    onMonitoringChanged: (Boolean) -> Unit,
    onChapterReadChanged: (String, Boolean) -> Unit,
    onMarkReadThrough: (String) -> Unit,
    onOpenChapter: (TrackedChapter) -> Unit,
    onOpenChapterExternally: (TrackedChapter) -> Unit,
    onStatusChanged: (MangaStatus) -> Unit,
    onFavoriteChanged: (Boolean) -> Unit,
    onRatingChanged: (Int?) -> Unit,
    onOpenSiteInBrowser: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            MangaDetailsHeader(manga, chapters, monitoringSettings)
        }
        item {
            TrackingStatusControls(
                manga = manga,
                onStatusChanged = onStatusChanged,
                onFavoriteChanged = onFavoriteChanged,
            )
        }
        item {
            RatingControl(
                rating = manga.rating,
                onRatingChanged = onRatingChanged,
            )
        }
        oldestUnreadChapter(chapters)?.let { chapter ->
            item {
                Button(
                    onClick = { onOpenChapter(chapter) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.continue_reading))
                }
            }
        }
        if (manga.normalizedDomain in setOf("mangadex.org", "www.mangadex.org")) {
            item {
                Text(
                    text = stringResource(R.string.mangadex_source_credit),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (state.isAutomaticVerificationBlocked) {
            item {
                Text(
                    text = stringResource(R.string.automatic_verification_blocked_message),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                val siteUrl = manga.seriesUrl ?: manga.entryChapterUrl
                androidx.compose.material3.OutlinedButton(
                    onClick = { onOpenSiteInBrowser(siteUrl) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.open_site_in_browser))
                }
            }
        } else if (state.isMonitoringProblem) {
            item {
                Text(
                    text = stringResource(R.string.monitoring_problem_explanation),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        val lastOutcome = monitoringSettings?.lastOutcome
        if (lastOutcome == "FAILURE" || lastOutcome == MANGA_CHECK_OUTCOME_INCOMPLETE_LIST) {
            item {
                LastFailureDetails(monitoringSettings)
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .toggleable(
                        value = monitoringSettings?.isEnabled == true,
                        role = Role.Switch,
                        onValueChange = onMonitoringChanged,
                    )
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.monitoring_switch),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = monitoringSettings?.isEnabled == true,
                    onCheckedChange = null,
                )
            }
        }
        state.error?.takeUnless { state.isAutomaticVerificationBlocked }?.let { error ->
            item {
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        state.message?.let { message ->
            item {
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item {
            Text(
                text = stringResource(R.string.chapter_list_title),
                style = MaterialTheme.typography.titleLarge,
            )
        }
        if (chapters.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.chapter_list_empty),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            items(chapters, key = TrackedChapter::id) { chapter ->
                ChapterRow(
                    chapter = chapter,
                    lastSuccessfulCheckAtEpochMillis = monitoringSettings?.lastSuccessAtEpochMillis,
                    onOpen = { onOpenChapter(chapter) },
                    onOpenExternal = { onOpenChapterExternally(chapter) },
                    onReadChanged = { onChapterReadChanged(chapter.id, it) },
                    onMarkReadThrough = { onMarkReadThrough(chapter.id) },
                )
            }
        }
    }
}

@Composable
private fun RatingControl(
    rating: Int?,
    onRatingChanged: (Int?) -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val animationsEnabled = remember { ValueAnimator.areAnimatorsEnabled() }
    var pulseRating by remember { mutableIntStateOf(0) }
    val selectedColor = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        Color(0xFFFFC857)
    } else {
        Color(0xFF8A4B00)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Text(
            text = if (rating == null) {
                stringResource(R.string.manga_rating_prompt)
            } else {
                stringResource(R.string.manga_rating_summary, rating)
            },
            modifier = if (rating == null) {
                Modifier
            } else {
                Modifier.clickable(role = Role.Button) { onRatingChanged(null) }
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            (1..5).forEach { value ->
                val starScale by animateFloatAsState(
                    targetValue = if (pulseRating == value) 1.2f else 1f,
                    animationSpec = if (animationsEnabled) tween(110) else snap(),
                    label = "rating-star-scale",
                )
                IconButton(
                    onClick = {
                        if (rating == value) {
                            onRatingChanged(null)
                        } else {
                            onRatingChanged(value)
                            if (animationsEnabled) {
                                pulseRating = value
                                coroutineScope.launch {
                                    delay(110)
                                    if (pulseRating == value) pulseRating = 0
                                }
                            }
                        }
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if ((rating ?: 0) >= value) {
                            Icons.Filled.Star
                        } else {
                            Icons.Outlined.StarBorder
                        },
                        contentDescription = stringResource(
                            R.string.manga_rating_accessibility,
                            value,
                        ),
                        tint = if ((rating ?: 0) >= value) {
                            selectedColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .size(20.dp)
                            .scale(starScale),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackingStatusControls(
    manga: Manga,
    onStatusChanged: (MangaStatus) -> Unit,
    onFavoriteChanged: (Boolean) -> Unit,
) {
    var isStatusMenuExpanded by remember(manga.id) { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.manga_status_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.End,
        )
        Row(
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                FilterChip(
                    selected = true,
                    onClick = { isStatusMenuExpanded = true },
                    modifier = Modifier.heightIn(min = 48.dp),
                    label = { Text(stringResource(manga.status.labelResource())) },
                )
                DropdownMenu(
                    expanded = isStatusMenuExpanded,
                    onDismissRequest = { isStatusMenuExpanded = false },
                ) {
                    MangaStatus.values().forEach { status ->
                        DropdownMenuItem(
                            text = { Text(stringResource(status.labelResource())) },
                            onClick = {
                                isStatusMenuExpanded = false
                                onStatusChanged(status)
                            },
                        )
                    }
                }
            }
            IconButton(
                onClick = { onFavoriteChanged(!manga.isFavorite) },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = if (manga.isFavorite) {
                        Icons.Filled.Favorite
                    } else {
                        Icons.Outlined.FavoriteBorder
                    },
                    contentDescription = stringResource(
                        if (manga.isFavorite) {
                            R.string.manga_favorite_remove
                        } else {
                            R.string.manga_favorite_add
                        },
                    ),
                    tint = if (manga.isFavorite) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun LastFailureDetails(settings: MonitoringSettings?) {
    val outcome = when (settings?.lastOutcome) {
        MANGA_CHECK_OUTCOME_INCOMPLETE_LIST -> stringResource(R.string.last_check_incomplete)
        else -> stringResource(R.string.last_check_failed)
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = outcome,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
        settings?.lastSuccessAtEpochMillis?.let { timestamp ->
            Text(
                stringResource(R.string.last_successful_check, formatEpoch(timestamp)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun MangaDetailsHeader(
    manga: Manga,
    chapters: List<TrackedChapter>,
    monitoringSettings: MonitoringSettings?,
) {
    val forecast = remember(chapters) {
        ReleaseScheduleEstimator.estimate(chapters)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaCoverImage(
            title = manga.title,
            imageUri = manga.coverImageUri,
            modifier = Modifier
                .size(width = 72.dp, height = 96.dp)
                .clip(RoundedCornerShape(12.dp)),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(R.string.unread_chapters, chapters.count { !it.isRead }),
                style = MaterialTheme.typography.titleSmall,
            )
            val lastAttempt = monitoringSettings?.lastAttemptAtEpochMillis
            Text(
                text = lastAttempt?.let { timestamp ->
                    stringResource(
                        R.string.detail_last_checked_relative,
                        formatRelativeCheck(
                            epochMillis = timestamp,
                            justNowLabel = stringResource(R.string.detail_checked_just_now),
                        ),
                    )
                } ?: stringResource(R.string.detail_last_checked_never),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val forecastText = forecast?.let {
                stringResource(
                    R.string.release_forecast_estimate,
                    stringResource(it.dayOfWeek.releasePhraseResource()),
                )
            } ?: stringResource(R.string.release_forecast_missing)
            Text(
                text = forecastText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun DayOfWeek.releasePhraseResource(): Int =
    when (this) {
        DayOfWeek.MONDAY -> R.string.release_day_monday
        DayOfWeek.TUESDAY -> R.string.release_day_tuesday
        DayOfWeek.WEDNESDAY -> R.string.release_day_wednesday
        DayOfWeek.THURSDAY -> R.string.release_day_thursday
        DayOfWeek.FRIDAY -> R.string.release_day_friday
        DayOfWeek.SATURDAY -> R.string.release_day_saturday
        DayOfWeek.SUNDAY -> R.string.release_day_sunday
    }

@Composable
private fun ChapterRow(
    chapter: TrackedChapter,
    lastSuccessfulCheckAtEpochMillis: Long?,
    onOpen: () -> Unit,
    onOpenExternal: () -> Unit,
    onReadChanged: (Boolean) -> Unit,
    onMarkReadThrough: () -> Unit,
) {
    val status = chapter.readingStatusAt(lastSuccessfulCheckAtEpochMillis)
    val unreadDescription = stringResource(
        if (status == com.sanzenkai.mangatracker.ui.ReadingStatus.NEW) {
            R.string.chapter_status_new
        } else {
            R.string.chapter_status_unread
        },
    )
    val localizedLabel = localizeChapterLabel(chapter.label)
    val readActionDescription = stringResource(
        if (chapter.isRead) {
            R.string.chapter_mark_unread_accessibility
        } else {
            R.string.chapter_mark_read_accessibility
        },
        localizedLabel,
    )
    val moreActionsDescription = stringResource(
        R.string.chapter_more_actions_accessibility,
        localizedLabel,
    )
    var isMenuExpanded by remember(chapter.id) { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                alpha = if (chapter.isRead) 0.2f else 0.38f,
            ),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (chapter.isRead) {
                Spacer(Modifier.size(8.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 3.dp, height = 36.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (status == com.sanzenkai.mangatracker.ui.ReadingStatus.NEW) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            CircleShape,
                        )
                        .semantics { contentDescription = unreadDescription },
                )
            }
            if (status == com.sanzenkai.mangatracker.ui.ReadingStatus.NEW) {
                Text(
                    text = stringResource(R.string.chapter_status_new_badge),
                    modifier = Modifier.padding(start = 8.dp),
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = localizedLabel,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (status == com.sanzenkai.mangatracker.ui.ReadingStatus.NEW) 8.dp else 12.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = if (chapter.isRead) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                fontWeight = if (chapter.isRead) FontWeight.Normal else FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(
                onClick = { onReadChanged(!chapter.isRead) },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = if (chapter.isRead) Icons.Filled.CheckCircle
                    else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = readActionDescription,
                    tint = if (chapter.isRead) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            Box {
                IconButton(
                    onClick = { isMenuExpanded = true },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = moreActionsDescription,
                    )
                }
                DropdownMenu(
                    expanded = isMenuExpanded,
                    onDismissRequest = { isMenuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.chapter_read_through_action)) },
                        onClick = {
                            isMenuExpanded = false
                            onMarkReadThrough()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.chapter_open_external)) },
                        onClick = {
                            isMenuExpanded = false
                            onOpenExternal()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CenteredDetailContent(
    contentPadding: PaddingValues,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private fun formatEpoch(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
                .withLocale(Locale.getDefault()),
        )

private fun formatRelativeCheck(epochMillis: Long, justNowLabel: String): String {
    val now = System.currentTimeMillis()
    if (abs(now - epochMillis) < DateUtils.MINUTE_IN_MILLIS) return justNowLabel
    return DateUtils.getRelativeTimeSpanString(
        epochMillis,
        now,
        DateUtils.MINUTE_IN_MILLIS,
    ).toString().lowercaseInitialCharacter(Locale.getDefault())
}

internal fun localizeChapterLabel(
    label: String,
    locale: Locale = Locale.getDefault(),
): String {
    if (!locale.language.equals("pt", ignoreCase = true)) return label
    return chapterLabelPrefix.replaceFirst(label, "Capítulo ")
}
