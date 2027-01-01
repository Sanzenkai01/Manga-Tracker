package com.sanzenkai.mangatracker

import android.os.Bundle
import android.provider.Settings
import android.content.Intent
import android.content.ActivityNotFoundException
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import java.io.File
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.sanzenkai.mangatracker.navigation.MangaTrackerNavigation
import com.sanzenkai.mangatracker.ui.opening.OpeningAnimation
import com.sanzenkai.mangatracker.ui.opening.shouldShowOpeningAnimation
import com.sanzenkai.mangatracker.ui.settings.SettingsViewModel
import com.sanzenkai.mangatracker.ui.theme.MangaTrackerTheme
import com.sanzenkai.mangatracker.ui.sharing.SharedMangaUrlExtractor
import com.sanzenkai.mangatracker.update.AppUpdateInstaller
import com.sanzenkai.mangatracker.update.AppUpdateInstallResult
import com.sanzenkai.mangatracker.widget.UnreadMangaWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : FragmentActivity() {
    private val sharedUrl = MutableStateFlow<String?>(null)
    private val widgetMangaId = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShareIntent(intent)
        handleWidgetIntent(intent)

        val showOpeningAnimation = shouldShowOpeningAnimation(
            isNewActivityInstance = savedInstanceState == null,
            isLauncherLaunch = intent.action == Intent.ACTION_MAIN &&
                intent.hasCategory(Intent.CATEGORY_LAUNCHER),
            animationsEnabled = Settings.Global.getFloat(
                contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) != 0f,
        )

        setContent {
            val container = (application as MangaTrackerApplication).container
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = container.settingsViewModelFactory,
            )
            val settingsState = settingsViewModel.uiState.collectAsStateWithLifecycle()
            val updateState = settingsState.value
            MangaTrackerTheme(themeMode = settingsState.value.themeMode) {
                var openingAnimationState by rememberSaveable {
                    mutableIntStateOf(
                        if (showOpeningAnimation) OPENING_NOT_STARTED else OPENING_FINISHED,
                    )
                }
                Box(Modifier.fillMaxSize()) {
                    MangaTrackerNavigation(
                        container = container,
                        settingsViewModel = settingsViewModel,
                        onInstallAppUpdate = ::installAppUpdate,
                        sharedUrlUpdates = sharedUrl,
                        onSharedUrlConsumed = { url ->
                            if (sharedUrl.value == url) sharedUrl.value = null
                        },
                        widgetMangaIdUpdates = widgetMangaId,
                        onWidgetMangaIdConsumed = { mangaId ->
                            if (widgetMangaId.value == mangaId) widgetMangaId.value = null
                        },
                    )
                    if (openingAnimationState != OPENING_FINISHED ||
                        updateState.shouldShowStartupAppUpdateFlow
                    ) {
                        OpeningAnimation(
                            skipEntrance = openingAnimationState == OPENING_RUNNING ||
                                !showOpeningAnimation,
                            animateIcon = showOpeningAnimation,
                            checkingUpdates = updateState.isAppUpdateChecking,
                            update = updateState.appUpdate.takeIf {
                                updateState.shouldShowStartupAppUpdateFlow
                            },
                            isDownloadingUpdate = updateState.isAppUpdateDownloading,
                            downloadProgress = updateState.appUpdateDownloadProgress,
                            downloadedFile = updateState.appUpdateDownloadedFile.takeIf {
                                updateState.shouldShowStartupAppUpdateFlow
                            },
                            updateMessage = updateState.appUpdateMessage,
                            isUpdateError = updateState.isAppUpdateError,
                            shouldHoldForUpdate =
                                updateState.shouldShowStartupAppUpdateFlow,
                            onDownloadUpdate = {
                                updateState.appUpdate?.let(
                                    settingsViewModel::downloadAppUpdate,
                                )
                            },
                            onDismissUpdate = settingsViewModel::dismissAppUpdatePrompt,
                            onInstallUpdate = ::installAppUpdate,
                            onStarted = {
                                if (openingAnimationState == OPENING_NOT_STARTED) {
                                    openingAnimationState = OPENING_RUNNING
                                }
                            },
                            onFinished = { openingAnimationState = OPENING_FINISHED },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
        handleWidgetIntent(intent)
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            (application as? MangaTrackerApplication)?.container?.secretAreaSecurity?.lock()
        }
        super.onStop()
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND ||
            intent.type?.substringBefore(';') != "text/plain"
        ) {
            return
        }
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        val url = SharedMangaUrlExtractor.extract(text)
        if (url == null) {
            Toast.makeText(this, R.string.site_shared_link_invalid, Toast.LENGTH_LONG).show()
        } else {
            sharedUrl.value = url
        }
    }

    private fun handleWidgetIntent(intent: Intent?) {
        if (intent?.action != UnreadMangaWidgetProvider.ACTION_OPEN_MANGA) return
        intent.getStringExtra(UnreadMangaWidgetProvider.EXTRA_MANGA_ID)
            ?.takeIf(String::isNotBlank)
            ?.let { widgetMangaId.value = it }
    }

    private fun installAppUpdate(apkFile: File) {
        try {
            when (AppUpdateInstaller.install(this, apkFile)) {
                AppUpdateInstallResult.INSTALL_REQUESTED -> Unit
                AppUpdateInstallResult.UNKNOWN_SOURCES_SETTINGS_OPENED ->
                    Toast.makeText(
                        this,
                        R.string.app_update_unknown_sources_permission,
                        Toast.LENGTH_LONG,
                    ).show()
            }
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "Could not open the Android update installer.", error)
            showUpdateInstallError()
        } catch (error: IOException) {
            Log.w(TAG, "Could not open the Android update installer.", error)
            showUpdateInstallError()
        } catch (error: SecurityException) {
            Log.w(TAG, "Could not open the Android update installer.", error)
            showUpdateInstallError()
        } catch (error: IllegalStateException) {
            Log.w(TAG, "Could not open the Android update installer.", error)
            showUpdateInstallError()
        }
    }

    private fun showUpdateInstallError() {
        Toast.makeText(
            this,
            R.string.app_update_install_error,
            Toast.LENGTH_LONG,
        ).show()
    }

    private companion object {
        const val TAG = "MangaTrackerUpdate"
        const val OPENING_NOT_STARTED = 0
        const val OPENING_RUNNING = 1
        const val OPENING_FINISHED = 2
    }
}
