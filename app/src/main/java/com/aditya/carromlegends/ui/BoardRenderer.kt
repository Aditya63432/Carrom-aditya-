package com.aditya.carromlegends.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.aditya.carromlegends.game.CarromMatch
import com.aditya.carromlegends.game.Phase
import com.aditya.carromlegends.physics.Body
import com.aditya.carromlegends.physics.BodyKind
import kotlin.math.cos
import kotlin.math.sin

/** What the player is currently aiming, in board coordinates. Null when not aiming. */
data class AimState(val angle: Double, val power: Double)

/** Maps board centimetres to canvas pixels. +y on the board points up the screen. */
class BoardTransform(val originX: Float, val originY: Float, val scale: Float, val half: Float) {
    fun px(x: Double): Float = originX + ((x + half) * scale).toFloat()
    fun py(y: Double): Float = originY + ((half - y) * scale).toFloat()
    fun len(v: Double): Float = (v * scale).toFloat()
    fun boardX(px: Float): Double = ((px - originX) / scale - half).toDouble()
    fun boardY(py: Float): Double = (half - (py - originY) / scale).toDouble()
}

private val Wood = Color(0xFFE9C58B)
private val WoodDark = Color(0xFFD9AE6B)
private val Frame = Color(0xFF5A3418)
private val FrameLight = Color(0xFF7A4A1E)
private val Line = Color(0xFF7B2D1F)

fun DrawScope.drawCarrom(match: CarromMatch, t: BoardTransform, aim: AimState?) {
    val cfg = match.config
    val half = cfg.half
    val frameW = t.len(5.0)
    val left = t.px(-half)
    val top = t.py(half)
    val side = t.len(cfg.boardSize)

    // frame
    drawRoundRect(
        brush = Brush.linearGradient(listOf(FrameLight, Frame)),
        topLeft = Offset(left - frameW, top - frameW),
        size = Size(side + 2 * frameW, side + 2 * frameW),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(frameW * 0.9f),
    )
    // playing surface
    drawRect(
        brush = Brush.radialGradient(listOf(Wood, WoodDark), center = Offset(left + side / 2, top + side / 2), radius = side * 0.8f),
        topLeft = Offset(left, top),
        size = Size(side, side),
    )

    val lineW = t.len(0.25).coerceAtLeast(1.5f)

    // baselines: a line with a circle at each end, for both players
    for (bottom in listOf(true, false)) {
        val y = if (bottom) -(half - cfg.baselineInset) else (half - cfg.baselineInset)
        val xl = -cfg.baselineHalfLength - cfg.strikerRadius
        val xr = cfg.baselineHalfLength + cfg.strikerRadius
        for (off in listOf(-cfg.strikerRadius * 1.0, cfg.strikerRadius * 1.0)) {
            val dy = off
            drawLine(Line, Offset(t.px(xl), t.py(y + dy)), Offset(t.px(xr), t.py(y + dy)), lineW)
        }
        drawCircle(Line, t.len(cfg.strikerRadius), Offset(t.px(xl), t.py(y)), style = Stroke(lineW))
        drawCircle(Line, t.len(cfg.strikerRadius), Offset(t.px(xr), t.py(y)), style = Stroke(lineW))
    }
    // centre circles
    drawCircle(Line, t.len(cfg.centreCircleRadius), Offset(t.px(0.0), t.py(0.0)), style = Stroke(lineW))
    drawCircle(Line, t.len(3.2), Offset(t.px(0.0), t.py(0.0)), style = Stroke(lineW))

    // pockets
    for (p in match.world.pockets) {
        drawCircle(Color(0xFF0B0907), t.len(cfg.pocketCaptureRadius + 0.2), Offset(t.px(p.first), t.py(p.second)))
        drawCircle(Color(0xFF3A2410), t.len(cfg.pocketCaptureRadius + 0.2), Offset(t.px(p.first), t.py(p.second)), style = Stroke(lineW))
    }

    // coins
    for (b in match.world.bodies) {
        if (!b.active || b.kind == BodyKind.STRIKER) continue
        drawCoin(b, t)
    }

    // aim guide and striker
    val s = match.striker
    if (s != null && s.active) {
        if (match.phase == Phase.AIMING && aim != null) drawAim(match, t, s, aim)
        drawStriker(s, t, blocked = match.phase == Phase.AIMING && match.strikerBlocked())
    }
}

private fun DrawScope.drawCoin(b: Body, t: BoardTransform) {
    val c = Offset(t.px(b.x), t.py(b.y))
    val r = t.len(b.radius)
    val (fill, edge) = when (b.kind) {
        BodyKind.WHITE -> Color(0xFFF7F2E8) to Color(0xFFB9AE98)
        BodyKind.BLACK -> Color(0xFF262321) to Color(0xFF0A0A0A)
        else -> Color(0xFFC0392B) to Color(0xFF7B1F16)
    }
    drawCircle(Color(0x44000000), r, c + Offset(r * 0.12f, r * 0.15f)) // soft shadow
    drawCircle(fill, r, c)
    drawCircle(edge, r, c, style = Stroke(r * 0.12f))
    drawCircle(edge.copy(alpha = 0.55f), r * 0.55f, c, style = Stroke(r * 0.07f))
}

private fun DrawScope.drawStriker(b: Body, t: BoardTransform, blocked: Boolean) {
    val c = Offset(t.px(b.x), t.py(b.y))
    val r = t.len(b.radius)
    drawCircle(Color(0x55000000), r, c + Offset(r * 0.1f, r * 0.14f))
    drawCircle(if (blocked) Color(0xFFD9534F) else Color(0xFF3FA7D6), r, c)
    drawCircle(Color(0xFF123B52), r, c, style = Stroke(r * 0.1f))
    drawCircle(Color.White.copy(alpha = 0.6f), r * 0.45f, c, style = Stroke(r * 0.08f))
}

private fun DrawScope.drawAim(match: CarromMatch, t: BoardTransform, s: Body, aim: AimState) {
    val dx = cos(aim.angle)
    val dy = sin(aim.angle)
    val hit = match.world.firstContact(s.x, s.y, dx, dy, s.radius, ignore = s)
    val from = Offset(t.px(s.x), t.py(s.y))
    val to = Offset(t.px(hit.x), t.py(hit.y))
    val col = Color(0xFFFFFFFF).copy(alpha = 0.85f)
    drawLine(
        col, from, to, t.len(0.35).coerceAtLeast(2f),
        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 10f)),
    )
    drawCircle(col, t.len(s.radius), to, style = Stroke(t.len(0.25).coerceAtLeast(1.5f)))
    // power bar behind the striker, opposite to the shot direction
    val len = t.len(aim.power * 14.0)
    val back = Offset(from.x - dx.toFloat() * len, from.y + dy.toFloat() * len)
    val pc = Color(
        red = (0.2f + 0.8f * aim.power.toFloat()).coerceIn(0f, 1f),
        green = (0.9f - 0.7f * aim.power.toFloat()).coerceIn(0f, 1f),
        blue = 0.2f,
    )
    drawLine(pc, from, back, t.len(1.2).coerceAtLeast(5f))
}
