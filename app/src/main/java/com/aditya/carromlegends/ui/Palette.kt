package com.aditya.carromlegends.ui

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** One place for the look of the game: deep violet backgrounds, gold trim, warm wood. All original art, drawn in code. */
object Palette {
    val BgTop = Color(0xFF2B0C5E)
    val BgMid = Color(0xFF4A1596)
    val BgBottom = Color(0xFF2A0A58)
    val Gold = Color(0xFFF6BD3C)
    val GoldDark = Color(0xFFB9761A)
    val GoldLight = Color(0xFFFFE08A)
    val Wood = Color(0xFFD8B07A)
    val WoodDark = Color(0xFFB88A55)
    val WoodLine = Color(0xFF7A4B2A)
    val Frame = Color(0xFF3A1B6E)
    val Pocket = Color(0xFF0B0713)
    val Teal = Color(0xFF3FE0C5)
    val Panel = Color(0xCC1B0A3D)
    val TextSoft = Color(0xFFD9CBF2)

    val background: Brush = Brush.verticalGradient(listOf(BgTop, BgMid, BgBottom))
    val goldBrush: Brush = Brush.verticalGradient(listOf(GoldLight, Gold, GoldDark))
}
