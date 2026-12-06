package com.v2ray.ang.ui.compose

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Бриз: ночной синий, синий неон и ледяной неон — как на сайте и в макетах
private val LightColor = lightColorScheme(
    primary = Color(0xFF3557E6), // Briz Blue
    onPrimary = Color(0xFFFFFFFF), // White
    primaryContainer = Color(0xFFDDE3FF), // Pale Blue
    onPrimaryContainer = Color(0xFF0A1A5C), // Deep Blue
    secondary = Color(0xFF00838F), // Ice Teal
    onSecondary = Color(0xFFFFFFFF), // White
    secondaryContainer = Color(0xFFCDF7FF), // Pale Ice
    onSecondaryContainer = Color(0xFF002A30), // Dark Teal
    tertiary = Color(0xFF1F6BFF), // Neon Blue
    onTertiary = Color(0xFFFFFFFF), // White
    tertiaryContainer = Color(0xFFD9E5FF), // Light Blue
    onTertiaryContainer = Color(0xFF001A4D), // Dark Blue
    error = Color(0xFFBA1A1A), // Red
    errorContainer = Color(0xFFFFDAD6), // Light Red
    onError = Color(0xFFFFFFFF), // White
    onErrorContainer = Color(0xFF410002), // Dark Red
    background = Color(0xFFF6F8FD), // Cool White
    onBackground = Color(0xFF111827), // Night
    surface = Color(0xFFF6F8FD), // Cool White
    onSurface = Color(0xFF111827), // Night
    surfaceVariant = Color(0xFFDFE5F2), // Cool Gray
    onSurfaceVariant = Color(0xFF444E63), // Dark Cool Gray
    outline = Color(0xFF747E93), // Medium Cool Gray
    outlineVariant = Color(0xFFC3CADA), // Light Cool Gray
    inverseSurface = Color(0xFF263042), // Dark Navy
    inverseOnSurface = Color(0xFFEEF3FF), // Ice White
    inversePrimary = Color(0xFFB4C3FF), // Light Blue
    scrim = Color(0xFF000000), // Black
    surfaceTint = Color(0xFF3557E6), // Briz Blue
    surfaceContainerLowest = Color(0xFFFFFFFF), // White
    surfaceContainerLow = Color(0xFFF0F3FA), // Very Light Cool
    surfaceContainer = Color(0xFFE9EDF7), // Light Cool
    surfaceContainerHigh = Color(0xFFE3E8F3), // Light Cool
    surfaceContainerHighest = Color(0xFFDDE2EE), // Light Cool
)

private val DarkColor = darkColorScheme(
    primary = Color(0xFF7D95FF), // Briz Blue (light)
    onPrimary = Color(0xFF0A1A5C), // Deep Blue
    primaryContainer = Color(0xFF2B3F99), // Blue
    onPrimaryContainer = Color(0xFFDDE3FF), // Pale Blue
    secondary = Color(0xFF7DF9FF), // Ice Neon
    onSecondary = Color(0xFF00363D), // Dark Teal
    secondaryContainer = Color(0xFF004F58), // Deep Teal
    onSecondaryContainer = Color(0xFFCDF7FF), // Pale Ice
    tertiary = Color(0xFF6FB2FF), // Neon Blue
    onTertiary = Color(0xFF00305F), // Dark Blue
    tertiaryContainer = Color(0xFF0B4A8C), // Blue
    onTertiaryContainer = Color(0xFFD9E5FF), // Light Blue
    error = Color(0xFFFFB4AB), // Light Red
    errorContainer = Color(0xFF93000A), // Dark Red
    onError = Color(0xFF690005), // Deep Red
    onErrorContainer = Color(0xFFFFDAD6), // Light Red
    background = Color(0xFF0B1220), // Night Blue (site background)
    onBackground = Color(0xFFEEF3FF), // Ice White
    surface = Color(0xFF0B1220), // Night Blue
    onSurface = Color(0xFFEEF3FF), // Ice White
    surfaceVariant = Color(0xFF26324A), // Navy Gray
    onSurfaceVariant = Color(0xFFA9B4CC), // Muted Blue Gray (site text)
    outline = Color(0xFF6E7A93), // Dim Blue Gray
    outlineVariant = Color(0xFF26324A), // Navy Gray
    inverseSurface = Color(0xFFEEF3FF), // Ice White
    inverseOnSurface = Color(0xFF0B1220), // Night Blue
    inversePrimary = Color(0xFF3557E6), // Briz Blue
    scrim = Color(0xFF000000), // Black
    surfaceTint = Color(0xFF7D95FF), // Briz Blue
    surfaceContainerLowest = Color(0xFF070C17), // Near Black
    surfaceContainerLow = Color(0xFF0F1828), // Night
    surfaceContainer = Color(0xFF131C2E), // Card
    surfaceContainerHigh = Color(0xFF1A2438), // Tile
    surfaceContainerHighest = Color(0xFF222D43), // Navy Gray
)

// Semantic Colors
val colorPing = Color(0xFF009966) // Green
val colorPingRed = Color(0xFFFF0099) // Pink Red
val colorConfigType = Color(0xFF4C6FFF) // Briz Blue
val colorFabActive = Color(0xFF4C6FFF) // Briz Blue
val colorFabInactiveLight = Color(0xFF9C9C9C) // Gray
val colorFabInactiveDark = Color(0xFF646464) // Dark Gray
val dividerColorLight = Color(0xFFE0E0E0) // Light Gray
val dividerColorDark = Color(0xFF424242) // Dark Gray

// Toast Colors 85%
val toastNormalBgLight = Color(0xD9353A3E) // Dark Gray
val toastNormalBgDark = Color(0xD94A4F54) // Darker Gray
val toastSuccessBg = Color(0xD9388E3C) // Green
val toastErrorBg = Color(0xD9D50000) // Red
val toastInfoBg = Color(0xD93F51B5) // Indigo Blue
val toastIconCircleBg = Color(0x33FFFFFF) // Semi-transparent White
val toastTextColor = Color.White // White

object ThemeManager {
    private val _themeMode = MutableStateFlow(
        MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "2") ?: "2"
    )
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _dynamicColorEnabled = MutableStateFlow(
        MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    )
    val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

    fun setThemeMode(mode: String) {
        MmkvManager.encodeSettings(AppConfig.PREF_UI_MODE_NIGHT, mode)
        _themeMode.value = mode
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        MmkvManager.encodeSettings(AppConfig.PREF_DYNAMIC_COLOR, enabled)
        _dynamicColorEnabled.value = enabled
    }

    fun refresh() {
        _themeMode.value =
            MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "2") ?: "2"
        _dynamicColorEnabled.value =
            MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    }
}

@Composable
fun resolveDarkTheme(): Boolean {
    val mode by ThemeManager.themeMode.collectAsState()
    return when (mode) {
        "1" -> false
        "2" -> true
        else -> isSystemInDarkTheme()
    }
}

val LocalDarkTheme = compositionLocalOf { false }

@Composable
fun AppTheme(
    darkTheme: Boolean = resolveDarkTheme(),
    content: @Composable () -> Unit
) {
    val dynamicColor by ThemeManager.dynamicColorEnabled.collectAsState()
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColor
        else -> LightColor
    }
    val snackbarController = rememberAppSnackbarController()

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalAppSnackbar provides snackbarController
    ) {
        MaterialTheme(
            colorScheme = colorScheme
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AppSnackbarBridge(controller = snackbarController)
                content()
                AppSnackbarHost(hostState = snackbarController.hostState)
            }
        }
    }
}
