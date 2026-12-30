package com.draftforge.mlcounter.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.draftforge.mlcounter.data.model.AppThemeMode

val LocalSagePalette = staticCompositionLocalOf { SoftSageLightPalette }

object SageTheme {
    val palette: SagePalette
        @Composable
        @ReadOnlyComposable
        get() = LocalSagePalette.current
}

@Composable
fun MLDraftTheme(
    themeMode: AppThemeMode = AppThemeMode.SAGE_LIGHT,
    content: @Composable () -> Unit
) {
    val palette = when (themeMode) {
        AppThemeMode.SAGE_LIGHT -> SoftSageLightPalette
        AppThemeMode.SAGE_DARK -> SoftSageDarkPalette
    }

    val colorScheme = if (themeMode == AppThemeMode.SAGE_LIGHT) {
        lightColorScheme(
            primary = palette.ink,
            onPrimary = palette.onInk,
            primaryContainer = palette.surfaceSubtle,
            onPrimaryContainer = palette.ink,
            secondary = palette.pastelGreen,
            onSecondary = palette.onInk,
            background = palette.bg,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceSubtle,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.divider,
            error = palette.errText
        )
    } else {
        darkColorScheme(
            primary = palette.ink,
            onPrimary = palette.onInk,
            primaryContainer = palette.surfaceSubtle,
            onPrimaryContainer = palette.ink,
            secondary = palette.pastelGreen,
            onSecondary = palette.onInk,
            background = palette.bg,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.surfaceSubtle,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.divider,
            error = palette.errText
        )
    }

    CompositionLocalProvider(LocalSagePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MLDraftTypography,
            content = content
        )
    }
}
