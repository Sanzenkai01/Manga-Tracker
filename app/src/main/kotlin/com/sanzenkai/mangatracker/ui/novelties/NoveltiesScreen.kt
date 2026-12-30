package com.sanzenkai.mangatracker.ui.novelties

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanzenkai.mangatracker.R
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
) {
    val zoneId = remember { ZoneId.systemDefault() }
    val locale = remember { Locale.getDefault() }
    Scaffold(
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
                if (state.dayGroups.isEmpty()) {
                    item("novelties-empty") {
                        Text(
                            text = stringResource(R.string.novelties_empty),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                state.dayGroups.forEach { group ->
                    item("novelties-day-${group.day}") {
                        Text(
                            text = group.day.noveltiesDayLabel(
                                zoneId = zoneId,
                                locale = locale,
                            ),
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    items(group.chapters, key = { it.chapterId }) { chapter ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = chapter.mangaTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = chapter.chapterLabel,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (chapter.isRead) {
                                        FontWeight.Normal
                                    } else {
                                        FontWeight.SemiBold
                                    },
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Button(
                                        onClick = { onOpenChapter(chapter.chapterUrl) },
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                    ) {
                                        Text(stringResource(R.string.novelties_open))
                                    }
                                    if (!chapter.isRead) {
                                        TextButton(
                                            onClick = { onMarkAsRead(chapter.chapterId) },
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                        ) {
                                            Text(stringResource(R.string.novelties_mark_read))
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
