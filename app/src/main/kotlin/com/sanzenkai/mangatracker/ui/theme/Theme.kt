package com.sanzenkai.mangatracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.sanzenkai.mangatracker.core.domain.model.AppThemeMode

private val LightColors = lightColorScheme(
    primary = MangaPrimary,
    onPrimary = MangaOnPrimary,
    primaryContainer = MangaPrimaryContainer,
    onPrimaryContainer = MangaOnPrimaryContainer,
    secondary = MangaSecondary,
    onSecondary = MangaOnSecondary,
    secondaryContainer = MangaSecondaryContainer,
    onSecondaryContainer = MangaOnSecondaryContainer,
    tertiary = MangaTertiary,
    onTertiary = MangaOnTertiary,
    tertiaryContainer = MangaTertiaryContainer,
    onTertiaryContainer = MangaOnTertiaryContainer,
    error = MangaError,
    onError = MangaOnError,
    errorContainer = MangaErrorContainer,
    onErrorContainer = MangaOnErrorContainer,
    background = MangaBackground,
    onBackground = MangaOnBackground,
    surface = MangaSurface,
    onSurface = MangaOnSurface,
    surfaceVariant = MangaSurfaceVariant,
    onSurfaceVariant = MangaOnSurfaceVariant,
    outline = MangaOutline,
    outlineVariant = MangaOutlineVariant,
)

private val DarkColors = darkColorScheme(
    primary = MangaDarkPrimary,
    onPrimary = MangaDarkOnPrimary,
    primaryContainer = MangaDarkPrimaryContainer,
    onPrimaryContainer = MangaDarkOnPrimaryContainer,
    secondary = MangaDarkSecondary,
    onSecondary = MangaDarkOnSecondary,
    secondaryContainer = MangaDarkSecondaryContainer,
    onSecondaryContainer = MangaDarkOnSecondaryContainer,
    tertiary = MangaDarkTertiary,
    onTertiary = MangaDarkOnTertiary,
    tertiaryContainer = MangaDarkTertiaryContainer,
    onTertiaryContainer = MangaDarkOnTertiaryContainer,
    error = MangaDarkError,
    onError = MangaDarkOnError,
    errorContainer = MangaDarkErrorContainer,
    onErrorContainer = MangaDarkOnErrorContainer,
    background = MangaDarkBackground,
    onBackground = MangaDarkOnBackground,
    surface = MangaDarkSurface,
    onSurface = MangaDarkOnSurface,
    surfaceVariant = MangaDarkSurfaceVariant,
    onSurfaceVariant = MangaDarkOnSurfaceVariant,
    outline = MangaDarkOutline,
    outlineVariant = MangaDarkOutlineVariant,
)

@Composable
fun MangaTrackerTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (themeMode.usesDarkColors(isSystemInDarkTheme())) DarkColors else LightColors,
        content = content,
    )
}

internal fun AppThemeMode.usesDarkColors(systemInDarkTheme: Boolean): Boolean =
    when (this) {
        AppThemeMode.SYSTEM -> systemInDarkTheme
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }
