package com.aditya.carromlegends.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.aditya.carromlegends.game.CarromMatch
import com.aditya.carromlegends.game.Phase
import com.aditya.carromlegends.physics.Body
import com.aditya.carromlegends.physics.BodyKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** What the player is currently aiming, in board coordinates. */
data class AimState(val angle: Double, val power: Double)

/** Maps board centimetres to canvas pixels. +y on the board points up the screen. */
class BoardTransform(val originX: Float, val originY: Float, val scale: Float, val half: Float) {
    fun px(x: Double): Float = originX + ((x + half) * scale).toFloat()
    fun py(y: Double): Float = originY + ((half - y) * scale).toFloat()
    fun len(v: Double): Float = (v * scale).toFloat()
    fun boardX(px: Float): Double = ((px - originX) / scale - half).toDouble()
    fun boardY(py: Float): Double = (half - (py - originY) / scale).toDouble()
}

/** Wood grain lines, built once per board size because they never change. */
class BoardArt(t: BoardTransform, boardSize: Double) {
    val grain: List<Path>

    init {
        val half = boardSize / 2
        val paths = ArrayList<Path>()
        // Deterministic pseudo-random wiggles so the grain looks natural but is identical every frame.
        var seed = 7L
        fun rnd(): Double {
            seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
            return seed / 2147483647.0
        }
        for (i in 0 until 26) {
            val y0 = -half + boardSize * (i + 0.5) / 26
            val amp = 0.8 + rnd() * 2.2
            val ph = rnd() * 2 * PI
            val freq = 0.04 + rnd() * 0.05
            val p = Path()
            var x = -half
            p.moveTo(t.px(x), t.py(y0 + amp * sin(ph)))
            while (x < half) {
                x += 3.0
                p.lineTo(t.px(x), t.py(y0 + amp * sin(ph + x * freq * 2 * PI)))
            }
            paths.add(p)
        }
        grain = paths
    }
}

/** [time] is in seconds and only drives small animations such as the striker glow. */
fun DrawScope.drawCarrom(match: CarromMatch, t: BoardTransform, art: BoardArt, aim: AimState?, time: Double) {
    val cfg = match.config
    val half = cfg.half
    val left = t.px(-half)
    val top = t.py(half)
    val side = t.len(cfg.boardSize)
    val frameW = t.len(4.2)
    val corner = CornerRadius(frameW * 1.1f)

    // frame: dark violet body, gold outline and gold centre pieces on each side
    drawRoundRect(Palette.Frame, Offset(left - frameW, top - frameW), Size(side + 2 * frameW, side + 2 * frameW), corner)
    drawRoundRect(
        Palette.goldBrush, Offset(left - frameW, top - frameW), Size(side + 2 * frameW, side + 2 * frameW), corner,
        style = Stroke(t.len(0.9)),
    )
    val seg = t.len(24.0)
    val sw = t.len(1.1)
    drawLine(Palette.Gold, Offset(left + side / 2 - seg, top - frameW * 0.55f), Offset(left + side / 2 + seg, top - frameW * 0.55f), sw, StrokeCap.Round)
    drawLine(Palette.Gold, Offset(left + side / 2 - seg, top + side + frameW * 0.55f), Offset(left + side / 2 + seg, top + side + frameW * 0.55f), sw, StrokeCap.Round)
    drawLine(Palette.Gold, Offset(left - frameW * 0.55f, top + side / 2 - seg), Offset(left - frameW * 0.55f, top + side / 2 + seg), sw, StrokeCap.Round)
    drawLine(Palette.Gold, Offset(left + side + frameW * 0.55f, top + side / 2 - seg), Offset(left + side + frameW * 0.55f, top + side / 2 + seg), sw, StrokeCap.Round)

    // playing surface with grain
    drawRect(
        Brush.radialGradient(listOf(Palette.Wood, Palette.WoodDark), Offset(left + side / 2, top + side / 2), side * 0.85f),
        Offset(left, top), Size(side, side),
    )
    val grainStroke = Stroke(t.len(0.12).coerceAtLeast(1f))
    for (p in art.grain) drawPath(p, Palette.WoodLine.copy(alpha = 0.16f), style = grainStroke)

    val lineW = t.len(0.22).coerceAtLeast(1.5f)
    val line = Palette.WoodLine.copy(alpha = 0.85f)
    val inset = cfg.baselineInset
    val bl = cfg.baselineHalfLength
    val sr = cfg.strikerRadius

    // four baselines (only the top and bottom ones are played on), each a pill with gold end discs
    for (k in 0 until 4) {
        val horizontal = k < 2
        val sign = if (k % 2 == 0) -1.0 else 1.0
        val c = (half - inset) * sign
        val a = if (horizontal) Offset(t.px(-bl), t.py(c)) else Offset(t.px(c), t.py(-bl))
        val b = if (horizontal) Offset(t.px(bl), t.py(c)) else Offset(t.px(c), t.py(bl))
        val off = t.len(sr)
        if (horizontal) {
            drawLine(line, a + Offset(0f, -off), b + Offset(0f, -off), lineW)
            drawLine(line, a + Offset(0f, off), b + Offset(0f, off), lineW)
        } else {
            drawLine(line, a + Offset(-off, 0f), b + Offset(-off, 0f), lineW)
            drawLine(line, a + Offset(off, 0f), b + Offset(off, 0f), lineW)
        }
        for (end in listOf(a, b)) {
            drawCircle(line, off, end, style = Stroke(lineW))
            drawCircle(Palette.Gold, off * 0.72f, end)
            drawCircle(Palette.GoldDark, off * 0.72f, end, style = Stroke(lineW * 0.8f))
        }
    }

    // corner arrows: a diagonal line from a small square to a ring
    for (sx in listOf(-1.0, 1.0)) for (sy in listOf(-1.0, 1.0)) {
        val a = Offset(t.px(sx * (half - 5.2)), t.py(sy * (half - 5.2)))
        val b = Offset(t.px(sx * (half - 17.0)), t.py(sy * (half - 17.0)))
        drawLine(line, a, b, lineW)
        drawRect(line, a - Offset(t.len(0.7), t.len(0.7)), Size(t.len(1.4), t.len(1.4)))
        drawCircle(line, t.len(1.8), b, style = Stroke(lineW))
    }

    // centre rings
    val cc = Offset(t.px(0.0), t.py(0.0))
    drawCircle(line, t.len(cfg.centreCircleRadius), cc, style = Stroke(lineW))
    drawCircle(line.copy(alpha = 0.5f), t.len(cfg.centreCircleRadius * 0.62), cc, style = Stroke(lineW))
    drawCircle(line, t.len(3.2), cc, style = Stroke(lineW))
    for (i in 0 until 12) {
        val a = i * PI / 6
        drawLine(
            line.copy(alpha = 0.5f),
            cc + Offset((cos(a) * t.len(3.2)).toFloat(), (sin(a) * t.len(3.2)).toFloat()),
            cc + Offset((cos(a) * t.len(cfg.centreCircleRadius)).toFloat(), (sin(a) * t.len(cfg.centreCircleRadius)).toFloat()),
            lineW * 0.7f,
        )
    }

    // pockets
    for (p in match.world.pockets) {
        val c = Offset(t.px(p.first), t.py(p.second))
        val r = t.len(cfg.pocketCaptureRadius + 0.3)
        drawCircle(Palette.Pocket, r, c)
        drawCircle(Color(0x66000000), r * 1.15f, c, style = Stroke(r * 0.18f))
    }

    for (b in match.world.bodies) {
        if (b.active && b.kind != BodyKind.STRIKER) drawCoin(b, t)
    }

    val s = match.striker
    if (s != null && s.active) {
        val canAim = match.phase == Phase.AIMING
        if (canAim && aim != null) drawAim(match, t, s, aim)
        drawStriker(s, t, blocked = canAim && match.strikerBlocked(), glow = canAim, time = time)
    }
}

private fun DrawScope.drawCoin(b: Body, t: BoardTransform) {
    val c = Offset(t.px(b.x), t.py(b.y))
    val r = t.len(b.radius)
    val (hi, lo, edge) = when (b.kind) {
        BodyKind.WHITE -> Triple(Color(0xFFFFFFFF), Color(0xFFE2D8C4), Color(0xFFA89C84))
        BodyKind.BLACK -> Triple(Color(0xFF4A4642), Color(0xFF161412), Color(0xFF000000))
        else -> Triple(Color(0xFFFF7A66), Color(0xFFC0281C), Color(0xFF7B160E))
    }
    drawCircle(Color(0x55000000), r, c + Offset(r * 0.14f, r * 0.2f))
    drawCircle(Brush.radialGradient(listOf(hi, lo), c - Offset(r * 0.3f, r * 0.3f), r * 1.4f), r, c)
    drawCircle(edge, r, c, style = Stroke(r * 0.1f))
    drawCircle(edge.copy(alpha = 0.5f), r * 0.58f, c, style = Stroke(r * 0.07f))
    drawCircle(Color.White.copy(alpha = if (b.kind == BodyKind.BLACK) 0.18f else 0.45f), r * 0.2f, c - Offset(r * 0.4f, r * 0.4f))
}

private fun DrawScope.drawStriker(b: Body, t: BoardTransform, blocked: Boolean, glow: Boolean, time: Double) {
    val c = Offset(t.px(b.x), t.py(b.y))
    val r = t.len(b.radius)
    if (glow) {
        val pulse = (0.5 + 0.5 * sin(time * 4.0)).toFloat()
        val col = if (blocked) Color(0xFFFF5A5A) else Palette.Teal
        drawCircle(col.copy(alpha = 0.18f + 0.15f * pulse), r * (1.45f + 0.12f * pulse), c)
        drawCircle(col.copy(alpha = 0.9f), r * 1.2f, c, style = Stroke(r * 0.1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(r * 0.35f, r * 0.2f))))
    }
    drawCircle(Color(0x66000000), r, c + Offset(r * 0.12f, r * 0.18f))
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF0B0), Color(0xFFE08A1E), Color(0xFF8A3E0A)), c - Offset(r * 0.25f, r * 0.25f), r * 1.4f), r, c)
    drawCircle(Color(0xFF5A2706), r, c, style = Stroke(r * 0.1f))
    for (i in 0 until 6) {
        val a = i * PI / 3 + time * 0.0
        drawLine(
            Color(0xFF5A2706).copy(alpha = 0.6f),
            c + Offset((cos(a) * r * 0.25).toFloat(), (sin(a) * r * 0.25).toFloat()),
            c + Offset((cos(a) * r * 0.85).toFloat(), (sin(a) * r * 0.85).toFloat()),
            r * 0.06f,
        )
    }
    drawCircle(Color(0xFFFFE9A8), r * 0.22f, c)
}

private fun DrawScope.dots(from: Offset, to: Offset, color: Color, dot: Float, gap: Float) {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val d = hypot(dx, dy)
    if (d < 1f) return
    var k = 0f
    while (k < d) {
        drawCircle(color, dot, Offset(from.x + dx * k / d, from.y + dy * k / d))
        k += gap
    }
}

private fun DrawScope.drawAim(match: CarromMatch, t: BoardTransform, s: Body, aim: AimState) {
    val dx = cos(aim.angle)
    val dy = sin(aim.angle)
    val dot = t.len(0.28).coerceAtLeast(2f)
    val gap = dot * 3.4f
    val white = Color.White.copy(alpha = 0.9f)

    // power arrow in front of the striker: longer and redder with more power
    val arrowLen = s.radius + 3.0 + aim.power * 12.0
    val from = Offset(t.px(s.x), t.py(s.y))
    val tip = Offset(t.px(s.x + dx * arrowLen), t.py(s.y + dy * arrowLen))
    val p = aim.power.toFloat()
    val col = Color(1f, (0.85f - 0.55f * p).coerceIn(0f, 1f), 0.15f)
    val start = Offset(t.px(s.x + dx * (s.radius + 0.8)), t.py(s.y + dy * (s.radius + 0.8)))
    drawLine(col, start, tip, t.len(1.3).coerceAtLeast(6f), StrokeCap.Round)
    val head = t.len(2.2)
    val ang = Math.atan2((tip.y - start.y).toDouble(), (tip.x - start.x).toDouble())
    val h = Path().apply {
        moveTo(tip.x + (cos(ang) * head).toFloat(), tip.y + (sin(ang) * head).toFloat())
        lineTo(tip.x + (cos(ang + 2.4) * head).toFloat(), tip.y + (sin(ang + 2.4) * head).toFloat())
        lineTo(tip.x + (cos(ang - 2.4) * head).toFloat(), tip.y + (sin(ang - 2.4) * head).toFloat())
        close()
    }
    drawPath(h, col)

    // trajectory: dotted line to the first contact, one wall bounce at most, then the predicted split of the hit
    var sx = s.x
    var sy = s.y
    var ddx = dx
    var ddy = dy
    var hit = match.world.firstContact(sx, sy, ddx, ddy, s.radius, ignore = s)
    dots(tip, Offset(t.px(hit.x), t.py(hit.y)), white, dot, gap)
    if (hit.body == null) {
        // bounce off the wall and look once more
        val lim = match.config.half - s.radius
        if (kotlin.math.abs(hit.x) >= lim - 1e-6) ddx = -ddx
        if (kotlin.math.abs(hit.y) >= lim - 1e-6) ddy = -ddy
        sx = hit.x; sy = hit.y
        val hit2 = match.world.firstContact(sx, sy, ddx, ddy, s.radius, ignore = s)
        dots(Offset(t.px(sx), t.py(sy)), Offset(t.px(hit2.x), t.py(hit2.y)), white.copy(alpha = 0.55f), dot, gap)
        hit = hit2
        sx = hit2.x; sy = hit2.y
    }
    val end = Offset(t.px(hit.x), t.py(hit.y))
    drawCircle(white, t.len(s.radius), end, style = Stroke(t.len(0.2).coerceAtLeast(1.5f)))
    val target = hit.body
    if (target != null) {
        // After impact the coin leaves along the line between the centres, the striker slides off at right angles to it.
        val nx = target.x - hit.x
        val ny = target.y - hit.y
        val nl = hypot(nx, ny)
        if (nl > 1e-6) {
            val ux = nx / nl
            val uy = ny / nl
            val cFrom = Offset(t.px(target.x), t.py(target.y))
            dots(cFrom, Offset(t.px(target.x + ux * 9.0), t.py(target.y + uy * 9.0)), Color(0xFFFFD36B), dot, gap)
            val dotp = ddx * ux + ddy * uy
            val tx = ddx - dotp * ux
            val ty = ddy - dotp * uy
            val tl = hypot(tx, ty)
            if (tl > 0.05) {
                dots(end, Offset(t.px(hit.x + tx / tl * 6.0), t.py(hit.y + ty / tl * 6.0)), white.copy(alpha = 0.5f), dot, gap)
            }
        }
    }
}
