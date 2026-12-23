/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.arslandaim.omegaplayer.data.AppTheme
import com.arslandaim.omegaplayer.util.findActivity

private val ObsidianDarkColorScheme = darkColorScheme(
    primary = CinemaOrange,
    onPrimary = Color.White,
    primaryContainer = CinemaOrangeContainer,
    onPrimaryContainer = CinemaOnOrangeContainer,
    secondary = CinemaCyan,
    onSecondary = Color(0xFF001F2B),
    secondaryContainer = CinemaCyanContainer,
    onSecondaryContainer = CinemaOnCyanContainer,
    tertiary = CinemaGold,
    onTertiary = Color(0xFF241700),
    tertiaryContainer = CinemaGoldContainer,
    onTertiaryContainer = Color(0xFFFDE68A),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceVariant,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = Color(0xFF3F0A0A),
    errorContainer = DarkErrorContainer,
    onErrorContainer = Color(0xFFFECACA)
)

private val CrispLightColorScheme = lightColorScheme(
    primary = LightCinemaOrange,
    onPrimary = Color.White,
    primaryContainer = LightCinemaOrangeContainer,
    onPrimaryContainer = LightCinemaOnOrangeContainer,
    secondary = LightCinemaCyan,
    onSecondary = Color.White,
    secondaryContainer = LightCinemaCyanContainer,
    onSecondaryContainer = LightCinemaOnCyanContainer,
    tertiary = LightCinemaGold,
    onTertiary = Color.White,
    tertiaryContainer = LightCinemaGoldContainer,
    onTertiaryContainer = Color(0xFF451A03),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightBackground,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceVariant,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

@Composable
fun OmegaPlayerTheme(
    appTheme: AppTheme = AppTheme.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (appTheme) {
        AppTheme.SYSTEM -> isSystemInDarkTheme()
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
    }

    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> ObsidianDarkColorScheme
        else -> CrispLightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view, darkTheme) {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            onDispose { }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}
