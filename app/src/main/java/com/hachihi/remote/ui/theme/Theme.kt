package com.hachihi.remote.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.hachihi.remote.data.ThemeMode

private val CozyHomeScheme: ColorScheme = lightColorScheme(
    primary = WarmApricot,
    onPrimary = TextEspresso,
    primaryContainer = WarmApricotSoft,
    onPrimaryContainer = TextEspresso,
    secondary = SageGreen,
    onSecondary = TextEspresso,
    secondaryContainer = SageGreenSoft,
    onSecondaryContainer = DayOnSecondaryContainer,
    tertiary = SoftIndigo,
    onTertiary = CozyMilkWhite,
    tertiaryContainer = SoftIndigoSoft,
    onTertiaryContainer = DayOnTertiaryContainer,
    background = CozyWarmCream,
    onBackground = TextEspresso,
    surface = CozyMilkWhite,
    onSurface = TextEspresso,
    surfaceVariant = CozyCreamSurface,
    onSurfaceVariant = TextTaupe,
    surfaceContainer = DaySurfaceContainer,
    surfaceContainerLow = CozyMilkWhite,
    surfaceContainerHigh = CozyCreamSurface,
    outline = CozyOutline,
    outlineVariant = CozyOutline,
    error = WarmCoral,
    onError = CozyMilkWhite
)

// Soft rounded shapes matching the Cozy Home design: 24.dp cards, 16.dp buttons
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

val LocalIsDarkTheme = staticCompositionLocalOf { false }

fun resolveEffectiveTheme(mode: ThemeMode): ThemeMode = ThemeMode.DAY

@Composable
fun HachihiTheme(
    themeMode: ThemeMode = ThemeMode.DAY,
    remoteOnlyMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = true
            controller.isAppearanceLightNavigationBars = true
        }
    }

    CompositionLocalProvider(LocalIsDarkTheme provides false) {
        MaterialTheme(
            colorScheme = CozyHomeScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
