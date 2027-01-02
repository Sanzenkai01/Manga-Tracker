package com.sanzenkai.mangatracker.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.LibrarySortOrder
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.ui.labelResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    notificationsAvailable: Boolean,
    onDiscoverSites: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSiteHealth: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onLayoutChanged: (LibraryLayout) -> Unit,
    onReadFilterChanged: (LibraryReadFilter) -> Unit,
    onStatusFilterChanged: (LibraryStatusFilter) -> Unit = {},
    onFavoriteFilterChanged: (Boolean) -> Unit = {},
    onRatingFilterChanged: (LibraryRatingFilter) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onSearchQueryChanged: (String) -> Unit,
    onSortOrderChanged: (LibrarySortOrder) -> Unit,
    onRefreshSummaryDismissed: () -> Unit,
    onRefreshAll: () -> Unit,
    onMangaClick: (String) -> Unit,
    onMangaLongPress: (String) -> Unit,
    onMangaSelectionToggle: (String) -> Unit,
    onClearSelection: () -> Unit,
    onMarkSelectedAsRead: () -> Unit,
    onMarkSelectedAsUnread: () -> Unit,
    onUpdateSelectedStatus: (MangaStatus) -> Unit = {},
    onFavoriteSelected: () -> Unit = {},
    onRemoveSelected: () -> Unit,
    onOpenNovelties: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onMonitoringReactivationSummaryDismissed: () -> Unit = {},
    onOpenSecretArea: () -> Unit = {},
) {
    var showRemoveConfirmation by rememberSaveable { mutableStateOf(false) }
    var isFilterSheetExpanded by rememberSaveable { mutableStateOf(false) }
    var isSelectionStatusMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var isOverflowMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var isSearchExpanded by rememberSaveable {
        mutableStateOf(state.searchQuery.isNotEmpty())
    }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }
    val snackbarHostState = remember { SnackbarHostState() }
    val readFilterLabel = stringResource(
        when (state.readFilter) {
            LibraryReadFilter.ALL -> R.string.library_filter_all
            LibraryReadFilter.READ -> R.string.library_filter_read
            LibraryReadFilter.UNREAD -> R.string.library_filter_unread
        },
    )
    val statusFilterLabel = stringResource(state.statusFilter.labelResource())
    val favoriteFilterLabel =
        if (state.favoriteOnly) stringResource(R.string.library_filter_favorites) else null
    val ratingFilterLabel = if (state.ratingFilter == LibraryRatingFilter.UNRATED) {
        stringResource(R.string.library_filter_unrated)
    } else {
        null
    }
    val sortOrderLabel = stringResource(state.sortOrder.labelResource())
    val filterSummary = listOfNotNull(
        readFilterLabel,
        statusFilterLabel,
        favoriteFilterLabel,
        ratingFilterLabel,
        sortOrderLabel,
    ).joinToString(" · ")
    val refreshSummaryMessage = state.refreshSummary?.let { summary ->
        stringResource(
            R.string.library_refresh_summary,
            summary.updatedCount,
            summary.failedCount,
        )
    }

    LaunchedEffect(refreshSummaryMessage) {
        val message = refreshSummaryMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = message,
            duration = SnackbarDuration.Short,
        )
        onRefreshSummaryDismissed()
    }

    val monitoringReactivatedCount = state.monitoringReactivatedCount
    val monitoringReactivationMessage = monitoringReactivatedCount?.let { count ->
        pluralStringResource(
            R.plurals.library_monitoring_reactivated,
            count,
            count,
        )
    }
    LaunchedEffect(monitoringReactivationMessage) {
        val message = monitoringReactivationMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
        onMonitoringReactivationSummaryDismissed()
    }

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) searchFocusRequester.requestFocus()
    }

    fun closeSearch() {
        isSearchExpanded = false
        onSearchQueryChanged("")
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    BackHandler(enabled = isSearchExpanded) {
        closeSearch()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    if (state.isSelectionMode) {
                        Text(
                            pluralStringResource(
                                R.plurals.library_selection_count,
                                state.selectedMangaIds.size,
                                state.selectedMangaIds.size,
                            ),
                        )
                    } else {
                        Text(
                            stringResource(R.string.library_title),
                            modifier = if (state.isSelectionMode) {
                                Modifier
                            } else {
                                Modifier.combinedClickable(
                                    onClick = {},
                                    onLongClick = onOpenSecretArea,
                                )
                            },
                        )
                    }
                },
                actions = {
                    if (state.isSelectionMode) {
                        TextButton(
                            onClick = onClearSelection,
                            enabled = !state.isActionInProgress,
                        ) {
                            Text(stringResource(R.string.library_cancel_selection))
                        }
                    } else {
                        if (!state.isLoading && state.error == null && state.mangas.isNotEmpty()) {
                            IconButton(onClick = { isSearchExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = stringResource(R.string.library_search_action),
                                )
                            }
                        }
                        if (state.mangas.any(MangaSummary::monitoringEnabled)) {
                            IconButton(
                                onClick = onRefreshAll,
                                enabled = !state.isRefreshing && !state.isActionInProgress,
                            ) {
                                if (state.isRefreshing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = stringResource(R.string.library_refresh_all),
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onDiscoverSites) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.site_discovery_action),
                            )
                        }
                        Box {
                            IconButton(onClick = { isOverflowMenuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = stringResource(R.string.library_more_actions),
                                )
                            }
                            DropdownMenu(
                                expanded = isOverflowMenuExpanded,
                                onDismissRequest = { isOverflowMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.release_calendar_title)) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.CalendarMonth,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        isOverflowMenuExpanded = false
                                        onOpenCalendar()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.novelties_title)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.NewReleases,
                                            contentDescription = null,
                                            modifier = Modifier.testTag("library_novelties_menu_icon"),
                                        )
                                    },
                                    onClick = {
                                        isOverflowMenuExpanded = false
                                        onOpenNovelties()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.site_health_title)) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.WarningAmber,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        isOverflowMenuExpanded = false
                                        onOpenSiteHealth()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.settings_action)) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Settings, contentDescription = null)
                                    },
                                    onClick = {
                                        isOverflowMenuExpanded = false
                                        onOpenSettings()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.secret_area_title)) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Lock, contentDescription = null)
                                    },
                                    onClick = {
                                        isOverflowMenuExpanded = false
                                        onOpenSecretArea()
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(stringResource(R.string.settings_open_notification_settings))
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.NotificationsActive,
                                            contentDescription = null,
                                            modifier = Modifier.testTag(
                                                "library_notification_settings_menu_icon",
                                            ),
                                        )
                                    },
                                    onClick = {
                                        isOverflowMenuExpanded = false
                                        onOpenNotificationSettings()
                                    },
                                )
                                val isList = state.layout == LibraryLayout.LIST
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (isList) {
                                                    R.string.library_layout_switch_to_grid
                                                } else {
                                                    R.string.library_layout_switch_to_list
                                                },
                                            ),
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isList) {
                                                Icons.Filled.GridView
                                            } else {
                                                Icons.AutoMirrored.Filled.ViewList
                                            },
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        isOverflowMenuExpanded = false
                                        onLayoutChanged(
                                            if (isList) LibraryLayout.GRID else LibraryLayout.LIST,
                                        )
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
            state.isLoading -> CenteredContent(contentPadding) {
                CircularProgressIndicator()
            }

            state.error != null -> CenteredContent(contentPadding) {
                Text(
                    text = state.error,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            state.mangas.isEmpty() -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.library_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.library_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onDiscoverSites) {
                    Text(stringResource(R.string.site_discovery_action))
                }
            }

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
            ) {
                NotificationPermissionBanner(
                    hasMonitoredManga = state.hasMonitoredManga,
                    notificationsAvailable = notificationsAvailable,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                )
                val visibleMangas = state.visibleMangas
                if (state.isSelectionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        TextButton(
                            onClick = onMarkSelectedAsRead,
                            enabled = !state.isActionInProgress,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(Icons.Filled.DoneAll, contentDescription = null)
                                Text(stringResource(R.string.library_mark_selected_read))
                            }
                        }
                        TextButton(
                            onClick = onMarkSelectedAsUnread,
                            enabled = !state.isActionInProgress,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(Icons.Filled.RemoveDone, contentDescription = null)
                                Text(stringResource(R.string.library_mark_selected_unread))
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            TextButton(
                                onClick = { isSelectionStatusMenuExpanded = true },
                                enabled = !state.isActionInProgress,
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(Icons.Filled.Flag, contentDescription = null)
                                    Text(stringResource(R.string.library_status_selected))
                                }
                            }
                            DropdownMenu(
                                expanded = isSelectionStatusMenuExpanded,
                                onDismissRequest = { isSelectionStatusMenuExpanded = false },
                            ) {
                                MangaStatus.values().forEach { status ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(stringResource(status.labelResource()))
                                        },
                                        onClick = {
                                            isSelectionStatusMenuExpanded = false
                                            onUpdateSelectedStatus(status)
                                        },
                                    )
                                }
                            }
                        }
                        TextButton(
                            onClick = onFavoriteSelected,
                            enabled = !state.isActionInProgress,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(Icons.Filled.Favorite, contentDescription = null)
                                Text(stringResource(R.string.library_favorite_selected))
                            }
                        }
                        TextButton(
                            onClick = { showRemoveConfirmation = true },
                            enabled = !state.isActionInProgress,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null)
                                Text(stringResource(R.string.library_remove_selected))
                            }
                        }
                    }
                } else {
                    if (isSearchExpanded) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchQueryChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            label = { Text(stringResource(R.string.library_search_label)) },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        if (state.searchQuery.isNotEmpty()) {
                                            onSearchQueryChanged("")
                                        } else {
                                            closeSearch()
                                        }
                                    },
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(
                                            R.string.library_search_close,
                                        ),
                                    )
                                }
                            },
                            singleLine = true,
                        )
                    }
                    OutlinedButton(
                        onClick = { isFilterSheetExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Filled.FilterList, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = filterSummary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
                state.actionError?.let { message ->
                    Text(
                        text = message,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                state.refreshError?.let { message ->
                    Text(
                        text = message,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (visibleMangas.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(
                                if (state.searchQuery.isNotBlank()) {
                                    R.string.library_search_no_results
                                } else if (state.readFilter == LibraryReadFilter.READ) {
                                    R.string.library_filter_empty_read
                                } else {
                                    R.string.library_filter_empty_unread
                                },
                            ),
                            modifier = Modifier.padding(24.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                } else {
                    PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = {
                            if (!state.isSelectionMode && !state.isActionInProgress) {
                                onRefreshAll()
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (state.layout == LibraryLayout.LIST) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(visibleMangas, key = MangaSummary::id) { manga ->
                                    MangaRow(
                                        manga = manga,
                                        selectionMode = state.isSelectionMode,
                                        isSelected = manga.id in state.selectedMangaIds,
                                        onClick = { onMangaClick(manga.id) },
                                        onLongPress = { onMangaLongPress(manga.id) },
                                        onSelectionToggle = { onMangaSelectionToggle(manga.id) },
                                    )
                                }
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 88.dp),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(visibleMangas, key = MangaSummary::id) { manga ->
                                    MangaTile(
                                        manga = manga,
                                        selectionMode = state.isSelectionMode,
                                        isSelected = manga.id in state.selectedMangaIds,
                                        onClick = { onMangaClick(manga.id) },
                                        onLongPress = { onMangaLongPress(manga.id) },
                                        onSelectionToggle = { onMangaSelectionToggle(manga.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isFilterSheetExpanded) {
        ModalBottomSheet(
            onDismissRequest = { isFilterSheetExpanded = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.library_filter_sheet_reading),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LibraryReadFilter.values().forEach { filter ->
                        FilterChip(
                            selected = state.readFilter == filter,
                            onClick = { onReadFilterChanged(filter) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            label = {
                                Text(
                                    stringResource(
                                        when (filter) {
                                            LibraryReadFilter.ALL -> R.string.library_filter_all
                                            LibraryReadFilter.READ -> R.string.library_filter_read
                                            LibraryReadFilter.UNREAD -> R.string.library_filter_unread
                                        },
                                    ),
                                )
                            },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.library_filter_sheet_status),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LibraryStatusFilter.values().forEach { filter ->
                        FilterChip(
                            selected = state.statusFilter == filter,
                            onClick = { onStatusFilterChanged(filter) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            label = { Text(stringResource(filter.labelResource())) },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.library_filter_sheet_favorites),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                FilterChip(
                    selected = state.favoriteOnly,
                    onClick = { onFavoriteFilterChanged(!state.favoriteOnly) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    label = { Text(stringResource(R.string.library_filter_favorites_option)) },
                )
                Text(
                    text = stringResource(R.string.library_filter_sheet_rating),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LibraryRatingFilter.values().forEach { filter ->
                        FilterChip(
                            selected = state.ratingFilter == filter,
                            onClick = { onRatingFilterChanged(filter) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            label = {
                                Text(
                                    stringResource(
                                        when (filter) {
                                            LibraryRatingFilter.ALL ->
                                                R.string.library_filter_all
                                            LibraryRatingFilter.UNRATED ->
                                                R.string.library_filter_unrated
                                        },
                                    ),
                                )
                            },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.library_filter_sheet_sort),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LibrarySortOrder.values().forEach { sortOrder ->
                        FilterChip(
                            selected = state.sortOrder == sortOrder,
                            onClick = { onSortOrderChanged(sortOrder) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            label = { Text(stringResource(sortOrder.labelResource())) },
                        )
                    }
                }
                TextButton(
                    onClick = {
                        onClearFilters()
                        isFilterSheetExpanded = false
                    },
                ) {
                    Text(stringResource(R.string.library_filter_clear))
                }
            }
        }
    }

    if (showRemoveConfirmation) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirmation = false },
            title = { Text(stringResource(R.string.library_remove_confirm_title)) },
            text = {
                Text(
                    pluralStringResource(
                        R.plurals.library_remove_confirm_message,
                        state.selectedMangaIds.size,
                        state.selectedMangaIds.size,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveConfirmation = false
                        onRemoveSelected()
                    },
                    enabled = !state.isActionInProgress,
                ) {
                    Text(stringResource(R.string.library_remove_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirmation = false }) {
                    Text(stringResource(R.string.library_remove_cancel_action))
                }
            },
        )
    }
}

@Composable
private fun CenteredContent(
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

private fun LibrarySortOrder.labelResource(): Int =
    when (this) {
        LibrarySortOrder.RECENT_UPDATE -> R.string.library_sort_recent
        LibrarySortOrder.UNREAD_COUNT -> R.string.library_sort_unread
    LibrarySortOrder.RATING -> R.string.library_sort_rating
        LibrarySortOrder.TITLE -> R.string.library_sort_title
}
