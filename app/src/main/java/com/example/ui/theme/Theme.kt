package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class NextraExtras(
    val glassSurface: Color,
    val glassBorder: Color,
    val accentCyan: Color,
    val accentEmerald: Color,
    val accentAmber: Color,
    val accentRose: Color,
    val heroGradient: Brush,
    val primaryGradient: Brush,
    val backgroundGradient: Brush,
    val isDark: Boolean,
    val reducedMotion: Boolean
)

private val DarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF17326B),
    onPrimaryContainer = Color.White,
    secondary = NextraViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2D1E5E),
    onSecondaryContainer = Color.White,
    tertiary = NextraCyan,
    onTertiary = NextraNavyDeep,
    tertiaryContainer = Color(0xFF0C3B4F),
    onTertiaryContainer = Color.White,
    background = NextraNavyDeep,
    onBackground = Color.White,
    surface = NextraNavy,
    onSurface = Color.White,
    surfaceVariant = NextraNavySurface,
    onSurfaceVariant = DarkOnSurfaceMuted,
    surfaceContainerLowest = NextraNavyDeep,
    surfaceContainerLow = NextraNavy,
    surfaceContainer = NextraNavySurface,
    surfaceContainerHigh = NextraNavyElevated,
    surfaceContainerHighest = Color(0xFF1E2D5A),
    outline = NextraBorderDark,
    outlineVariant = Color(0xFF1C2950),
    error = NextraRose,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF0E2A6B),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF3B0764),
    tertiary = LightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCFFAFE),
    onTertiaryContainer = Color(0xFF083344),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = Color(0xFFF8FAFF),
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE2EBF9),
    surfaceContainerHighest = Color(0xFFD6E2F5),
    outline = LightBorder,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFE11D48),
    onError = Color.White
)

val NextraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalNextraExtras = staticCompositionLocalOf {
    NextraExtras(
        glassSurface = NextraNavySurface.copy(alpha = 0.78f),
        glassBorder = NextraBorderDark.copy(alpha = 0.7f),
        accentCyan = NextraCyan,
        accentEmerald = NextraEmerald,
        accentAmber = NextraAmber,
        accentRose = NextraRose,
        heroGradient = Brush.linearGradient(listOf(Color(0xFF0F2052), Color(0xFF1A1446), Color(0xFF0B2C45))),
        primaryGradient = Brush.linearGradient(listOf(ElectricBlue, NextraViolet)),
        backgroundGradient = Brush.verticalGradient(listOf(NextraNavyDeep, NextraNavy)),
        isDark = true,
        reducedMotion = false
    )
}

@Composable
fun NextraSkillTheme(
    themeMode: String = "DARK",
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode.uppercase()) {
        "LIGHT" -> false
        "SYSTEM" -> systemDark
        else -> true
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val extras = if (useDark) {
        NextraExtras(
            glassSurface = NextraNavySurface.copy(alpha = 0.80f),
            glassBorder = NextraBorderDark.copy(alpha = 0.80f),
            accentCyan = NextraCyan,
            accentEmerald = NextraEmerald,
            accentAmber = NextraAmber,
            accentRose = NextraRose,
            heroGradient = Brush.linearGradient(
                listOf(Color(0xFF0E2154), Color(0xFF1D144B), Color(0xFF0A2E47))
            ),
            primaryGradient = Brush.linearGradient(listOf(ElectricBlue, NextraViolet)),
            backgroundGradient = Brush.verticalGradient(
                listOf(NextraNavyDeep, Color(0xFF091026), NextraNavyDeep)
            ),
            isDark = true,
            reducedMotion = reducedMotion
        )
    } else {
        NextraExtras(
            glassSurface = LightSurface.copy(alpha = 0.92f),
            glassBorder = LightBorder.copy(alpha = 0.85f),
            accentCyan = LightTertiary,
            accentEmerald = Color(0xFF059669),
            accentAmber = Color(0xFFD97706),
            accentRose = Color(0xFFE11D48),
            heroGradient = Brush.linearGradient(
                listOf(Color(0xFF163B8C), Color(0xFF4C1D95), Color(0xFF0E7490))
            ),
            primaryGradient = Brush.linearGradient(listOf(LightPrimary, LightSecondary)),
            backgroundGradient = Brush.verticalGradient(
                listOf(LightBackground, Color(0xFFEDF2FC), LightBackground)
            ),
            isDark = false,
            reducedMotion = reducedMotion
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NextraTypography,
        shapes = NextraShapes
    ) {
        CompositionLocalProvider(
            LocalNextraExtras provides extras,
            LocalContentColor provides colorScheme.onBackground,
            content = content
        )
    }
}
