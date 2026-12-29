package com.sanzenkai.mangatracker.ui.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.AppThemeMode
import com.sanzenkai.mangatracker.core.domain.model.MonitoringInterval
import com.sanzenkai.mangatracker.core.domain.model.QuietHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenVisualTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun themeAndIntervalShowCurrentValuesAndOpenChoiceDialogs() {
        var selectedTheme: AppThemeMode? = null
        var selectedInterval: MonitoringInterval? = null
        composeRule.setContent {
            MaterialTheme {
                SettingsScreen(
                    state = SettingsUiState(
                        isLoading = false,
                        themeMode = AppThemeMode.SYSTEM,
                        monitoringInterval = MonitoringInterval.ONE_HOUR,
                    ),
                    notificationsEnabled = true,
                    onBack = {},
                    onThemeModeChanged = { selectedTheme = it },
                    onMonitoringIntervalChanged = { selectedInterval = it },
                    onUnmeteredOnlyChanged = {},
                    onQuietHoursChanged = {},
                    onEnableNotifications = {},
                    onOpenNotificationSettings = {},
                    onConfigureSite = {},
                    onChooseAutomaticBackupFolder = {},
                    onExportBackup = {},
                    onImportBackup = {},
                    onCheckAppUpdate = {},
                    onDownloadAppUpdate = {},
                    onInstallAppUpdate = {},
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithText(context.getString(R.string.settings_theme_title))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.settings_theme_system))
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_theme_light))
            .performClick()
        assertEquals(AppThemeMode.LIGHT, selectedTheme)

        composeRule.onNodeWithText(context.getString(R.string.settings_monitoring_interval_title))
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings_monitoring_interval_3h))
            .performClick()
        assertEquals(MonitoringInterval.THREE_HOURS, selectedInterval)
    }

    @Test
    fun settingsHaveNamedSectionsAndNotificationStatusIsVisible() {
        var configuredSite = false
        composeRule.setContent {
            MaterialTheme {
                SettingsScreen(
                    state = SettingsUiState(
                        isLoading = false,
                        appVersionName = "0.3.7",
                    ),
                    notificationsEnabled = false,
                    onBack = {},
                    onThemeModeChanged = {},
                    onMonitoringIntervalChanged = {},
                    onUnmeteredOnlyChanged = {},
                    onQuietHoursChanged = { _: QuietHours -> },
                    onEnableNotifications = {},
                    onOpenNotificationSettings = {},
                    onConfigureSite = { configuredSite = true },
                    onChooseAutomaticBackupFolder = {},
                    onExportBackup = {},
                    onImportBackup = {},
                    onCheckAppUpdate = {},
                    onDownloadAppUpdate = {},
                    onInstallAppUpdate = {},
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        listOf(
            R.string.settings_section_appearance,
            R.string.settings_section_searches,
            R.string.settings_section_notifications,
            R.string.settings_section_backup,
            R.string.settings_section_sites,
            R.string.settings_section_about,
        ).forEach { resourceId ->
            composeRule.onNodeWithText(context.getString(resourceId))
                .performScrollTo()
                .assertIsDisplayed()
        }
        composeRule.onNodeWithText(
            context.getString(R.string.settings_notifications_status_disabled),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.settings_configure_site))
            .performScrollTo()
            .performClick()
        assertEquals(true, configuredSite)

        composeRule.onNodeWithText(
            context.getString(R.string.settings_app_version, "0.3.7"),
        ).performScrollTo().assertIsDisplayed()
        assertDescriptionNotEllipsized(
            context.getString(R.string.settings_automatic_backup_description),
        )
    }

    private fun assertDescriptionNotEllipsized(text: String) {
        val node = composeRule.onNodeWithText(text).performScrollTo().fetchSemanticsNode()
        val layoutResults = mutableListOf<TextLayoutResult>()
        val getTextLayoutResult = node.config[SemanticsActions.GetTextLayoutResult]
        assertTrue(getTextLayoutResult.action?.invoke(layoutResults) == true)
        val layout = layoutResults.single()
        assertTrue(layout.lineCount <= 3)
        assertFalse((0 until layout.lineCount).any(layout::isLineEllipsized))
    }
}
