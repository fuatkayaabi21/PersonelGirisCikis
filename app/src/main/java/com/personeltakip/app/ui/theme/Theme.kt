package com.personeltakip.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AppColors {
    val Background = Color(0xFF0B1120)
    val TopBar = Color(0xFF111827)
    val CardSurface = Color(0xFF162033)
    val InputSurface = Color(0xFF1E293B)
    val Border = Color(0xFF2A374F)
    val BorderAccent = Color(0xFF38BDF8)

    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val Cyan = Color(0xFF06B6D4)
    val Teal = Color(0xFF14B8A6)
    val Green = Color(0xFF10B981)
    val GreenDark = Color(0xFF064E3B)
    val Red = Color(0xFFEF4444)
    val RedDark = Color(0xFF7F1D1D)
    val Amber = Color(0xFFF59E0B)
    val AmberDark = Color(0xFF78350F)
    val Blue = Color(0xFF3B82F6)
    val BlueDark = Color(0xFF1E3A8A)
    val Purple = Color(0xFF8B5CF6)
    val PurpleDark = Color(0xFF4C1D95)
}

private val CorporateDarkScheme = darkColorScheme(
    primary = AppColors.Cyan,
    onPrimary = Color(0xFF042F2E),
    secondary = AppColors.Green,
    onSecondary = Color.White,
    tertiary = AppColors.Purple,
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.CardSurface,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.InputSurface,
    onSurfaceVariant = AppColors.TextSecondary,
    outline = AppColors.Border,
    error = AppColors.Red,
    onError = Color.White
)

@Composable
fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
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
fun PersonelTakipTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CorporateDarkScheme,
        content = content
    )
}
