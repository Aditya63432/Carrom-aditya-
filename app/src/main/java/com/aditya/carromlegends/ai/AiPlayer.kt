package com.aditya.carromlegends.ai

import com.aditya.carromlegends.game.CarromMatch
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.game.Phase
import com.aditya.carromlegends.physics.Body
import com.aditya.carromlegends.physics.BodyKind
import com.aditya.carromlegends.physics.BoardLayout
import com.aditya.carromlegends.physics.PhysicsEvent
import com.aditya.carromlegends.physics.PhysicsWorld
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

enum class AiLevel(
    val title: String,
    /** How many geometric shot ideas are tried out in simulation. More ideas means better choices. */
    val candidates: Int,
    /** Standard deviation of the aiming error in degrees, applied when the shot is actually taken. */
    val aimErrorDeg: Double,
    /** Relative error in shot power. */
    val powerError: Double,
    /** Chance that the AI ignores the best idea and plays a weaker one (a human-like slip). */
    val slipChance: Double,
) {
    EASY("Easy", 10, 5.0, 0.20, 0.35),
    MEDIUM("Medium", 28, 2.4, 0.10, 0.15),
    HARD("Hard", 60, 1.0, 0.05, 0.05),
    EXPERT("Expert", 110, 0.35, 0.025, 0.0),
}

data class AiShot(val strikerX: Double, val angle: Double, val power: Double, val expected: Double)

/**
 * The computer opponent. It plays by the same rules and the same physics as a person:
 * it proposes shots from geometry (aim the striker so the target coin travels into a pocket), then tries each
 * proposal on a copy of the real physics world and keeps the one with the best simulated outcome.
 * The chosen shot is finally taken with a human-like aiming error that depends on the level.
 * It never removes coins or awards points directly.
 */
object AiPlayer {
    private data class Idea(val x: Double, val angle: Double, val power: Double, val prior: Double)

    private class Outcome(var own: Int = 0, var opp: Int = 0, var queen: Boolean = false, var striker: Boolean = false, var white: Int = 0, var black: Int = 0)

    fun chooseShot(match: CarromMatch, level: AiLevel, rnd: Random = Random()): AiShot? {
        if (match.phase != Phase.AIMING) return null
        val cfg = match.config
        val me = match.current
        val baseY = BoardLayout.baselineY(cfg, bottom = me == com.aditya.carromlegends.game.Player.ONE)
        val coins = match.world.bodies.filter { it.active && it.kind != BodyKind.STRIKER }
        if (coins.isEmpty()) return null

        val targets = coins.filter { wants(match, it) }.ifEmpty { coins }
        val ideas = ArrayList<Idea>()

        // x positions to try along the baseline
        val xs = ArrayList<Double>()
        val n = 15
        for (i in 0 until n) xs.add(-cfg.baselineHalfLength + 2 * cfg.baselineHalfLength * i / (n - 1))
        xs.removeAll { x -> match.world.overlapsAny(x, baseY, cfg.strikerRadius, ignore = match.striker) }
        if (xs.isEmpty()) return null

        for (t in targets) {
            for ((pi, pocket) in match.world.pockets.withIndex()) {
                val tx = pocket.first - t.x
                val ty = pocket.second - t.y
                val dist = hypot(tx, ty)
                if (dist < 1e-6) continue
                val ux = tx / dist
                val uy = ty / dist
                // The striker must arrive at the "ghost" point: one touching distance behind the target, on the pocket line.
                val gx = t.x - ux * (t.radius + cfg.strikerRadius)
                val gy = t.y - uy * (t.radius + cfg.strikerRadius)
                // Is the target's way to the pocket free of other coins?
                if (!lineClear(match.world, t, t.x, t.y, ux, uy, dist, pi)) continue
                for (x in xs) {
                    val dx = gx - x
                    val dy = gy - baseY
                    val dd = hypot(dx, dy)
                    if (dd < 1e-6) continue
                    val vx = dx / dd
                    val vy = dy / dd
                    // Cut angle: 0 means a straight hit, near 90 degrees means barely touching.
                    val dotUV = (vx * ux + vy * uy).coerceIn(-1.0, 1.0)
                    val cut = acos(dotUV)
                    if (cut > 1.25) continue
                    // The path to the ghost point must be free, and it must hit the target first.
                    val c = match.world.firstContact(x, baseY, vx, vy, cfg.strikerRadius, ignore = match.striker)
                    if (c.body !== t) continue
                    val need = (dd + dist) / 120.0
                    val power = (0.35 + need).coerceIn(0.4, 1.0)
                    val prior = -cut * 2.0 - (dd + dist) * 0.01
                    ideas.add(Idea(x, atan2(vy, vx), power, prior))
                }
            }
        }
        // A few plain shots so there is always something to play.
        for (i in 0 until 6) {
            val x = xs[rnd.nextInt(xs.size)]
            val aimAt = targets[rnd.nextInt(targets.size)]
            ideas.add(Idea(x, atan2(aimAt.y - baseY, aimAt.x - x), 0.55 + 0.4 * rnd.nextDouble(), -5.0))
        }

        ideas.sortByDescending { it.prior }
        val tried = ideas.take(level.candidates)
        var best: Pair<Idea, Double>? = null
        val scored = ArrayList<Pair<Idea, Double>>()
        for (idea in tried) {
            val o = simulate(match, idea.x, baseY, idea.angle, idea.power)
            val v = value(match, o)
            scored.add(idea to v)
            if (best == null || v > best.second) best = idea to v
        }
        if (best == null) return null
        scored.sortByDescending { it.second }
        var pick = best
        if (rnd.nextDouble() < level.slipChance && scored.size > 2) {
            pick = scored[1 + rnd.nextInt(minOf(3, scored.size - 1))]
        }
        val idea = pick!!.first
        val angle = idea.angle + Math.toRadians(rnd.nextGaussian() * level.aimErrorDeg)
        val power = (idea.power * (1 + rnd.nextGaussian() * level.powerError)).coerceIn(cfg.minShotPower + 0.05, 1.0)
        return AiShot(idea.x, angle, power, pick.second)
    }

    /** True if this coin is one the player would want to pocket. */
    private fun wants(match: CarromMatch, b: Body): Boolean {
        if (match.mode != GameMode.CLASSIC) return true
        return b.kind == BodyKind.QUEEN || b.kind == match.current.coinKind
    }

    private fun lineClear(world: PhysicsWorld, target: Body, x: Double, y: Double, ux: Double, uy: Double, dist: Double, pocket: Int): Boolean {
        val c = world.firstContact(x, y, ux, uy, target.radius, ignore = target)
        if (c.body == null) return true // only a wall in the way, and the pocket sits at the wall
        return c.distance >= dist - 0.5
    }

    private fun simulate(match: CarromMatch, x: Double, y: Double, angle: Double, power: Double): Outcome {
        val cfg = match.config
        val w = match.world.copyOf()
        // copyOf copies only active bodies and the real striker too; remove any striker and add a fresh one.
        w.bodies.filter { it.kind == BodyKind.STRIKER }.forEach { w.remove(it) }
        val s = w.addBody(BodyKind.STRIKER, x, y)
        s.vx = cos(angle) * power * cfg.maxShotSpeed
        s.vy = sin(angle) * power * cfg.maxShotSpeed
        val out = Outcome()
        val me = match.current.coinKind
        val opp = match.current.other.coinKind
        var steps = 0
        val maxSteps = (14.0 / cfg.fixedStep).toInt()
        while (!w.isSettled() && steps < maxSteps) {
            w.step(cfg.fixedStep)
            steps++
            for (e in w.drainEvents()) {
                if (e !is PhysicsEvent.Pocketed) continue
                when (e.body.kind) {
                    BodyKind.STRIKER -> out.striker = true
                    BodyKind.QUEEN -> out.queen = true
                    BodyKind.WHITE -> out.white++
                    BodyKind.BLACK -> out.black++
                }
                if (e.body.kind == me) out.own++ else if (e.body.kind == opp) out.opp++
            }
        }
        return out
    }

    /** How good a simulated result is for the player to move. Higher is better. */
    private fun value(match: CarromMatch, o: Outcome): Double {
        var v = 0.0
        when (match.mode) {
            GameMode.CLASSIC -> {
                v += o.own * 10.0
                v -= o.opp * 9.0
                if (o.queen) {
                    v += if (o.own > 0 && o.opp == 0) 28.0 else if (o.opp == 0) 6.0 else -4.0
                }
                if (o.striker) v -= 40.0
                if (o.own > 0 && o.opp == 0 && !o.striker) v += 4.0 // keeps the turn
            }
            else -> {
                v += o.white * match.rules.freestyleWhitePoints + o.black * match.rules.freestyleBlackPoints
                if (o.queen) v += match.rules.freestyleQueenPoints
                if (o.striker) v -= 40.0
            }
        }
        // Prefer shots that do something over harmless ones.
        return v
    }

    @Suppress("unused")
    private fun angleDiff(a: Double, b: Double): Double {
        var d = abs(a - b) % (2 * PI)
        if (d > PI) d = 2 * PI - d
        return max(0.0, d)
    }
}
