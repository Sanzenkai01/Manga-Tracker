package com.sanzenkai.mangatracker.ui.novelties

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.SnackbarResult
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.RecentlyFoundChapter
import com.sanzenkai.mangatracker.ui.components.MangaCoverImage
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoveltiesScreen(
    state: NoveltiesUiState,
    onBack: () -> Unit,
    onOpenChapter: (String) -> Unit,
    onMarkAsRead: (String) -> Unit,
    onMarkMangaAsRead: (List<String>) -> Unit = {},
    onUndoMarkMangaAsRead: () -> Unit = {},
    onDismissReadUndo: () -> Unit = {},
) {
    val zoneId = remember { ZoneId.systemDefault() }
    val locale = remember { Locale.getDefault() }
    val snackbarHostState = remember { SnackbarHostState() }
    var expandedMangaKeys by remember { mutableStateOf(emptySet<String>()) }
    val undoReadChapterIds = state.undoReadChapterIds
    val undoReadMessage = undoReadChapterIds.takeIf { it.isNotEmpty() }?.let { chapterIds ->
        pluralStringResource(
            R.plurals.novelties_marked_read_message,
            chapterIds.size,
            chapterIds.size,
        )
    }
    val undoActionLabel = stringResource(R.string.undo_action)

    LaunchedEffect(undoReadChapterIds) {
        val message = undoReadMessage ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = undoActionLabel,
            withDismissAction = true,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
            onUndoMarkMangaAsRead()
        } else {
            onDismissReadUndo()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.novelties_title)) },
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
            state.isLoading -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator()
            }
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.error?.let { error ->
                    item("novelties-error") {
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                if (state.dayGroups.isEmpty() && state.error == null) {
                    item("novelties-empty") {
                        Text(
                            text = stringResource(R.string.novelties_empty),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
                state.dayGroups.forEach { dayGroup ->
                    item("novelties-day-${dayGroup.day}") {
                        Text(
                            text = dayGroup.day.noveltiesDayLabel(
                                zoneId = zoneId,
                                locale = locale,
                            ),
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    items(
                        items = dayGroup.mangaGroups,
                        key = { manga -> "novelties-${dayGroup.day}-${manga.mangaId}" },
                    ) { manga ->
                        val groupKey = "${dayGroup.day}:${manga.mangaId}"
                        val isExpanded = groupKey in expandedMangaKeys
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedMangaKeys = if (isExpanded) {
                                                expandedMangaKeys - groupKey
                                            } else {
                                                expandedMangaKeys + groupKey
                                            }
                                        }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    MangaCoverImage(
                                        title = manga.mangaTitle,
                                        imageUri = manga.coverImageUri,
                                        modifier = Modifier
                                            .size(width = 48.dp, height = 72.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = manga.mangaTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = pluralStringResource(
                                                R.plurals.novelties_manga_chapter_count,
                                                manga.chapters.size,
                                                manga.chapters.size,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            expandedMangaKeys = if (isExpanded) {
                                                expandedMangaKeys - groupKey
                                            } else {
                                                expandedMangaKeys + groupKey
                                            }
                                        },
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isExpanded) {
                                                Icons.Filled.ExpandLess
                                            } else {
                                                Icons.Filled.ExpandMore
                                            },
                                            contentDescription = stringResource(
                                                if (isExpanded) {
                                                    R.string.novelties_collapse_manga
                                                } else {
                                                    R.string.novelties_expand_manga
                                                },
                                                manga.mangaTitle,
                                            ),
                                        )
                                    }
                                }
                                if (isExpanded) {
                                    if (manga.chapters.any { !it.isRead }) {
                                        Button(
                                            onClick = {
                                                onMarkMangaAsRead(
                                                    manga.chapters.map(RecentlyFoundChapter::chapterId),
                                                )
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp)
                                                .heightIn(min = 48.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                        ) {
                                            Text(stringResource(R.string.novelties_mark_all_read))
                                        }
                                    }
                                    manga.chapters.forEach { chapter ->
                                        NoveltiesChapterRow(
                                            chapter = chapter,
                                            onOpen = { onOpenChapter(chapter.chapterUrl) },
                                            onMarkAsRead = { onMarkAsRead(chapter.chapterId) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoveltiesChapterRow(
    chapter: RecentlyFoundChapter,
    onOpen: () -> Unit,
    onMarkAsRead: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onOpen)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = chapter.chapterLabel,
            modifier = Modifier.weight(1f),
            color = if (chapter.isRead) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            fontWeight = if (chapter.isRead) FontWeight.Normal else FontWeight.SemiBold,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!chapter.isRead) {
            IconButton(
                onClick = onMarkAsRead,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = stringResource(
                        R.string.novelties_mark_read_chapter,
                        chapter.chapterLabel,
                    ),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(Modifier.size(4.dp))
    }
}

@Composable
private fun LocalDate.noveltiesDayLabel(zoneId: ZoneId, locale: Locale): String {
    val today = LocalDate.now(zoneId)
    return when (this) {
        today -> stringResource(R.string.novelties_today)
        today.minusDays(1) -> stringResource(R.string.novelties_yesterday)
        else -> DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
            .withLocale(locale)
            .format(this)
    }
}
