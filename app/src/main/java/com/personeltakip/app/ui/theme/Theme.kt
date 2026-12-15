package com.personeltakip.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AppPalette(
    val isLight: Boolean,
    val background: Color,
    val topBar: Color,
    val cardSurface: Color,
    val inputSurface: Color,
    val border: Color,
    val borderAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val cyan: Color,
    val teal: Color,
    val green: Color,
    val red: Color,
    val amber: Color,
    val blue: Color,
    val purple: Color
)

val DarkAppPalette = AppPalette(
    isLight = false,
    background = Color(0xFF0B1120),
    topBar = Color(0xFF111827),
    cardSurface = Color(0xFF162033),
    inputSurface = Color(0xFF1E293B),
    border = Color(0xFF2A374F),
    borderAccent = Color(0xFF38BDF8),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF64748B),
    cyan = Color(0xFF06B6D4),
    teal = Color(0xFF14B8A6),
    green = Color(0xFF10B981),
    red = Color(0xFFEF4444),
    amber = Color(0xFFF59E0B),
    blue = Color(0xFF3B82F6),
    purple = Color(0xFF8B5CF6)
)

val LightAppPalette = AppPalette(
    isLight = true,
    background = Color(0xFFF1F5F9),
    topBar = Color(0xFFFFFFFF),
    cardSurface = Color(0xFFFFFFFF),
    inputSurface = Color(0xFFF8FAFC),
    border = Color(0xFFCBD5E1),
    borderAccent = Color(0xFF0284C7),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    cyan = Color(0xFF0284C7),
    teal = Color(0xFF0D9488),
    green = Color(0xFF059669),
    red = Color(0xFFDC2626),
    amber = Color(0xFFD97706),
    blue = Color(0xFF2563EB),
    purple = Color(0xFF7C3AED)
)

val LocalAppPalette = staticCompositionLocalOf { DarkAppPalette }

object AppColors {
    val isLight: Boolean
        @Composable get() = LocalAppPalette.current.isLight

    val Background: Color
        @Composable get() = LocalAppPalette.current.background

    val TopBar: Color
        @Composable get() = LocalAppPalette.current.topBar

    val CardSurface: Color
        @Composable get() = LocalAppPalette.current.cardSurface

    val InputSurface: Color
        @Composable get() = LocalAppPalette.current.inputSurface

    val Border: Color
        @Composable get() = LocalAppPalette.current.border

    val BorderAccent: Color
        @Composable get() = LocalAppPalette.current.borderAccent

    val TextPrimary: Color
        @Composable get() = LocalAppPalette.current.textPrimary

    val TextSecondary: Color
        @Composable get() = LocalAppPalette.current.textSecondary

    val TextMuted: Color
        @Composable get() = LocalAppPalette.current.textMuted

    val Cyan: Color
        @Composable get() = LocalAppPalette.current.cyan

    val Teal: Color
        @Composable get() = LocalAppPalette.current.teal

    val Green: Color
        @Composable get() = LocalAppPalette.current.green

    val Red: Color
        @Composable get() = LocalAppPalette.current.red

    val Amber: Color
        @Composable get() = LocalAppPalette.current.amber

    val Blue: Color
        @Composable get() = LocalAppPalette.current.blue

    val Purple: Color
        @Composable get() = LocalAppPalette.current.purple
}

private val CorporateDarkScheme = darkColorScheme(
    primary = DarkAppPalette.cyan,
    onPrimary = Color(0xFF042F2E),
    secondary = DarkAppPalette.green,
    onSecondary = Color.White,
    tertiary = DarkAppPalette.purple,
    background = DarkAppPalette.background,
    onBackground = DarkAppPalette.textPrimary,
    surface = DarkAppPalette.cardSurface,
    onSurface = DarkAppPalette.textPrimary,
    surfaceVariant = DarkAppPalette.inputSurface,
    onSurfaceVariant = DarkAppPalette.textSecondary,
    outline = DarkAppPalette.border,
    error = DarkAppPalette.red,
    onError = Color.White
)

private val CorporateLightScheme = lightColorScheme(
    primary = LightAppPalette.cyan,
    onPrimary = Color.White,
    secondary = LightAppPalette.green,
    onSecondary = Color.White,
    tertiary = LightAppPalette.purple,
    background = LightAppPalette.background,
    onBackground = LightAppPalette.textPrimary,
    surface = LightAppPalette.cardSurface,
    onSurface = LightAppPalette.textPrimary,
    surfaceVariant = LightAppPalette.inputSurface,
    onSurfaceVariant = LightAppPalette.textSecondary,
    outline = LightAppPalette.border,
    error = LightAppPalette.red,
    onError = Color.White
)

@Composable
fun appFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AppColors.Cyan,
    unfocusedBorderColor = AppColors.Border,
    focusedTextColor = AppColors.TextPrimary,
    unfocusedTextColor = AppColors.TextPrimary,
    focusedLabelColor = AppColors.Cyan,
    unfocusedLabelColor = AppColors.TextSecondary,
    focusedContainerColor = AppColors.InputSurface,
    unfocusedContainerColor = AppColors.InputSurface,
    cursorColor = AppColors.Cyan
)

@Composable
fun darkFieldColors() = appFieldColors()

@Composable
fun PersonelTakipTheme(
    isLightTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (isLightTheme) LightAppPalette else DarkAppPalette
    val colorScheme = if (isLightTheme) CorporateLightScheme else CorporateDarkScheme

    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
