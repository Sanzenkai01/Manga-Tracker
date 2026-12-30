package com.sanzenkai.mangatracker.ui.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.ui.components.MangaCoverImage
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseCalendarScreen(
    state: ReleaseCalendarUiState,
    onBack: () -> Unit,
    onMangaClick: (String) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.release_calendar_title)) },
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
            state.isLoading -> CenteredCalendarContent(contentPadding) {
                androidx.compose.material3.CircularProgressIndicator()
            }
            state.error != null -> CenteredCalendarContent(contentPadding) {
                Text(
                    text = state.error,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            !state.hasMangas -> CenteredCalendarContent(contentPadding) {
                Text(
                    text = stringResource(R.string.release_calendar_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.days, key = { it.date.toEpochDay() }) { day ->
                    val dayName = stringResource(day.date.dayOfWeek.labelResource())
                    val dayDate = day.date.format(
                        DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()),
                    )
                    CalendarDaySection(
                        day = day,
                        heading = stringResource(
                            R.string.release_calendar_day_heading,
                            dayName,
                            dayDate,
                        ),
                        onMangaClick = onMangaClick,
                    )
                }
                if (state.mangasWithoutForecast.isNotEmpty()) {
                    item(key = "without-forecast-heading") {
                        Text(
                            text = stringResource(R.string.release_calendar_without_forecast),
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(
                        items = state.mangasWithoutForecast,
                        key = { "without-forecast-${it.mangaId}" },
                    ) { manga ->
                        CalendarMangaRow(
                            manga = manga,
                            isReleased = false,
                            onClick = { onMangaClick(manga.mangaId) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDaySection(
    day: ReleaseCalendarDay,
    heading: String,
    onMangaClick: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (day.isToday) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = heading,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (day.isToday) {
                    Text(
                        text = stringResource(R.string.release_calendar_today),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            if (day.mangas.isEmpty()) {
                Text(
                    text = stringResource(R.string.release_calendar_day_empty),
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                day.mangas.forEach { manga ->
                    CalendarMangaRow(
                        manga = manga,
                        isReleased = manga.isReleased,
                        onClick = { onMangaClick(manga.mangaId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarMangaRow(
    manga: ReleaseCalendarMangaItem,
    isReleased: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MangaCoverImage(
            title = manga.title,
            imageUri = manga.coverImageUri,
            modifier = Modifier
                .size(width = 40.dp, height = 56.dp)
                .clip(RoundedCornerShape(6.dp)),
        )
        Text(
            text = manga.title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (isReleased) {
            Text(
                text = stringResource(R.string.release_calendar_released),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CenteredCalendarContent(
    contentPadding: PaddingValues,
    content: @Composable () -> Unit,
) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private fun DayOfWeek.labelResource(): Int =
    when (this) {
        DayOfWeek.MONDAY -> R.string.release_calendar_monday
        DayOfWeek.TUESDAY -> R.string.release_calendar_tuesday
        DayOfWeek.WEDNESDAY -> R.string.release_calendar_wednesday
        DayOfWeek.THURSDAY -> R.string.release_calendar_thursday
        DayOfWeek.FRIDAY -> R.string.release_calendar_friday
        DayOfWeek.SATURDAY -> R.string.release_calendar_saturday
        DayOfWeek.SUNDAY -> R.string.release_calendar_sunday
    }
