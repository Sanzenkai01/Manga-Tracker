package com.sanzenkai.mangatracker.core.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sanzenkai.mangatracker.core.domain.model.AppThemeMode
import com.sanzenkai.mangatracker.core.domain.model.AutomaticBackupStatus
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.LibrarySortOrder
import com.sanzenkai.mangatracker.core.domain.model.MonitoringInterval
import com.sanzenkai.mangatracker.core.domain.model.QuietHours
import com.sanzenkai.mangatracker.core.domain.repository.AutomaticBackupPreferencesRepository
import com.sanzenkai.mangatracker.core.domain.repository.LibraryPreferencesRepository
import com.sanzenkai.mangatracker.core.domain.repository.SiteProblemNotificationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.preferencesDataStore by preferencesDataStore(name = "manga_tracker_preferences")

class DataStoreLibraryPreferencesRepository(
    context: Context,
) : LibraryPreferencesRepository, AutomaticBackupPreferencesRepository {
    private val dataStore = context.applicationContext.preferencesDataStore

    override fun observeLayout(): Flow<LibraryLayout> =
        dataStore.data.map { preferences ->
            if (preferences[GRID_LAYOUT_KEY] == true) {
                LibraryLayout.GRID
            } else {
                LibraryLayout.LIST
            }
        }

    override suspend fun setLayout(layout: LibraryLayout) {
        dataStore.edit { preferences ->
            preferences[GRID_LAYOUT_KEY] = layout == LibraryLayout.GRID
        }
    }

    override fun observeSecretAreaLayout(): Flow<LibraryLayout> =
        dataStore.data.map { preferences ->
            if (preferences[SECRET_AREA_GRID_LAYOUT_KEY] == true) {
                LibraryLayout.GRID
            } else {
                LibraryLayout.LIST
            }
        }

    override suspend fun setSecretAreaLayout(layout: LibraryLayout) {
        dataStore.edit { preferences ->
            preferences[SECRET_AREA_GRID_LAYOUT_KEY] = layout == LibraryLayout.GRID
        }
    }

    override fun observeSortOrder(): Flow<LibrarySortOrder> =
        dataStore.data.map { preferences ->
            preferences[LIBRARY_SORT_ORDER_KEY]
                ?.let { storedOrder ->
                    LibrarySortOrder.values().firstOrNull { it.name == storedOrder }
                }
                ?: LibrarySortOrder.TITLE
        }

    override suspend fun setSortOrder(sortOrder: LibrarySortOrder) {
        dataStore.edit { preferences ->
            preferences[LIBRARY_SORT_ORDER_KEY] = sortOrder.name
        }
    }

    override fun observeThemeMode(): Flow<AppThemeMode> =
        dataStore.data.map { preferences ->
            preferences[THEME_MODE_KEY]
                ?.let { storedMode ->
                    AppThemeMode.values().firstOrNull { it.name == storedMode }
                }
                ?: AppThemeMode.SYSTEM
        }

    override suspend fun setThemeMode(themeMode: AppThemeMode) {
        dataStore.edit { preferences ->
            preferences[THEME_MODE_KEY] = themeMode.name
        }
    }

    override fun observeMonitoringInterval(): Flow<MonitoringInterval> =
        dataStore.data.map { preferences ->
            MonitoringInterval.fromHours(
                preferences[MONITORING_INTERVAL_HOURS_KEY]?.toLong()
                    ?: MonitoringInterval.DEFAULT.hours,
            )
        }

    override suspend fun setMonitoringInterval(interval: MonitoringInterval) {
        dataStore.edit { preferences ->
            preferences[MONITORING_INTERVAL_HOURS_KEY] = interval.hours.toInt()
        }
    }

    override fun observeUnmeteredOnly(): Flow<Boolean> =
        dataStore.data.map { preferences ->
            preferences[UNMETERED_ONLY_KEY] ?: false
        }

    override suspend fun setUnmeteredOnly(isEnabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[UNMETERED_ONLY_KEY] = isEnabled
        }
    }

    override fun observeQuietHours(): Flow<QuietHours> =
        dataStore.data.map { preferences ->
            val start = preferences[QUIET_HOURS_START_MINUTE_KEY]
                ?.takeIf { it in 0 until QuietHours.MINUTES_PER_DAY }
                ?: QuietHours.DEFAULT_START_MINUTE
            val end = preferences[QUIET_HOURS_END_MINUTE_KEY]
                ?.takeIf { it in 0 until QuietHours.MINUTES_PER_DAY }
                ?: QuietHours.DEFAULT_END_MINUTE
            QuietHours(
                isEnabled = preferences[QUIET_HOURS_ENABLED_KEY] ?: false,
                startMinuteOfDay = start,
                endMinuteOfDay = end,
            )
        }

    override suspend fun setQuietHours(quietHours: QuietHours) {
        dataStore.edit { preferences ->
            preferences[QUIET_HOURS_ENABLED_KEY] = quietHours.isEnabled
            preferences[QUIET_HOURS_START_MINUTE_KEY] = quietHours.startMinuteOfDay
            preferences[QUIET_HOURS_END_MINUTE_KEY] = quietHours.endMinuteOfDay
        }
    }

    override suspend fun hasCompletedPausedOrCompletedMonitoringReactivation(): Boolean =
        dataStore.data.first()[PAUSED_COMPLETED_MONITORING_REACTIVATION_KEY] ?: false

    override suspend fun markPausedOrCompletedMonitoringReactivationComplete() {
        dataStore.edit { preferences ->
            preferences[PAUSED_COMPLETED_MONITORING_REACTIVATION_KEY] = true
        }
    }

    override fun observeAutomaticBackupStatus(): Flow<AutomaticBackupStatus> =
        dataStore.data.map { preferences ->
            AutomaticBackupStatus(
                folderUri = preferences[AUTOMATIC_BACKUP_FOLDER_URI_KEY],
                lastSuccessfulBackupAtEpochMillis =
                    preferences[AUTOMATIC_BACKUP_LAST_SUCCESS_EPOCH_MILLIS_KEY],
                lastAttemptFailed = preferences[AUTOMATIC_BACKUP_LAST_ATTEMPT_FAILED_KEY] ?: false,
            )
        }

    override suspend fun setAutomaticBackupFolder(uri: String) {
        dataStore.edit { preferences ->
            preferences[AUTOMATIC_BACKUP_FOLDER_URI_KEY] = uri
        }
    }

    override suspend fun recordAutomaticBackupSuccess(atEpochMillis: Long) {
        dataStore.edit { preferences ->
            preferences[AUTOMATIC_BACKUP_LAST_SUCCESS_EPOCH_MILLIS_KEY] = atEpochMillis
            preferences[AUTOMATIC_BACKUP_LAST_ATTEMPT_FAILED_KEY] = false
        }
    }

    override suspend fun recordAutomaticBackupFailure() {
        dataStore.edit { preferences ->
            preferences[AUTOMATIC_BACKUP_LAST_ATTEMPT_FAILED_KEY] = true
        }
    }

    private companion object {
        val GRID_LAYOUT_KEY = booleanPreferencesKey("library_grid_layout")
        val SECRET_AREA_GRID_LAYOUT_KEY = booleanPreferencesKey("secret_area_grid_layout")
        val LIBRARY_SORT_ORDER_KEY = stringPreferencesKey("library_sort_order")
        val THEME_MODE_KEY = stringPreferencesKey("app_theme_mode")
        val MONITORING_INTERVAL_HOURS_KEY = intPreferencesKey("monitoring_interval_hours")
        val UNMETERED_ONLY_KEY = booleanPreferencesKey("monitoring_unmetered_only")
        val QUIET_HOURS_ENABLED_KEY = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_HOURS_START_MINUTE_KEY = intPreferencesKey("quiet_hours_start_minute")
        val QUIET_HOURS_END_MINUTE_KEY = intPreferencesKey("quiet_hours_end_minute")
        val PAUSED_COMPLETED_MONITORING_REACTIVATION_KEY =
            booleanPreferencesKey("paused_completed_monitoring_reactivation_complete")
        val AUTOMATIC_BACKUP_FOLDER_URI_KEY = stringPreferencesKey("automatic_backup_folder_uri")
        val AUTOMATIC_BACKUP_LAST_SUCCESS_EPOCH_MILLIS_KEY =
            androidx.datastore.preferences.core.longPreferencesKey(
                "automatic_backup_last_success_epoch_millis",
            )
        val AUTOMATIC_BACKUP_LAST_ATTEMPT_FAILED_KEY =
            booleanPreferencesKey("automatic_backup_last_attempt_failed")
    }
}

class DataStoreSiteProblemNotificationRepository(
    context: Context,
) : SiteProblemNotificationRepository {
    private val dataStore = context.applicationContext.preferencesDataStore

    override suspend fun claimEpisodeNotification(mangaId: String, episodeId: String): Boolean {
        var claimed = false
        dataStore.edit { preferences ->
            val key = stringPreferencesKey("monitoring_problem_episode:$mangaId")
            if (preferences[key] != episodeId) {
                preferences[key] = episodeId
                claimed = true
            }
        }
        return claimed
    }

    override suspend fun enqueuePendingEpisodeNotification(mangaId: String, episodeId: String) {
        dataStore.edit { preferences ->
            preferences[pendingEpisodeKey(mangaId)] = episodeId
        }
    }

    override suspend fun pendingEpisodeNotifications(): Map<String, String> =
        dataStore.data.first().asMap().mapNotNull { (key, value) ->
            if (key.name.startsWith(PENDING_EPISODE_PREFIX)) {
                (value as? String)?.let { episodeId ->
                    key.name.removePrefix(PENDING_EPISODE_PREFIX) to episodeId
                }
            } else {
                null
            }
        }.toMap()

    override suspend fun removePendingEpisodeNotification(mangaId: String) {
        dataStore.edit { preferences ->
            preferences.remove(pendingEpisodeKey(mangaId))
        }
    }

    override suspend fun releaseEpisodeNotificationClaim(mangaId: String, episodeId: String) {
        dataStore.edit { preferences ->
            val key = stringPreferencesKey("monitoring_problem_episode:$mangaId")
            if (preferences[key] == episodeId) preferences.remove(key)
        }
    }

    private fun pendingEpisodeKey(mangaId: String) =
        stringPreferencesKey("$PENDING_EPISODE_PREFIX$mangaId")

    private companion object {
        const val PENDING_EPISODE_PREFIX = "monitoring_problem_pending:"
    }
}
