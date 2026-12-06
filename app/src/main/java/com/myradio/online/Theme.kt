package com.myradio.online

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class Palette(
    val background: Color,
    val panel: Color,
    val card: Color,
    val bar: Color,
    val chip: Color,
    val secondary: Color,
    val text: Color,
)

val NightPalette = Palette(
    background = Color(0xFF121212), panel = Color(0xFF242528), card = Color(0xFF343537),
    bar = Color(0xFF191A1C), chip = Color(0xFF0D0D0D), secondary = Color.LightGray, text = Color.White,
)

val DayPalette = Palette(
    background = Color(0xFFF5F5F5), panel = Color(0xFFFFFFFF), card = Color(0xFFE4E4E7),
    bar = Color(0xFFEDEDEF), chip = Color(0xFFDADCE0), secondary = Color(0xFF5F6368), text = Color(0xFF1C1B1F),
)

val LocalPalette = staticCompositionLocalOf { NightPalette }
