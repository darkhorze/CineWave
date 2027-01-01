package com.cinewave.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object CineColors {
    val Obsidian = Color(0xFF0A0B0F)
    val Surface = Color(0xFF13151D)
    val SurfaceHigh = Color(0xFF1B1E29)
    val SurfaceOverlay = Color(0xE6101219)
    val GlassStroke = Color(0x28FFFFFF)
    val Cyan = Color(0xFF00E5FF)
    val CyanSoft = Color(0x3300E5FF)
    val Amber = Color(0xFFFFB300)
    val AmberSoft = Color(0x33FFB300)
    val Emerald = Color(0xFF00E676)
    val Crimson = Color(0xFFFF5252)
    val TextPrimary = Color(0xFFF2F4F8)
    val TextSecondary = Color(0xFF9AA3B5)
    val TextMuted = Color(0xFF667085)
    val DtsViolet = Color(0xFFA78BFA)
}

private val CineDarkColorScheme = darkColorScheme(
    primary = CineColors.Cyan,
    onPrimary = Color(0xFF001F24),
    primaryContainer = Color(0xFF004F59),
    onPrimaryContainer = Color(0xFF9CF0FF),
    secondary = CineColors.Amber,
    onSecondary = Color(0xFF2B1C00),
    secondaryContainer = Color(0xFF563C00),
    onSecondaryContainer = Color(0xFFFFDFA0),
    tertiary = CineColors.DtsViolet,
    background = CineColors.Obsidian,
    onBackground = CineColors.TextPrimary,
    surface = CineColors.Surface,
    onSurface = CineColors.TextPrimary,
    surfaceVariant = CineColors.SurfaceHigh,
    onSurfaceVariant = CineColors.TextSecondary,
    outline = Color(0xFF2A2E3D),
    error = CineColors.Crimson
)

private val CineTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = CineColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
        color = CineColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = CineColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        color = CineColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
        color = CineColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        color = CineColors.TextMuted
    )
)

@Composable
fun CineWaveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CineDarkColorScheme,
        typography = CineTypography,
        content = content
    )
}
