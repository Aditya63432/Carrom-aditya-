package com.aditya.carromlegends.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aditya.carromlegends.game.GameMode

@Composable
fun MenuScreen(onPlay: (GameMode) -> Unit) {
    Box(Modifier.fillMaxSize().background(Palette.background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            Text("CARROM", fontSize = 44.sp, fontWeight = FontWeight.Black, color = Palette.GoldLight, letterSpacing = 6.sp)
            Text("LEGENDS", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Palette.Gold, letterSpacing = 10.sp)
            Text("powered by Adi", fontSize = 13.sp, color = Palette.TextSoft)
            MiniBoard(Modifier.size(150.dp))

            ModeCard("Play Carrom", "Two players, one phone. Pocket your 9 coins and the queen.", Color(0xFF1F9D6B), Color(0xFF0F5A3E)) { onPlay(GameMode.CLASSIC) }
            ModeCard("Play Freestyle", "Every coin scores. Black 10, white 20, queen 50. First to 155.", Color(0xFFF2A21F), Color(0xFFB4650A)) { onPlay(GameMode.FREESTYLE) }
            ModeCard("Practice", "Alone on the board. No turns, no penalties.", Color(0xFF3B6FD8), Color(0xFF1C3A85)) { onPlay(GameMode.PRACTICE) }

            Text("COMING NEXT", color = Palette.TextSoft, fontSize = 12.sp, letterSpacing = 3.sp, modifier = Modifier.padding(top = 6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Soon("Vs Computer", Modifier.weight(1f))
                Soon("Tournaments", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Soon("Strikers and boards", Modifier.weight(1f))
                Soon("Online play", Modifier.weight(1f))
            }
            Text("Version 0.2.0", color = Color(0x88FFFFFF), fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun ModeCard(title: String, sub: String, c1: Color, c2: Color, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(92.dp)
            .background(Brush.horizontalGradient(listOf(c1, c2)), RoundedCornerShape(18.dp))
            .border(2.dp, Palette.goldBrush, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Text(sub, color = Color(0xFFEFE6FF), fontSize = 12.sp)
        }
    }
}

@Composable
private fun Soon(text: String, modifier: Modifier) {
    Box(
        modifier.height(54.dp).background(Color(0x33FFFFFF), RoundedCornerShape(14.dp)).border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) { Text("$text\nsoon", color = Color(0xAAFFFFFF), fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
}

/** A small decorative board for the menu. */
@Composable
private fun MiniBoard(modifier: Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        drawRoundRect(Palette.Frame, Offset.Zero, Size(s, s), CornerRadius(s * 0.1f))
        drawRoundRect(Palette.goldBrush, Offset.Zero, Size(s, s), CornerRadius(s * 0.1f), style = Stroke(s * 0.02f))
        val m = s * 0.1f
        drawRect(Brush.radialGradient(listOf(Palette.Wood, Palette.WoodDark), Offset(s / 2, s / 2), s * 0.7f), Offset(m, m), Size(s - 2 * m, s - 2 * m))
        for (p in listOf(Offset(m, m), Offset(s - m, m), Offset(m, s - m), Offset(s - m, s - m))) drawCircle(Palette.Pocket, s * 0.055f, p)
        val c = Offset(s / 2, s / 2)
        drawCircle(Palette.WoodLine, s * 0.2f, c, style = Stroke(s * 0.008f))
        drawCircle(Color(0xFFC0281C), s * 0.032f, c)
        for (i in 0 until 6) {
            val a = i * Math.PI / 3
            drawCircle(if (i % 2 == 0) Color.White else Color(0xFF1B1917), s * 0.032f, c + Offset((Math.cos(a) * s * 0.068).toFloat(), (Math.sin(a) * s * 0.068).toFloat()))
        }
        drawCircle(Color(0xFFE08A1E), s * 0.04f, Offset(s / 2, s - m * 1.9f))
    }
}
