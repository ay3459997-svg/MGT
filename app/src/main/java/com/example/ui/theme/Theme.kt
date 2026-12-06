package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.ThemePreference

@Immutable
data class FleetSemanticColors(
    val isDark: Boolean,
    val cardBorder: Color,
    val mutedText: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val infoIndigo: Color,
    val infoIndigoContainer: Color
)

val LocalFleetSemanticColors = staticCompositionLocalOf {
    FleetSemanticColors(
        isDark = false,
        cardBorder = FleetBorderLight,
        mutedText = FleetTextMutedLight,
        success = FleetGreen,
        successContainer = FleetGreenContainerLight,
        warning = FleetAmber,
        warningContainer = FleetAmberContainerLight,
        danger = FleetRed,
        dangerContainer = FleetRedContainerLight,
        infoIndigo = FleetIndigo,
        infoIndigoContainer = FleetIndigoContainerLight
    )
}

private val LightColors = lightColorScheme(
    primary = FleetBluePrimary,
    onPrimary = Color.White,
    primaryContainer = FleetBlueContainer,
    onPrimaryContainer = FleetBlueOnContainer,
    secondary = FleetBlueDark,
    onSecondary = Color.White,
    secondaryContainer = FleetSurfaceVariantLight,
    onSecondaryContainer = FleetTextPrimaryLight,
    background = FleetCanvasLight,
    onBackground = FleetTextPrimaryLight,
    surface = FleetSurfaceLight,
    onSurface = FleetTextPrimaryLight,
    surfaceVariant = FleetSurfaceVariantLight,
    onSurfaceVariant = FleetTextSecondaryLight,
    outline = FleetBorderLight,
    error = FleetRed,
    onError = Color.White,
    errorContainer = FleetRedContainerLight,
    onErrorContainer = FleetRed
)

private val DarkColors = darkColorScheme(
    primary = FleetBluePrimaryDark,
    onPrimary = Color.White,
    primaryContainer = FleetBlueContainerDark,
    onPrimaryContainer = FleetTextPrimaryDark,
    secondary = FleetBluePrimary,
    onSecondary = Color.White,
    secondaryContainer = FleetSurfaceVariantDark,
    onSecondaryContainer = FleetTextPrimaryDark,
    background = FleetCanvasDark,
    onBackground = FleetTextPrimaryDark,
    surface = FleetSurfaceDark,
    onSurface = FleetTextPrimaryDark,
    surfaceVariant = FleetSurfaceVariantDark,
    onSurfaceVariant = FleetTextSecondaryDark,
    outline = FleetBorderDark,
    error = Color(0xFFEF4444),
    onError = Color.White,
    errorContainer = FleetRedContainerDark,
    onErrorContainer = Color(0xFFFCA5A5)
)

private val FleetShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun FleetPulseTheme(
    themePreference: ThemePreference = ThemePreference.LIGHT,
    content: @Composable () -> Unit
) {
    val useDark = when (themePreference) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val semantic = if (useDark) {
        FleetSemanticColors(
            isDark = true,
            cardBorder = FleetBorderDark,
            mutedText = FleetTextSecondaryDark,
            success = Color(0xFF4ADE80),
            successContainer = FleetGreenContainerDark,
            warning = Color(0xFFFBBF24),
            warningContainer = FleetAmberContainerDark,
            danger = Color(0xFFF87171),
            dangerContainer = FleetRedContainerDark,
            infoIndigo = Color(0xFF818CF8),
            infoIndigoContainer = FleetIndigoContainerDark
        )
    } else {
        FleetSemanticColors(
            isDark = false,
            cardBorder = FleetBorderLight,
            mutedText = FleetTextMutedLight,
            success = FleetGreen,
            successContainer = FleetGreenContainerLight,
            warning = FleetAmber,
            warningContainer = FleetAmberContainerLight,
            danger = FleetRed,
            dangerContainer = FleetRedContainerLight,
            infoIndigo = FleetIndigo,
            infoIndigoContainer = FleetIndigoContainerLight
        )
    }

    CompositionLocalProvider(LocalFleetSemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = if (useDark) DarkColors else LightColors,
            typography = FleetPulseTypography,
            shapes = FleetShapes,
            content = content
        )
    }
}
