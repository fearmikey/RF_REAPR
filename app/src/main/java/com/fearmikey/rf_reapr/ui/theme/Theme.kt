package com.fearmikey.rf_reapr.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val TechColorScheme = darkColorScheme(
    primary = CyberCyan,
    secondary = SecurityBlue,
    tertiary = MatrixGreen,
    background = MidnightBlue,
    surface = DarkSurface,
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onTertiary = Color.Black,
    onBackground = Color.White,
    onSurface = Color.White,
    error = HackerRed,
    onError = Color.White,
)

private val TechLightColorScheme = lightColorScheme(
    primary = Color(0xFF0070A3), // Darker Cyan for better contrast on light background
    secondary = SecurityBlue,
    tertiary = MatrixGreen,
    background = Color(0xFFF0F4F8),
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.Black,
    onTertiary = Color.Black,
    onBackground = MidnightBlue,
    onSurface = MidnightBlue,
    error = HackerRed,
    onError = Color.White,
)

/** Number of composed screens that paint a dark background regardless of the app theme. */
private val darkSystemBarRequests = mutableIntStateOf(0)

/**
 * Call from a screen that is always dark (splash, permission explanation) so the status bar
 * icons stay light on it even when the app theme is light.
 */
@Composable
fun DarkSystemBars() {
    DisposableEffect(Unit) {
        darkSystemBarRequests.intValue++
        onDispose { darkSystemBarRequests.intValue-- }
    }
}

@Composable
fun RF_REAPRTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        (dynamicColor && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> TechColorScheme
        else -> TechLightColorScheme
    }
    
    val view = LocalView.current
    val lightStatusBars = !darkTheme && darkSystemBarRequests.intValue == 0
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            @Suppress("DEPRECATION")
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = lightStatusBars
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
