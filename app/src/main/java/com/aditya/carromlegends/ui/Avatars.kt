package com.aditya.carromlegends.ui

import androidx.compose.ui.graphics.Color

/** Eight avatar colour styles. The save stores only the index. */
object Avatars {
    val styles: List<Pair<Color, Color>> = listOf(
        Color(0xFF3FA7D6) to Color(0xFF1B4F8A),
        Color(0xFFE0568A) to Color(0xFF8A1B52),
        Color(0xFF3FD69B) to Color(0xFF0F6B4A),
        Color(0xFFF2A21F) to Color(0xFFB4650A),
        Color(0xFF8B4CE0) to Color(0xFF4A218F),
        Color(0xFFFF6A5A) to Color(0xFFA11F10),
        Color(0xFF3FE0C5) to Color(0xFF127A6B),
        Color(0xFFC59A1E) to Color(0xFF5A3E04),
    )
    fun colors(index: Int): List<Color> = styles[index.mod(styles.size)].let { listOf(it.first, it.second) }
}
