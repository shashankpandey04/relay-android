package com.codingnerd.relay.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = RelayAcidLime,
    onPrimary = RelayDarkCanvas,
    primaryContainer = RelayAcidLime,
    onPrimaryContainer = RelayDarkCanvas,
    secondary = RelayAcidLime,
    onSecondary = RelayDarkCanvas,
    background = RelayDarkCanvas,
    onBackground = RelayTextWhite,
    surface = RelayDarkSurface,
    onSurface = RelayTextWhite,
    surfaceVariant = RelayDarkBorder,
    onSurfaceVariant = RelayTextMuted,
    error = RelayCoralUnread,
    onError = Color.White,
    errorContainer = Color(0xFF5C231B),
    onErrorContainer = Color(0xFFF8D8D6)
)

@Composable
fun RelayTheme(
    darkTheme: Boolean = true, // Dark-first editorial aesthetic
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
