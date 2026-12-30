package com.draftforge.mlcounter.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class TuiPalette(
    val bg: Color,
    val gridLine: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val border: Color,
    val borderStrong: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkSubtle: Color,
    val accent: Color,
    val onAccent: Color,
    val ok: Color,
    val warn: Color,
    val err: Color
)

val EspressoMatrixPalette = TuiPalette(
    bg = Color(0xFF140E0E),
    gridLine = Color(0xFF211818),
    surface = Color(0xFF1C1515),
    surfaceAlt = Color(0xFF261D1C),
    border = Color(0xFF362A29),
    borderStrong = Color(0xFF524341),
    ink = Color(0xFFE6DDD3),
    inkMuted = Color(0xFF8C7E77),
    inkSubtle = Color(0xFF4F4440),
    accent = Color(0xFFE6DDD3),
    onAccent = Color(0xFF140E0E),
    ok = Color(0xFF8AC492),
    warn = Color(0xFFD9A760),
    err = Color(0xFFD96B5E)
)

val ParchmentMatrixPalette = TuiPalette(
    bg = Color(0xFFF2EDE6),
    gridLine = Color(0xFFE4DDD3),
    surface = Color(0xFFE8E1D7),
    surfaceAlt = Color(0xFFDDD4C7),
    border = Color(0xFFC4B9AC),
    borderStrong = Color(0xFF8A7F74),
    ink = Color(0xFF1A1414),
    inkMuted = Color(0xFF6B605A),
    inkSubtle = Color(0xFFB5ABA0),
    accent = Color(0xFF1A1414),
    onAccent = Color(0xFFF2EDE6),
    ok = Color(0xFF2E7D44),
    warn = Color(0xFFA16614),
    err = Color(0xFFB8392E)
)
