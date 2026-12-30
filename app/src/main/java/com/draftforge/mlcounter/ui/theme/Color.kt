package com.draftforge.mlcounter.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class SagePalette(
    val bg: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val navBar: Color,
    val ink: Color,
    val onInk: Color,
    val inkMuted: Color,
    val divider: Color,
    val pastelBlue: Color,
    val pastelGreen: Color,
    val pastelYellow: Color,
    val pastelCoral: Color,
    val okText: Color,
    val warnText: Color,
    val errText: Color,
    val blueText: Color
)

val SoftSageLightPalette = SagePalette(
    bg = Color(0xFFDDE6E3),
    surface = Color(0xFFFAFCFB),
    surfaceSubtle = Color(0xFFEEF2F1),
    navBar = Color(0xFFFFFFFF),
    ink = Color(0xFF111615),
    onInk = Color(0xFFFFFFFF),
    inkMuted = Color(0xFF6B7975),
    divider = Color(0xFFE6ECEA),
    pastelBlue = Color(0xFF8BAEC0),
    pastelGreen = Color(0xFF6EB082),
    pastelYellow = Color(0xFFE5C366),
    pastelCoral = Color(0xFFDC857C),
    okText = Color(0xFF2D7A4D),
    warnText = Color(0xFF9B7419),
    errText = Color(0xFFB94A40),
    blueText = Color(0xFF3F6D85)
)

val SoftSageDarkPalette = SagePalette(
    bg = Color(0xFF131918),
    surface = Color(0xFF1B2321),
    surfaceSubtle = Color(0xFF242E2C),
    navBar = Color(0xFF18201E),
    ink = Color(0xFFEEF3F1),
    onInk = Color(0xFF131918),
    inkMuted = Color(0xFF8E9D98),
    divider = Color(0xFF293431),
    pastelBlue = Color(0xFF8BAEC0),
    pastelGreen = Color(0xFF6EB082),
    pastelYellow = Color(0xFFE5C366),
    pastelCoral = Color(0xFFDC857C),
    okText = Color(0xFF88C89B),
    warnText = Color(0xFFEDCF7A),
    errText = Color(0xFFE5978E),
    blueText = Color(0xFFA6C5D4)
)
