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
import com.aditya.carromlegends.catalog.Catalog
import com.aditya.carromlegends.catalog.PuckDef
import com.aditya.carromlegends.catalog.BoardDeco
import com.aditya.carromlegends.catalog.BoardDef
import com.aditya.carromlegends.catalog.StrikerDef
import com.aditya.carromlegends.catalog.StrikerEffect
import com.aditya.carromlegends.catalog.StrikerPattern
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
fun DrawScope.drawCarrom(
    match: CarromMatch, t: BoardTransform, art: BoardArt, aim: AimState?, time: Double,
    board: BoardDef, striker: StrikerDef, preview: List<com.aditya.carromlegends.game.PreviewPath>? = null, puck: PuckDef = Catalog.puck("classic"),
) {
    val frameC = Color(board.frame)
    val trim = Color(board.trim1)
    val trimDark = Color(board.trim2)
    val trimBrush = Brush.verticalGradient(listOf(lighten(trim), trim, trimDark))
    val cfg = match.config
    val half = cfg.half
    val left = t.px(-half)
    val top = t.py(half)
    val side = t.len(cfg.boardSize)
    val frameW = t.len(4.2)
    val corner = CornerRadius(frameW * 1.1f)

    // frame: dark violet body, gold outline and gold centre pieces on each side
    drawRoundRect(frameC, Offset(left - frameW, top - frameW), Size(side + 2 * frameW, side + 2 * frameW), corner)
    drawRoundRect(
        trimBrush, Offset(left - frameW, top - frameW), Size(side + 2 * frameW, side + 2 * frameW), corner,
        style = Stroke(t.len(0.9)),
    )
    val seg = t.len(24.0)
    val sw = t.len(1.1)
    drawLine(trim, Offset(left + side / 2 - seg, top - frameW * 0.55f), Offset(left + side / 2 + seg, top - frameW * 0.55f), sw, StrokeCap.Round)
    drawLine(trim, Offset(left + side / 2 - seg, top + side + frameW * 0.55f), Offset(left + side / 2 + seg, top + side + frameW * 0.55f), sw, StrokeCap.Round)
    drawLine(trim, Offset(left - frameW * 0.55f, top + side / 2 - seg), Offset(left - frameW * 0.55f, top + side / 2 + seg), sw, StrokeCap.Round)
    drawLine(trim, Offset(left + side + frameW * 0.55f, top + side / 2 - seg), Offset(left + side + frameW * 0.55f, top + side / 2 + seg), sw, StrokeCap.Round)

    // playing surface with grain
    drawRect(
        Brush.radialGradient(listOf(Color(board.surfaceA), Color(board.surfaceB)), Offset(left + side / 2, top + side / 2), side * 0.85f),
        Offset(left, top), Size(side, side),
    )
    val grainStroke = Stroke(t.len(0.12).coerceAtLeast(1f))
    for (p in art.grain) drawPath(p, Color(board.grain).copy(alpha = 0.16f), style = grainStroke)

    drawDeco(board, t, half, time)
    val lineW = t.len(0.22).coerceAtLeast(1.5f)
    val line = Color(board.lines).copy(alpha = 0.85f)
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
            drawCircle(trim, off * 0.72f, end)
            drawCircle(trimDark, off * 0.72f, end, style = Stroke(lineW * 0.8f))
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
        drawCircle(Color(board.pocketRing), r, c)
        drawCircle(trim.copy(alpha = 0.55f), r * 1.05f, c, style = Stroke(r * 0.1f))
        drawCircle(Color(0x66000000), r * 1.15f, c, style = Stroke(r * 0.18f))
    }

    for (b in match.world.bodies) {
        if (b.active && b.kind != BodyKind.STRIKER) drawCoin(b, t, puck)
    }

    val s = match.striker
    if (s != null && s.active) {
        val canAim = match.phase == Phase.AIMING
        if (canAim && aim != null) drawAim(match, t, s, aim, preview)
        drawStriker(s, t, striker, blocked = canAim && match.strikerBlocked(), glow = canAim, time = time)
    }
}

private fun DrawScope.drawCoin(b: Body, t: BoardTransform, puck: PuckDef) = drawCoinArt(b.kind, Offset(t.px(b.x), t.py(b.y)), t.len(b.radius), puck)

/** One coin with lighting. Used on the board and in previews. */
fun DrawScope.drawCoinArt(kind: BodyKind, c: Offset, r: Float, puck: PuckDef) {
    val (hi, lo, edge) = when (kind) {
        BodyKind.WHITE -> Triple(Color(puck.whiteHi), Color(puck.whiteLo), Color(puck.whiteEdge))
        BodyKind.BLACK -> Triple(Color(puck.blackHi), Color(puck.blackLo), Color(puck.blackEdge))
        else -> Triple(Color(0xFFFF7A66), Color(0xFFC0281C), Color(0xFF7B160E))
    }
    // contact shadow and soft ambient shadow
    drawCircle(Color(0x33000000), r * 1.12f, c + Offset(r * 0.18f, r * 0.26f))
    drawCircle(Color(0x66000000), r, c + Offset(r * 0.1f, r * 0.16f))
    // body with a lit top-left and dark bottom-right
    drawCircle(Brush.radialGradient(listOf(hi, lo), c - Offset(r * 0.35f, r * 0.35f), r * 1.5f), r, c)
    // raised rim, then an inner groove
    drawCircle(edge, r, c, style = Stroke(r * 0.12f))
    drawCircle(Color.White.copy(alpha = 0.22f), r * 0.9f, c, style = Stroke(r * 0.05f))
    drawCircle(edge.copy(alpha = 0.7f), r * 0.6f, c, style = Stroke(r * 0.07f))
    drawCircle(Color.Black.copy(alpha = 0.12f), r * 0.52f, c + Offset(r * 0.03f, r * 0.04f))
    drawCircle(Brush.radialGradient(listOf(hi.copy(alpha = 0.9f), lo.copy(alpha = 0f)), c - Offset(r * 0.1f, r * 0.1f), r * 0.55f), r * 0.5f, c)
    // specular highlight
    drawCircle(Color.White.copy(alpha = if (kind == BodyKind.BLACK) 0.28f else 0.6f), r * 0.17f, c - Offset(r * 0.42f, r * 0.45f))
}

private fun lighten(c: Color): Color = Color(
    (c.red + (1f - c.red) * 0.45f), (c.green + (1f - c.green) * 0.45f), (c.blue + (1f - c.blue) * 0.45f), c.alpha,
)

private fun DrawScope.drawDeco(board: BoardDef, t: BoardTransform, half: Double, time: Double) {
    val lc = Color(board.lines)
    val tc = Color(board.trim1)
    var seed = 99L
    fun rnd(): Double {
        seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
        return seed / 2147483647.0
    }
    when (board.deco) {
        BoardDeco.NONE -> {}
        BoardDeco.SKYLINE -> {
            // a city silhouette along the bottom edge and a warm sunset glow, drawn dimly so it never hides coins
            drawRect(Color(0xFFFF8A3D).copy(alpha = 0.10f), Offset(t.px(-half), t.py(-half + 22)), Size(t.len(half * 2), t.len(22.0)))
            var x = -half
            while (x < half) {
                val w = 3.0 + rnd() * 4.0
                val h = 3.0 + rnd() * 10.0
                drawRect(Color(0xFF05070F).copy(alpha = 0.35f), Offset(t.px(x), t.py(-half + h)), Size(t.len(w), t.len(h)))
                x += w + 0.6
            }
            // the gateway arch in the middle of the top edge
            drawArc(tc.copy(alpha = 0.35f), 180f, 180f, false, Offset(t.px(-6.0), t.py(half - 1.0)), Size(t.len(12.0), t.len(12.0)), style = Stroke(t.len(0.3)))
        }
        BoardDeco.MANDALA -> {
            val c = Offset(t.px(0.0), t.py(0.0))
            for (k in 1..4) drawCircle(tc.copy(alpha = 0.22f), t.len(7.0 * k), c, style = Stroke(t.len(0.18).coerceAtLeast(1f)))
            for (i in 0 until 16) {
                val a = i * PI / 8
                val p0 = Offset(c.x + (cos(a) * t.len(7.0)).toFloat(), c.y + (sin(a) * t.len(7.0)).toFloat())
                val p1 = Offset(c.x + (cos(a) * t.len(21.0)).toFloat(), c.y + (sin(a) * t.len(21.0)).toFloat())
                drawLine(tc.copy(alpha = 0.18f), p0, p1, t.len(0.16).coerceAtLeast(1f))
            }
        }
        BoardDeco.STARS -> for (i in 0 until 70) {
            val x = (rnd() * 2 - 1) * half
            val y = (rnd() * 2 - 1) * half
            val tw = (0.5 + 0.5 * sin(time * 2 + i)).toFloat()
            drawCircle(Color.White.copy(alpha = 0.15f + 0.45f * tw), t.len(0.18 + rnd() * 0.3), Offset(t.px(x), t.py(y)))
        }
        BoardDeco.EMBERS -> for (i in 0 until 34) {
            val x = (rnd() * 2 - 1) * half
            val y = (rnd() * 2 - 1) * half
            drawCircle(Color(0xFFFFD27A).copy(alpha = 0.25f), t.len(0.25 + rnd() * 0.35), Offset(t.px(x), t.py(y)))
        }
        BoardDeco.FROST -> for (i in 0 until 16) {
            val x = (rnd() * 2 - 1) * (half - 4)
            val y = (rnd() * 2 - 1) * (half - 4)
            val r = 1.2 + rnd() * 1.8
            for (k in 0 until 3) {
                val a = k * PI / 3
                drawLine(Color.White.copy(alpha = 0.5f), Offset(t.px(x - cos(a) * r), t.py(y - sin(a) * r)), Offset(t.px(x + cos(a) * r), t.py(y + sin(a) * r)), t.len(0.14).coerceAtLeast(1f))
            }
        }
        BoardDeco.NEON -> {
            for (k in 1..3) drawRect(tc.copy(alpha = 0.18f * k), Offset(t.px(-half + 2.0 * k), t.py(half - 2.0 * k)), Size(t.len((half - 2.0 * k) * 2), t.len((half - 2.0 * k) * 2)), style = Stroke(t.len(0.25)))
        }
        BoardDeco.DIAMONDS -> for (ix in -3..3) for (iy in -3..3) {
            val cx = ix * 11.0
            val cy = iy * 11.0
            val r = 4.0
            val p = Path().apply {
                moveTo(t.px(cx), t.py(cy + r)); lineTo(t.px(cx + r), t.py(cy)); lineTo(t.px(cx), t.py(cy - r)); lineTo(t.px(cx - r), t.py(cy)); close()
            }
            drawPath(p, lc.copy(alpha = 0.16f), style = Stroke(t.len(0.14).coerceAtLeast(1f)))
        }
        BoardDeco.FILIGREE -> for (sx in listOf(-1.0, 1.0)) for (sy in listOf(-1.0, 1.0)) {
            val cx = sx * (half - 3.0)
            val cy = sy * (half - 3.0)
            for (k in 1..3) drawCircle(tc.copy(alpha = 0.35f), t.len(5.0 + 2.2 * k), Offset(t.px(cx), t.py(cy)), style = Stroke(t.len(0.15).coerceAtLeast(1f)))
        }
        BoardDeco.MARBLE -> for (i in 0 until 9) {
            val p = Path()
            var x = -half
            val y0 = (rnd() * 2 - 1) * half
            val ph = rnd() * 6
            p.moveTo(t.px(x), t.py(y0))
            while (x < half) { x += 4.0; p.lineTo(t.px(x), t.py(y0 + 4 * sin(ph + x * 0.08) + 2 * sin(x * 0.21))) }
            drawPath(p, tc.copy(alpha = 0.2f), style = Stroke(t.len(0.13).coerceAtLeast(1f)))
        }
    }
}

/** Draws any striker design at [c] with radius [r]. Used on the board and in the collection previews. */
fun DrawScope.drawStrikerArt(def: StrikerDef, c: Offset, r: Float, time: Double) {
    val c1 = Color(def.c1); val c2 = Color(def.c2); val c3 = Color(def.c3)
    when (def.effect) {
        StrikerEffect.GLOW -> drawCircle(c2.copy(alpha = 0.28f), r * 1.35f, c)
        StrikerEffect.FLAMES -> for (i in 0 until 8) {
            val a = i * PI / 4 + time * 1.5
            val len = r * (1.25f + 0.2f * sin(time * 6 + i).toFloat())
            drawCircle(Color(0xFFFFA43A).copy(alpha = 0.45f), r * 0.28f, c + Offset((cos(a) * len).toFloat(), (sin(a) * len).toFloat()))
        }
        StrikerEffect.SPARKS -> for (i in 0 until 6) {
            val a = i * PI / 3 + time * 2
            drawCircle(Color.White.copy(alpha = 0.7f), r * 0.09f, c + Offset((cos(a) * r * 1.25).toFloat(), (sin(a) * r * 1.25).toFloat()))
        }
        StrikerEffect.TRAIL -> drawCircle(c2.copy(alpha = 0.18f), r * 1.5f, c)
        StrikerEffect.NONE -> {}
    }
    drawCircle(Color(0x66000000), r, c + Offset(r * 0.12f, r * 0.18f))
    drawCircle(Brush.radialGradient(listOf(c1, c2, c3), c - Offset(r * 0.25f, r * 0.25f), r * 1.4f), r, c)
    drawCircle(c3, r, c, style = Stroke(r * 0.1f))
    val mark = c3.copy(alpha = 0.7f)
    val w = r * 0.07f
    fun pt(a: Double, k: Double) = c + Offset((cos(a) * r * k).toFloat(), (sin(a) * r * k).toFloat())
    when (def.pattern) {
        StrikerPattern.PLAIN -> {}
        StrikerPattern.RINGS -> { drawCircle(mark, r * 0.7f, c, style = Stroke(w)); drawCircle(mark, r * 0.45f, c, style = Stroke(w)) }
        StrikerPattern.SPOKES -> for (i in 0 until 6) { val a = i * PI / 3; drawLine(mark, pt(a, 0.25), pt(a, 0.85), w) }
        StrikerPattern.STAR -> for (i in 0 until 5) { val a = -PI / 2 + i * 2 * PI / 5; val b = a + 4 * PI / 5; drawLine(mark, pt(a, 0.8), pt(b, 0.8), w) }
        StrikerPattern.DIAMOND -> { val p = Path().apply { moveTo(pt(-PI / 2, 0.8).x, pt(-PI / 2, 0.8).y); lineTo(pt(0.0, 0.8).x, pt(0.0, 0.8).y); lineTo(pt(PI / 2, 0.8).x, pt(PI / 2, 0.8).y); lineTo(pt(PI, 0.8).x, pt(PI, 0.8).y); close() }; drawPath(p, mark, style = Stroke(w)) }
        StrikerPattern.FLAME -> for (i in 0 until 8) { val a = i * PI / 4; drawLine(mark, pt(a, 0.35), pt(a + 0.35, 0.85), w) }
        StrikerPattern.SNOW -> for (i in 0 until 3) { val a = i * PI / 3; drawLine(mark, pt(a, 0.85), pt(a + PI, 0.85), w) }
        StrikerPattern.BOLT -> { val p = Path().apply { moveTo(c.x + r * 0.15f, c.y - r * 0.75f); lineTo(c.x - r * 0.3f, c.y + r * 0.05f); lineTo(c.x + r * 0.05f, c.y + r * 0.05f); lineTo(c.x - r * 0.15f, c.y + r * 0.75f); lineTo(c.x + r * 0.35f, c.y - r * 0.1f); lineTo(c.x, c.y - r * 0.1f); close() }; drawPath(p, mark) }
        StrikerPattern.SWIRL -> for (k in 0 until 3) drawArc(mark, k * 120f + (time * 20).toFloat(), 80f, false, c - Offset(r * (0.8f - k * 0.18f), r * (0.8f - k * 0.18f)), Size(r * 2 * (0.8f - k * 0.18f), r * 2 * (0.8f - k * 0.18f)), style = Stroke(w))
        StrikerPattern.SCALES -> for (i in 0 until 3) for (j in -1..1) drawCircle(mark, r * 0.2f, c + Offset(j * r * 0.4f, (i - 1) * r * 0.4f), style = Stroke(w))
    }
    drawCircle(Color.White.copy(alpha = 0.85f), r * 0.2f, c)
    drawCircle(Color.White.copy(alpha = 0.35f), r * 0.16f, c - Offset(r * 0.42f, r * 0.42f))
}

private fun DrawScope.drawStriker(b: Body, t: BoardTransform, def: StrikerDef, blocked: Boolean, glow: Boolean, time: Double) {
    val c = Offset(t.px(b.x), t.py(b.y))
    val r = t.len(b.radius)
    if (glow) {
        val pulse = (0.5 + 0.5 * sin(time * 4.0)).toFloat()
        val col = if (blocked) Color(0xFFFF5A5A) else Palette.Teal
        drawCircle(col.copy(alpha = 0.18f + 0.15f * pulse), r * (1.45f + 0.12f * pulse), c)
        drawCircle(col.copy(alpha = 0.9f), r * 1.2f, c, style = Stroke(r * 0.1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(r * 0.35f, r * 0.2f))))
    }
    drawStrikerArt(def, c, r, time)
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

private fun DrawScope.drawAim(match: CarromMatch, t: BoardTransform, s: Body, aim: AimState, preview: List<com.aditya.carromlegends.game.PreviewPath>?) {
    val dx = cos(aim.angle)
    val dy = sin(aim.angle)
    val dot = t.len(0.28).coerceAtLeast(2f)
    val gap = dot * 3.4f
    val white = Color.White.copy(alpha = 0.9f)

    // power arrow in front of the striker: longer and redder with more power
    val arrowLen = s.radius + 3.0 + aim.power * 12.0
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

    // Predicted paths come from the real physics engine (a copy of the board is played forward for under a second).
    if (preview != null) {
        for (path in preview) {
            val pts = path.points
            val colr = if (path.isStriker) white else Color(0xFFFFD36B)
            var carried = 0f
            for (k in 1 until pts.size) {
                val a = Offset(t.px(pts[k - 1].first), t.py(pts[k - 1].second))
                val b = Offset(t.px(pts[k].first), t.py(pts[k].second))
                val d = hypot(b.x - a.x, b.y - a.y)
                if (d < 0.5f) continue
                var pos = carried
                while (pos < d) {
                    val f = pos / d
                    val fade = 1f - 0.7f * (k.toFloat() / pts.size)
                    drawCircle(colr.copy(alpha = 0.9f * fade), dot, Offset(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f))
                    pos += gap
                }
                carried = pos - d
            }
            val last = pts.last()
            if (path.isStriker) drawCircle(white.copy(alpha = 0.7f), t.len(s.radius), Offset(t.px(last.first), t.py(last.second)), style = Stroke(t.len(0.2).coerceAtLeast(1.5f)))
            if (path.pocketed) drawCircle(Palette.Teal, t.len(1.2), Offset(t.px(last.first), t.py(last.second)), style = Stroke(t.len(0.3).coerceAtLeast(2f)))
        }
    }
}
