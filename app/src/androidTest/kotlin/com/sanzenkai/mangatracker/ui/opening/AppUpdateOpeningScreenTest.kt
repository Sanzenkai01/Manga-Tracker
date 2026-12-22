package com.sanzenkai.mangatracker.ui.opening

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sanzenkai.mangatracker.update.AppUpdate
import com.sanzenkai.mangatracker.update.AppUpdateDownloadProgress
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppUpdateOpeningScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun startupOfferActionsStayOnTheUpdateScreen() {
        var downloadRequested = false
        var promptDismissed = false

        composeRule.setContent {
            MaterialTheme {
                OpeningAnimation(
                    skipEntrance = true,
                    animateIcon = false,
                    checkingUpdates = false,
                    update = testUpdate(),
                    isDownloadingUpdate = false,
                    downloadProgress = AppUpdateDownloadProgress(0L, 0L, 0L),
                    downloadedFile = null,
                    updateMessage = null,
                    isUpdateError = false,
                    shouldHoldForUpdate = true,
                    onDownloadUpdate = { downloadRequested = true },
                    onDismissUpdate = { promptDismissed = true },
                    onInstallUpdate = {},
                    onStarted = {},
                    onFinished = {},
                )
            }
        }

        composeRule.onNodeWithText("Version 0.3.0 is available").assertIsDisplayed()
        composeRule.onNodeWithText("Download update").performClick()
        composeRule.runOnIdle { assertTrue(downloadRequested) }

        composeRule.onNodeWithText("Later").performClick()
        composeRule.runOnIdle { assertTrue(promptDismissed) }
    }

    @Test
    fun downloadScreenShowsPercentageAndSpeed() {
        composeRule.setContent {
            MaterialTheme {
                OpeningAnimation(
                    skipEntrance = true,
                    animateIcon = false,
                    checkingUpdates = false,
                    update = testUpdate(),
                    isDownloadingUpdate = true,
                    downloadProgress = AppUpdateDownloadProgress(
                        downloadedBytes = 512L * 1024L,
                        totalBytes = 1024L * 1024L,
                        speedBytesPerSecond = 128L * 1024L,
                    ),
                    downloadedFile = null,
                    updateMessage = null,
                    isUpdateError = false,
                    shouldHoldForUpdate = true,
                    onDownloadUpdate = {},
                    onDismissUpdate = {},
                    onInstallUpdate = {},
                    onStarted = {},
                    onFinished = {},
                )
            }
        }

        composeRule.onNodeWithText("50% downloaded").assertIsDisplayed()
        composeRule.onAllNodesWithText("Speed:", substring = true).assertCountEquals(1)
    }

    @Test
    fun completedDownloadRequiresAnExplicitInstallAction() {
        var installedFile: File? = null
        val apkFile = File("manga-tracker.apk")

        composeRule.setContent {
            MaterialTheme {
                OpeningAnimation(
                    skipEntrance = true,
                    animateIcon = false,
                    checkingUpdates = false,
                    update = testUpdate(),
                    isDownloadingUpdate = false,
                    downloadProgress = AppUpdateDownloadProgress(100L, 100L, 100L),
                    downloadedFile = apkFile,
                    updateMessage = null,
                    isUpdateError = false,
                    shouldHoldForUpdate = true,
                    onDownloadUpdate = {},
                    onDismissUpdate = {},
                    onInstallUpdate = { installedFile = it },
                    onStarted = {},
                    onFinished = {},
                )
            }
        }

        composeRule.onNodeWithText("Download complete.").assertIsDisplayed()
        composeRule.onNodeWithText("Install update").performClick()
        composeRule.runOnIdle { assertTrue(installedFile == apkFile) }
    }

    private fun testUpdate() = AppUpdate(
        versionName = "0.3.0",
        publishedAt = null,
        notes = "Update notes",
        apkUrl = "https://github.com/Sanzenkai01/Manga-Tracker/releases/download/v0.3.0/manga-tracker.apk",
        checksumUrl = "https://github.com/Sanzenkai01/Manga-Tracker/releases/download/v0.3.0/manga-tracker.apk.sha256",
    )
}
