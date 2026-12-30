package com.draftforge.mlcounter.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object TacticalColors {
    val Background = Color(0xFF0B0F19)
    val Surface = Color(0xFF131B2E)
    val Card = Color(0xFF1A243D)
    val CardElevated = Color(0xFF212E4D)
    val Border = Color(0xFF2A395C)

    val Cyan = Color(0xFF22D3EE)
    val CyanDim = Color(0xFF0E7490)
    val Crimson = Color(0xFFF43F5E)
    val CrimsonDim = Color(0xFF4C1D24)
    val Gold = Color(0xFFF59E0B)
    val GoldDim = Color(0xFF451A03)
    val Emerald = Color(0xFF10B981)
    val EmeraldDim = Color(0xFF064E3B)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val DraftForgeDarkColorScheme = darkColorScheme(
    primary = TacticalColors.Cyan,
    onPrimary = TacticalColors.Background,
    primaryContainer = TacticalColors.CyanDim,
    onPrimaryContainer = TacticalColors.TextPrimary,
    secondary = TacticalColors.Gold,
    onSecondary = TacticalColors.Background,
    secondaryContainer = TacticalColors.GoldDim,
    onSecondaryContainer = TacticalColors.Gold,
    tertiary = TacticalColors.Emerald,
    background = TacticalColors.Background,
    onBackground = TacticalColors.TextPrimary,
    surface = TacticalColors.Surface,
    onSurface = TacticalColors.TextPrimary,
    surfaceVariant = TacticalColors.Card,
    onSurfaceVariant = TacticalColors.TextSecondary,
    error = TacticalColors.Crimson,
    onError = Color.White,
    outline = TacticalColors.Border
)

private val DraftForgeTypography = Typography(
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TacticalColors.TextPrimary),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TacticalColors.TextPrimary),
    titleSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TacticalColors.TextPrimary),
    bodyMedium = TextStyle(fontSize = 13.sp, color = TacticalColors.TextPrimary),
    bodySmall = TextStyle(fontSize = 11.5.sp, color = TacticalColors.TextSecondary),
    labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TacticalColors.TextSecondary),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = TacticalColors.TextMuted)
)

@Composable
fun DraftForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DraftForgeDarkColorScheme,
        typography = DraftForgeTypography,
        content = content
    )
}
