package git.touch.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import git.touch.data.Session
import git.touch.data.ThemeMode

/** Семантические цвета GitHub, одинаково читаемые в тёмной и светлой теме. */
object Gh {
    val green = Color(0xFF3FB950)
    val red = Color(0xFFF85149)
    val purple = Color(0xFFA371F7)
    val yellow = Color(0xFFD29922)
    val blue = Color(0xFF58A6FF)
}

private val GhBg = Color(0xFF0D1117)
private val GhSurface = Color(0xFF161B22)
private val GhSurfaceHigh = Color(0xFF21262D)
private val GhBorder = Color(0xFF30363D)

private val GhDark = darkColorScheme(
    primary = Color(0xFFB9A5FF),
    onPrimary = Color(0xFF2B1A73),
    primaryContainer = Color(0xFF42319A),
    onPrimaryContainer = Color(0xFFE6DFFF),
    secondary = Color(0xFF9DB7FF),
    onSecondary = Color(0xFF0D2A6B),
    secondaryContainer = Color(0xFF1F3A7A),
    onSecondaryContainer = Color(0xFFDCE5FF),
    tertiary = Color(0xFF7EE787),
    onTertiary = Color(0xFF003A12),
    tertiaryContainer = Color(0xFF0F4A22),
    onTertiaryContainer = Color(0xFFB8F5BE),
    background = GhBg,
    onBackground = Color(0xFFE6EDF3),
    surface = GhBg,
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = GhSurfaceHigh,
    onSurfaceVariant = Color(0xFF9DA7B3),
    surfaceTint = Color(0xFFB9A5FF),
    outline = Color(0xFF6E7681),
    outlineVariant = GhBorder,
    error = Color(0xFFFF7B72),
    surfaceContainerLowest = Color(0xFF010409),
    surfaceContainerLow = Color(0xFF0D1117),
    surfaceContainer = GhSurface,
    surfaceContainerHigh = Color(0xFF1B2028),
    surfaceContainerHighest = GhSurfaceHigh,
)

private val GhLight = lightColorScheme(
    primary = Color(0xFF5B3FD6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6DFFF),
    onPrimaryContainer = Color(0xFF1A0F5C),
    secondary = Color(0xFF3F5FD0),
    tertiary = Color(0xFF1A7F37),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1F2328),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F2328),
    surfaceVariant = Color(0xFFEAEEF2),
    onSurfaceVariant = Color(0xFF59636E),
    outline = Color(0xFF818B98),
    outlineVariant = Color(0xFFD1D9E0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F8FA),
    surfaceContainer = Color(0xFFF6F8FA),
    surfaceContainerHigh = Color(0xFFEFF2F5),
    surfaceContainerHighest = Color(0xFFEAEEF2),
)

@Composable
fun GitTouchTheme(content: @Composable () -> Unit) {
    val dark = when (Session.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val ctx = LocalContext.current
    val dynamic = Session.dynamicColor && Build.VERSION.SDK_INT >= 31

    val scheme: ColorScheme = when {
        dynamic && dark -> dynamicDarkColorScheme(ctx).copy(
            // Акценты Material You, но нейтральные поверхности как у GitHub Dark.
            background = GhBg,
            surface = GhBg,
            surfaceContainerLowest = Color(0xFF010409),
            surfaceContainerLow = GhBg,
            surfaceContainer = GhSurface,
            surfaceContainerHigh = Color(0xFF1B2028),
            surfaceContainerHighest = GhSurfaceHigh,
            outlineVariant = GhBorder,
        )
        dynamic -> dynamicLightColorScheme(ctx)
        dark -> GhDark
        else -> GhLight
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val c = WindowCompat.getInsetsController(window, view)
                c.isAppearanceLightStatusBars = scheme.background.luminance() > 0.5f
                c.isAppearanceLightNavigationBars = scheme.background.luminance() > 0.5f
            }
        }
    }

    MaterialTheme(colorScheme = scheme, content = content)
}
