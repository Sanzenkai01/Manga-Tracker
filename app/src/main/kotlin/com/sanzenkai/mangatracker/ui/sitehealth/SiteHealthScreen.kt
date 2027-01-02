package com.sanzenkai.mangatracker.ui.sitehealth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sanzenkai.mangatracker.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteHealthScreen(
    state: SiteHealthUiState,
    onBack: () -> Unit,
    onRetry: (String) -> Unit,
    onConfigureSite: (String) -> Unit,
    onOpenBrowser: (String) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.site_health_title)) },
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
            state.isLoading -> SiteHealthCenteredContent(contentPadding) {
                CircularProgressIndicator()
            }
            state.error != null -> SiteHealthCenteredContent(contentPadding) {
                Text(
                    text = state.error,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
            state.mangas.isEmpty() -> SiteHealthCenteredContent(contentPadding) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    state.message?.let { message ->
                        Text(
                            text = message,
                            color = if (state.isMessageError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Text(
                        text = stringResource(R.string.site_health_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.message?.let { message ->
                    item {
                        Text(
                            text = message,
                            color = if (state.isMessageError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                items(state.mangas, key = SiteHealthManga::id) { manga ->
                    SiteHealthCard(
                        manga = manga,
                        isRetrying = state.retryingMangaId == manga.id,
                        retryEnabled = state.retryingMangaId == null,
                        onRetry = { onRetry(manga.id) },
                        onConfigureSite = { manga.configurationUrl?.let(onConfigureSite) },
                        onOpenBrowser = { manga.siteUrl?.let(onOpenBrowser) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SiteHealthCard(
    manga: SiteHealthManga,
    isRetrying: Boolean,
    retryEnabled: Boolean,
    onRetry: () -> Unit,
    onConfigureSite: () -> Unit,
    onOpenBrowser: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(manga.title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = stringResource(
                    R.string.site_health_last_success,
                    manga.lastSuccessfulCheckAtEpochMillis
                        ?.let(::formatSiteHealthDate)
                        ?: stringResource(R.string.site_health_never_succeeded),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(manga.reason.labelResource()),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (manga.reason == SiteHealthReason.AUTOMATIC_VERIFICATION_BLOCKED) {
                Text(
                    text = stringResource(R.string.automatic_verification_blocked_message),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(
                    onClick = onOpenBrowser,
                    enabled = manga.siteUrl != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.open_site_in_browser))
                }
            }
            Button(
                onClick = onRetry,
                enabled = retryEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isRetrying) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(8.dp))
                }
                Text(
                    stringResource(
                        if (isRetrying) {
                            R.string.site_health_retrying
                        } else {
                            R.string.site_health_retry
                        },
                    ),
                )
            }
            if (manga.reason != SiteHealthReason.AUTOMATIC_VERIFICATION_BLOCKED) {
                OutlinedButton(
                    onClick = onConfigureSite,
                    enabled = manga.configurationUrl != null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.site_health_configure))
                }
            }
        }
    }
}

@Composable
private fun SiteHealthCenteredContent(
    contentPadding: PaddingValues,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        content = { content() },
    )
}

private fun SiteHealthReason.labelResource(): Int =
    when (this) {
        SiteHealthReason.AUTOMATIC_VERIFICATION_BLOCKED ->
            R.string.site_health_reason_verification_blocked
        SiteHealthReason.ACCESS_BLOCKED -> R.string.site_health_reason_access
        SiteHealthReason.RATE_LIMITED -> R.string.site_health_reason_rate_limited
        SiteHealthReason.SERVER_ERROR -> R.string.site_health_reason_server
        SiteHealthReason.PAGE_CHANGED -> R.string.site_health_reason_page_changed
        SiteHealthReason.UNKNOWN -> R.string.site_health_reason_unknown
    }

private fun formatSiteHealthDate(epochMillis: Long): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
        .withLocale(Locale.getDefault())
        .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
