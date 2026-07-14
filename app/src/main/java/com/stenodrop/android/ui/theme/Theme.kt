package com.stenodrop.android.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = AccentRed,
    onPrimary = Paper,
    background = Paper,
    onBackground = Ink,
    surface = Sheet,
    onSurface = Ink,
    surfaceVariant = Paper,
    onSurfaceVariant = Dim,
    error = AccentRed,
)

private val DarkColors = darkColorScheme(
    primary = AccentRed,
    onPrimary = Paper,
    background = InkSurface,
    onBackground = PaperOnDark,
    surface = SheetOnDark,
    onSurface = PaperOnDark,
    surfaceVariant = SheetOnDark,
    onSurfaceVariant = DimOnDark,
    error = AccentRed,
)

/** Court-transcript theme. Follows the system day/night setting per spec. */
@Composable
fun StenoDropTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StenoDropTypography,
        content = content,
    )
}
