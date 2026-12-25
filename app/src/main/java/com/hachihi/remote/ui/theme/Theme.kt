package com.hachihi.remote.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.hachihi.remote.data.ThemeMode
import java.util.Calendar

private val DayScheme: ColorScheme = lightColorScheme(
    primary = DayPrimary,
    onPrimary = DayOnPrimary,
    primaryContainer = DayPrimaryContainer,
    onPrimaryContainer = DayOnPrimaryContainer,
    secondary = DaySecondary,
    secondaryContainer = DaySecondaryContainer,
    onSecondaryContainer = DayOnSecondaryContainer,
    background = DayBackground,
    onBackground = DayOnSurface,
    surface = DaySurface,
    onSurface = DayOnSurface,
    surfaceVariant = DaySurfaceVariant,
    onSurfaceVariant = DayOnSurfaceVariant,
    surfaceContainer = DaySurfaceContainer,
    surfaceContainerLow = DaySurface,
    surfaceContainerHigh = DaySurfaceVariant,
    outline = DayOutline,
    outlineVariant = DayOutline
)

private val NightScheme: ColorScheme = darkColorScheme(
    primary = NightPrimary,
    onPrimary = NightOnPrimary,
    primaryContainer = NightPrimaryContainer,
    onPrimaryContainer = NightOnPrimaryContainer,
    secondary = NightSecondary,
    secondaryContainer = NightSecondaryContainer,
    onSecondaryContainer = NightOnSecondaryContainer,
    background = NightBackground,
    onBackground = NightOnSurface,
    surface = NightSurface,
    onSurface = NightOnSurface,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightOnSurfaceVariant,
    surfaceContainer = NightSurfaceContainer,
    surfaceContainerLow = NightSurface,
    surfaceContainerHigh = NightSurfaceVariant,
    outline = NightOutline,
    outlineVariant = NightOutline
)

private val DawnScheme: ColorScheme = lightColorScheme(
    primary = DawnPrimary,
    onPrimary = DawnOnPrimary,
    primaryContainer = DawnPrimaryContainer,
    onPrimaryContainer = DawnOnPrimaryContainer,
    secondary = DawnPrimary,
    secondaryContainer = DawnSecondaryContainer,
    onSecondaryContainer = DawnOnSecondaryContainer,
    background = DawnBackground,
    onBackground = DawnOnSurface,
    surface = DawnSurface,
    onSurface = DawnOnSurface,
    surfaceVariant = DawnSurfaceVariant,
    onSurfaceVariant = DawnOnSurfaceVariant,
    surfaceContainer = DawnSurfaceContainer,
    surfaceContainerLow = DawnSurface,
    surfaceContainerHigh = DawnSurfaceVariant,
    outline = DawnOutline,
    outlineVariant = DawnOutline
)

private val DuskScheme: ColorScheme = lightColorScheme(
    primary = DuskPrimary,
    onPrimary = DuskOnPrimary,
    primaryContainer = DuskPrimaryContainer,
    onPrimaryContainer = DuskOnPrimaryContainer,
    secondary = DuskPrimary,
    secondaryContainer = DuskSecondaryContainer,
    onSecondaryContainer = DuskOnSecondaryContainer,
    background = DuskBackground,
    onBackground = DuskOnSurface,
    surface = DuskSurface,
    onSurface = DuskOnSurface,
    surfaceVariant = DuskSurfaceVariant,
    onSurfaceVariant = DuskOnSurfaceVariant,
    surfaceContainer = DuskSurfaceContainer,
    surfaceContainerLow = DuskSurface,
    surfaceContainerHigh = DuskSurfaceVariant,
    outline = DuskOutline,
    outlineVariant = DuskOutline
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalIsDarkTheme = staticCompositionLocalOf { false }

fun resolveEffectiveTheme(mode: ThemeMode): ThemeMode {
    if (mode != ThemeMode.AUTO) return mode
    val cal = Calendar.getInstance()
    val minutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    return when {
        minutes < 330 || minutes >= 1110 -> ThemeMode.NIGHT
        minutes < 480 -> ThemeMode.DAWN
        minutes < 1050 -> ThemeMode.DAY
        else -> ThemeMode.DUSK
    }
}

@Composable
fun HachihiTheme(
    themeMode: ThemeMode = ThemeMode.DAY,
    remoteOnlyMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val effective = if (themeMode == ThemeMode.SYSTEM) {
        if (systemDark) ThemeMode.NIGHT else ThemeMode.DAY
    } else resolveEffectiveTheme(themeMode)
    val scheme = when (effective) {
        ThemeMode.NIGHT -> NightScheme
        ThemeMode.DAWN -> DawnScheme
        ThemeMode.DUSK -> DuskScheme
        else -> DayScheme
    }
    val isDark = effective == ThemeMode.NIGHT

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            // Header is primary color (dark blue/teal/lavender in light themes, bright blue in dark theme).
            // In fullscreen remote mode the background follows the screen background instead.
            controller.isAppearanceLightStatusBars = if (remoteOnlyMode) !isDark else isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalIsDarkTheme provides isDark) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
