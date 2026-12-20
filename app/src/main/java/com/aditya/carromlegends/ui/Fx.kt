package com.aditya.carromlegends.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aditya.carromlegends.audio.AudioEngine
import com.aditya.carromlegends.audio.LocalAudio
import com.aditya.carromlegends.audio.Sfx
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class FxKind { COINS, CHEST, LEVEL_UP, CONFETTI, UNLOCK }

class FxEvent(val kind: FxKind, val text: String, val amount: Long = 0)

/** Celebration effects shown on top of any screen. They never block touches. */
@Stable
class FxState {
    var event by mutableStateOf<FxEvent?>(null)
        private set
    var startedAt by mutableStateOf(0L)
        private set

    private fun fire(e: FxEvent) { event = e; startedAt = System.nanoTime() }
    fun coins(n: Long) = fire(FxEvent(FxKind.COINS, "+$n", n))
    fun chest(n: Long) = fire(FxEvent(FxKind.CHEST, "+$n", n))
    fun levelUp(level: Int) = fire(FxEvent(FxKind.LEVEL_UP, "LEVEL $level"))
    fun victory() = fire(FxEvent(FxKind.CONFETTI, "VICTORY"))
    fun unlock(name: String) = fire(FxEvent(FxKind.UNLOCK, name))
    fun clear() { event = null }
}

val LocalFx = staticCompositionLocalOf<FxState?> { null }

private val confettiColors = listOf(Color(0xFFFF4A6A), Color(0xFFFFD36B), Color(0xFF3FE0C5), Color(0xFF8B4CE0), Color(0xFF4DA3FF), Color.White)

private fun duration(k: FxKind) = when (k) { FxKind.COINS -> 1.6; FxKind.CHEST -> 2.6; FxKind.LEVEL_UP -> 2.6; FxKind.CONFETTI -> 3.2; FxKind.UNLOCK -> 2.2 }

@Composable
fun FxOverlay(fx: FxState, audio: AudioEngine?) {
    val e = fx.event ?: return
    var t by remember(fx.startedAt) { mutableStateOf(0.0) }
    LaunchedEffect(fx.startedAt) {
        when (e.kind) {
            FxKind.COINS -> audio?.play(Sfx.COIN_COLLECT)
            FxKind.CHEST -> audio?.play(Sfx.CHEST)
            FxKind.LEVEL_UP -> audio?.play(Sfx.LEVEL_UP)
            FxKind.UNLOCK -> audio?.play(Sfx.UNLOCK)
            FxKind.CONFETTI -> {}
        }
        val start = withFrameNanos { it }
        val dur = duration(e.kind)
        while (t < dur) { withFrameNanos { now -> t = (now - start) / 1e9 } }
        fx.clear()
    }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            when (e.kind) {
                FxKind.COINS -> flyingCoins(t, 0.0, 14)
                FxKind.CHEST -> { chest(t); flyingCoins(t, 1.1, 18) }
                FxKind.LEVEL_UP -> { rings(t); confetti(t, 60) }
                FxKind.CONFETTI -> confetti(t, 90)
                FxKind.UNLOCK -> { rings(t); sparkles(t) }
            }
        }
        val show = when (e.kind) {
            FxKind.COINS -> t in 0.1..1.4
            FxKind.CHEST -> t in 1.2..2.4
            else -> t in 0.1..2.4
        }
        if (show) {
            val grow = ((t % 10.0).coerceAtMost(0.4) / 0.4).toFloat()
            Text(
                e.text, color = Palette.GoldLight, fontSize = (30 + 14 * grow).sp, fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

private fun DrawScope.coin(c: Offset, r: Float) {
    drawCircle(Palette.GoldDark, r, c)
    drawCircle(Palette.Gold, r * 0.82f, c)
    drawCircle(Palette.GoldLight, r * 0.5f, c, style = Stroke(r * 0.12f))
}

/** Coins fly from the centre to the wallet in the top-right corner along curved paths, one after another. */
private fun DrawScope.flyingCoins(t: Double, startAt: Double, n: Int) {
    val from = Offset(size.width / 2, size.height / 2)
    val to = Offset(size.width * 0.82f, size.height * 0.06f)
    for (i in 0 until n) {
        val local = (t - startAt - i * 0.05) / 0.8
        if (local < 0 || local > 1) continue
        val k = local.toFloat()
        val ease = k * k * (3 - 2 * k)
        val bend = (if (i % 2 == 0) 1 else -1) * size.width * 0.18f * sin(k * PI).toFloat()
        val p = Offset(from.x + (to.x - from.x) * ease + bend, from.y + (to.y - from.y) * ease - size.height * 0.1f * sin(k * PI).toFloat())
        coin(p, size.width * 0.03f * (1f - 0.4f * k))
    }
}

private fun DrawScope.chest(t: Double) {
    val cx = size.width / 2
    val cy = size.height * 0.52f
    val w = size.width * 0.34f
    val h = w * 0.55f
    val shake = if (t < 0.9) (sin(t * 40) * 5).toFloat() else 0f
    val open = ((t - 0.9) / 0.4).coerceIn(0.0, 1.0).toFloat()
    val x0 = cx - w / 2 + shake
    drawRoundRect(Color(0xFF7A4B2A), Offset(x0, cy), Size(w, h), CornerRadius(w * 0.06f))
    drawRect(Palette.Gold, Offset(x0, cy + h * 0.25f), Size(w, h * 0.1f))
    drawCircle(Palette.GoldLight, w * 0.05f, Offset(cx + shake, cy + h * 0.3f))
    if (open > 0.3f) drawCircle(Palette.GoldLight.copy(alpha = 0.5f * open), w * (0.3f + 0.4f * open), Offset(cx, cy))
    rotate(-70f * open, pivot = Offset(x0, cy)) {
        drawRoundRect(Color(0xFF93603A), Offset(x0, cy - h * 0.45f), Size(w, h * 0.45f), CornerRadius(w * 0.08f))
        drawRect(Palette.Gold, Offset(x0, cy - h * 0.2f), Size(w, h * 0.08f))
    }
}

private fun DrawScope.rings(t: Double) {
    val c = Offset(size.width / 2, size.height / 2)
    for (i in 0 until 3) {
        val k = ((t - i * 0.25) / 1.4).toFloat()
        if (k < 0 || k > 1) continue
        drawCircle(Palette.GoldLight.copy(alpha = 1f - k), size.width * (0.1f + 0.5f * k), c, style = Stroke(size.width * 0.012f))
    }
}

private fun DrawScope.sparkles(t: Double) {
    val c = Offset(size.width / 2, size.height / 2)
    for (i in 0 until 14) {
        val a = i * 2 * PI / 14 + t
        val d = size.width * (0.12f + 0.2f * ((t / 1.5).toFloat().coerceIn(0f, 1f)))
        drawCircle(Color.White.copy(alpha = (1.0 - t / 2.2).toFloat().coerceIn(0f, 1f)), size.width * 0.01f, c + Offset((cos(a) * d).toFloat(), (sin(a) * d).toFloat()))
    }
}

/** Deterministic falling confetti, so it looks identical every frame without storing particles. */
private fun DrawScope.confetti(t: Double, n: Int) {
    for (i in 0 until n) {
        val seed = (i * 7919 + 13) % 1000 / 1000f
        val seed2 = (i * 104729 + 7) % 1000 / 1000f
        val delay = seed2 * 0.8
        val local = (t - delay)
        if (local < 0) continue
        val x = size.width * seed + (sin(local * 3 + i) * size.width * 0.03).toFloat()
        val y = (-size.height * 0.05f + (local * size.height * (0.3 + 0.25 * seed2)).toFloat())
        if (y > size.height) continue
        val col = confettiColors[i % confettiColors.size]
        rotate((local * 300 + i * 40).toFloat(), pivot = Offset(x, y)) {
            drawRect(col, Offset(x, y), Size(size.width * 0.02f, size.width * 0.035f))
        }
    }
}
