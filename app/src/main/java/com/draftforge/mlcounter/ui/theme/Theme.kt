package com.draftforge.mlcounter.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.draftforge.mlcounter.data.model.MatrixThemeMode

val LocalTuiPalette = staticCompositionLocalOf { EspressoMatrixPalette }

object TuiTheme {
    val palette: TuiPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalTuiPalette.current
}

@Composable
fun DraftForgeTheme(
    themeMode: MatrixThemeMode = MatrixThemeMode.ESPRESSO,
    content: @Composable () -> Unit
) {
    val palette = when (themeMode) {
        MatrixThemeMode.PARCHMENT -> ParchmentMatrixPalette
        MatrixThemeMode.ESPRESSO -> EspressoMatrixPalette
    }

    val colorScheme = if (themeMode == MatrixThemeMode.PARCHMENT) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.surfaceAlt,
            onPrimaryContainer = palette.ink,
            background = palette.bg,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceAlt,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.border,
            outlineVariant = palette.borderStrong,
            error = palette.err
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.surfaceAlt,
            onPrimaryContainer = palette.ink,
            background = palette.bg,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceAlt,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.border,
            outlineVariant = palette.borderStrong,
            error = palette.err
        )
    }

    CompositionLocalProvider(LocalTuiPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DraftForgeTypography,
            content = content
        )
    }
}
