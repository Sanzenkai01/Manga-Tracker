package com.sanzenkai.mangatracker

import android.os.Bundle
import android.provider.Settings
import android.content.Intent
import android.content.ActivityNotFoundException
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import android.util.Log
import java.io.IOException
import android.widget.Toast
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.sanzenkai.mangatracker.navigation.MangaTrackerNavigation
import com.sanzenkai.mangatracker.ui.opening.OpeningAnimation
import com.sanzenkai.mangatracker.ui.opening.shouldShowOpeningAnimation
import com.sanzenkai.mangatracker.ui.settings.SettingsViewModel
import com.sanzenkai.mangatracker.ui.theme.MangaTrackerTheme
import com.sanzenkai.mangatracker.update.AppUpdateInstaller
import com.sanzenkai.mangatracker.update.AppUpdateInstallResult

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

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
            LaunchedEffect(settingsState.value.appUpdateDownloadedFile) {
                settingsState.value.appUpdateDownloadedFile?.let { apk ->
                    try {
                        when (AppUpdateInstaller.install(applicationContext, apk)) {
                            AppUpdateInstallResult.INSTALL_REQUESTED -> Unit
                            AppUpdateInstallResult.UNKNOWN_SOURCES_SETTINGS_OPENED ->
                                Toast.makeText(
                                    this@MainActivity,
                                    R.string.app_update_unknown_sources_permission,
                                    Toast.LENGTH_LONG,
                                ).show()
                        }
                    } catch (error: ActivityNotFoundException) {
                        Log.w(TAG, "Could not open the Android update installer.", error)
                        Toast.makeText(
                            this@MainActivity,
                            R.string.app_update_install_error,
                            Toast.LENGTH_LONG,
                        ).show()
                    } catch (_: IOException) {
                        Log.w(TAG, "Could not open the Android update installer.")
                        Toast.makeText(
                            this@MainActivity,
                            R.string.app_update_install_error,
                            Toast.LENGTH_LONG,
                        ).show()
                    } catch (_: SecurityException) {
                        Log.w(TAG, "Could not open the Android update installer.")
                        Toast.makeText(
                            this@MainActivity,
                            R.string.app_update_install_error,
                            Toast.LENGTH_LONG,
                        ).show()
                    } catch (_: IllegalStateException) {
                        Log.w(TAG, "Could not open the Android update installer.")
                        Toast.makeText(
                            this@MainActivity,
                            R.string.app_update_install_error,
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            }
            MangaTrackerTheme(themeMode = settingsState.value.themeMode) {
                var openingAnimationState by rememberSaveable {
                    mutableIntStateOf(
                        if (showOpeningAnimation) OPENING_NOT_STARTED else OPENING_FINISHED,
                    )
                }
                Box(Modifier.fillMaxSize()) {
                    MangaTrackerNavigation(container, settingsViewModel)
                    if (openingAnimationState != OPENING_FINISHED) {
                        OpeningAnimation(
                            skipEntrance = openingAnimationState == OPENING_RUNNING,
                            checkingUpdates = openingAnimationState != OPENING_FINISHED ||
                                settingsState.value.isAppUpdateChecking ||
                                settingsState.value.isAppUpdateDownloading,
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

    private companion object {
        const val TAG = "MangaTrackerUpdate"
        const val OPENING_NOT_STARTED = 0
        const val OPENING_RUNNING = 1
        const val OPENING_FINISHED = 2
    }
}
