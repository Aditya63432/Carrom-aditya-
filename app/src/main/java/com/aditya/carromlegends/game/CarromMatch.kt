package com.aditya.carromlegends.game

import com.aditya.carromlegends.physics.Body
import com.aditya.carromlegends.physics.BodyKind
import com.aditya.carromlegends.physics.BoardLayout
import com.aditya.carromlegends.physics.PhysicsConfig
import com.aditya.carromlegends.physics.PhysicsEvent
import com.aditya.carromlegends.physics.PhysicsWorld
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class Player(val coinKind: BodyKind, val label: String) {
    ONE(BodyKind.WHITE, "Player 1"),
    TWO(BodyKind.BLACK, "Player 2");

    val other: Player get() = if (this == ONE) TWO else ONE
}

enum class Phase { AIMING, SIMULATING, GAME_OVER }

enum class GameMode(val title: String) {
    /** Own colour only, queen scores, striker foul returns a coin. (Full queen-cover rules arrive in Phase 2.) */
    CLASSIC("Carrom"),
    /** Every coin scores for whoever pockets it, and you keep playing while you score. First to the target wins. */
    FREESTYLE("Freestyle"),
    /** One player, no turns, no penalties. For aiming practice. */
    PRACTICE("Practice"),
}

/** Point values and limits. Change these to rebalance modes without touching the match logic. */
data class GameRules(
    val classicQueenPoints: Int = 3,
    val freestyleBlackPoints: Int = 10,
    val freestyleWhitePoints: Int = 20,
    val freestyleQueenPoints: Int = 50,
    val freestyleTarget: Int = 155,
    val freestyleFoulPenalty: Int = 10,
    val practiceCoinPoints: Int = 1,
    val practiceQueenPoints: Int = 3,
)

/** What the rules concluded after a shot came to rest. The UI shows [message]. */
/** A predicted path of one body, in board cm. [pocketed] = it ends in a pocket. */
class PreviewPath(val kind: com.aditya.carromlegends.physics.BodyKind, val isStriker: Boolean, val points: List<Pair<Double, Double>>, val pocketed: Boolean)

data class ShotResult(
    val shooter: Player,
    val pocketedOwn: Int,
    val pocketedOpponent: Int,
    val queenPocketed: Boolean,
    val foul: Boolean,
    val message: String,
)

/**
 * One local two-player match. It owns the physics world and applies the rules.
 *
 * Phase 1 rules (the full queen-cover and foul rules arrive in Phase 2):
 *  - Player 1 plays white, Player 2 plays black. Player 1 sits at the bottom of the screen.
 *  - Pocketing your own coin scores 1 and gives another turn. The queen scores 3 and also gives another turn.
 *  - Pocketing an opponent coin scores 1 for the opponent and ends your turn.
 *  - Pocketing the striker is a foul: the turn passes, and one of your earlier coins returns to the centre.
 *  - You win by pocketing all nine of your coins.
 */
class CarromMatch(
    val config: PhysicsConfig = PhysicsConfig(),
    val mode: GameMode = GameMode.CLASSIC,
    val rules: GameRules = GameRules(),
) {
    val world = PhysicsWorld(config)

    var phase: Phase = Phase.AIMING
        private set
    var current: Player = Player.ONE
        private set
    var winner: Player? = null
        private set
    var lastResult: ShotResult? = null
        private set
    var shotCount: Int = 0
        private set

    /** Player who pocketed the queen and still has to cover it with one of their own coins on the next shot. */
    var queenPendingFor: Player? = null
        private set
    /** Player who pocketed and covered the queen. */
    var queenCoveredBy: Player? = null
        private set

    private val scores = IntArray(2)
    /** How many coins of each colour each player has pocketed (own colour only), used to return coins after a foul. */
    private val ownPocketed = IntArray(2)

    var striker: Body? = null
        private set
    var strikerX: Double = 0.0
        private set

    private var accumulator = 0.0
    private var shotTime = 0.0
    private val shotEvents = ArrayList<PhysicsEvent>()
    private val pending = ArrayList<PhysicsEvent>()

    init {
        restart()
    }

    fun score(p: Player): Int = scores[p.ordinal]

    fun coinsLeft(p: Player): Int = world.bodies.count { it.active && it.kind == p.coinKind }

    fun queenOnBoard(): Boolean = world.bodies.any { it.active && it.kind == BodyKind.QUEEN }

    fun restart() {
        world.clear()
        for (c in BoardLayout.initialCoins(config)) world.addBody(c.kind, c.x, c.y)
        scores.fill(0)
        ownPocketed.fill(0)
        current = Player.ONE
        winner = null
        lastResult = null
        shotCount = 0
        queenPendingFor = null
        queenCoveredBy = null
        accumulator = 0.0
        shotTime = 0.0
        shotEvents.clear()
        pending.clear()
        phase = Phase.AIMING
        strikerX = 0.0
        spawnStriker()
    }

    private fun baselineY(p: Player): Double = BoardLayout.baselineY(config, bottom = p == Player.ONE)

    private fun spawnStriker() {
        striker?.let { world.remove(it) }
        striker = world.addBody(BodyKind.STRIKER, strikerX, baselineY(current))
    }

    /** True if the striker can legally sit at [x] on the current baseline. */
    fun canPlaceStriker(x: Double): Boolean {
        if (phase != Phase.AIMING) return false
        if (x < -config.baselineHalfLength - 1e-9 || x > config.baselineHalfLength + 1e-9) return false
        return !world.overlapsAny(x, baselineY(current), config.strikerRadius, ignore = striker)
    }

    /** Moves the striker along the baseline. Returns false (and leaves it where it was) if the spot is blocked. */
    fun placeStriker(x: Double): Boolean {
        val clamped = x.coerceIn(-config.baselineHalfLength, config.baselineHalfLength)
        if (phase != Phase.AIMING) return false
        val s = striker ?: return false
        strikerX = clamped
        s.x = clamped
        s.y = baselineY(current)
        return !world.overlapsAny(clamped, s.y, config.strikerRadius, ignore = s)
    }

    fun strikerBlocked(): Boolean {
        val s = striker ?: return true
        return world.overlapsAny(s.x, s.y, s.radius, ignore = s)
    }

    /**
     * Fires the striker. [angleRad] is the direction in board coordinates (0 = right, pi/2 = up the screen)
     * and [power] runs from 0 to 1. Returns false if the shot is not allowed right now.
     */
    /** Small casual-play bonus from the equipped striker for Player 1 (1.0 = none). Online and ranked play will keep this at 1.0. */
    var playerOneSpeedScale: Double = 1.0

    fun shoot(angleRad: Double, power: Double): Boolean {
        if (phase != Phase.AIMING) return false
        if (power.isNaN() || angleRad.isNaN() || power < config.minShotPower) return false
        val s = striker ?: return false
        if (strikerBlocked()) return false
        val p = power.coerceIn(0.0, 1.0)
        val speed = p * config.maxShotSpeed * (if (current == Player.ONE) playerOneSpeedScale else 1.0)
        s.vx = cos(angleRad) * speed
        s.vy = sin(angleRad) * speed
        phase = Phase.SIMULATING
        shotTime = 0.0
        accumulator = 0.0
        shotEvents.clear()
        shotCount++
        return true
    }

    /**
     * Runs the shot on a copy of the real physics for [seconds] and returns where each moving body goes.
     * This is the real engine, not a drawing trick, so the guide shows what will actually happen.
     */
    fun previewShot(angleRad: Double, power: Double, seconds: Double = 0.9): List<PreviewPath> {
        val s = striker ?: return emptyList()
        if (phase != Phase.AIMING || power < config.minShotPower || angleRad.isNaN()) return emptyList()
        val active = world.bodies.filter { it.active }
        val idx = active.indexOf(s)
        if (idx < 0) return emptyList()
        val copy = world.copyOf()
        val bs = copy.bodies
        if (idx !in bs.indices) return emptyList()
        val p = power.coerceIn(0.0, 1.0)
        val sp = p * config.maxShotSpeed * (if (current == Player.ONE) playerOneSpeedScale else 1.0)
        bs[idx].vx = cos(angleRad) * sp
        bs[idx].vy = sin(angleRad) * sp
        val paths = bs.map { ArrayList<Pair<Double, Double>>().also { l -> l.add(it.x to it.y) } }
        var t = 0.0
        var next = 0.02
        while (t < seconds) {
            copy.step(config.fixedStep)
            t += config.fixedStep
            if (t >= next) {
                next += 0.02
                for (i in bs.indices) if (bs[i].active) paths[i].add(bs[i].x to bs[i].y)
            }
        }
        val out = ArrayList<PreviewPath>()
        for (i in bs.indices) {
            val pts = paths[i]
            val moved = pts.size > 1 && (Math.hypot(pts.last().first - pts[0].first, pts.last().second - pts[0].second) > 0.8)
            if (moved) out.add(PreviewPath(bs[i].kind, i == idx, pts, !bs[i].active))
        }
        return out
    }

    /** Convenience for the UI: aim from the striker towards ([tx], [ty]). */
    fun angleTo(tx: Double, ty: Double): Double {
        val s = striker ?: return 0.0
        return atan2(ty - s.y, tx - s.x)
    }

    /**
     * Advances the game by [dtSeconds] of real time using fixed physics steps.
     * Returns the physics events that happened (for sound and effects).
     */
    fun update(dtSeconds: Double): List<PhysicsEvent> {
        if (phase != Phase.SIMULATING) return emptyList()
        accumulator += dtSeconds.coerceIn(0.0, 0.1)
        val out = ArrayList<PhysicsEvent>()
        while (accumulator >= config.fixedStep && phase == Phase.SIMULATING) {
            world.step(config.fixedStep)
            accumulator -= config.fixedStep
            shotTime += config.fixedStep
            val ev = world.drainEvents()
            out.addAll(ev)
            shotEvents.addAll(ev)
            if (world.isSettled()) {
                resolveShot()
            } else if (shotTime > config.maxShotSeconds) {
                world.stopAll()
                resolveShot()
            }
        }
        return out
    }

    private fun resolveShot() {
        val shooter = current
        val me = shooter.coinKind
        val opp = shooter.other.coinKind
        var own = 0
        var opponent = 0
        var queen = false
        var foul = false
        var whites = 0
        var blacks = 0
        for (e in shotEvents) {
            if (e !is PhysicsEvent.Pocketed) continue
            when (e.body.kind) {
                BodyKind.STRIKER -> foul = true
                BodyKind.QUEEN -> queen = true
                BodyKind.WHITE -> whites++
                BodyKind.BLACK -> blacks++
            }
            when (e.body.kind) {
                me -> own++
                opp -> opponent++
                else -> Unit
            }
        }
        shotEvents.clear()

        var gained = 0
        var returned = false
        var queenNote = ""
        val keepTurn: Boolean
        when (mode) {
            GameMode.CLASSIC -> {
                scores[shooter.other.ordinal] += opponent
                scores[shooter.ordinal] += own
                ownPocketed[shooter.ordinal] += own
                gained = own
                val qPts = rules.classicQueenPoints
                var keep = !foul && opponent == 0 && own > 0
                val pending = queenPendingFor == shooter
                // Nothing left to cover the queen with: pocketing it counts at once.
                val noCover = coinsLeft(shooter) == 0

                if (foul) {
                    returned = returnCoinFor(shooter)
                    if (queen || pending) {
                        queenToCentre()
                        queenNote = "Queen goes back to the centre."
                    }
                    queenPendingFor = null
                } else if (pending) {
                    queenPendingFor = null
                    if (own > 0 && opponent == 0) {
                        queenCoveredBy = shooter
                        scores[shooter.ordinal] += qPts
                        gained += qPts
                        keep = true
                        queenNote = "Queen covered (+$qPts)!"
                    } else {
                        queenToCentre()
                        keep = false
                        queenNote = "Queen not covered: it goes back to the centre."
                    }
                } else if (queen) {
                    if ((own > 0 && opponent == 0) || noCover) {
                        queenCoveredBy = shooter
                        scores[shooter.ordinal] += qPts
                        gained += qPts
                        keep = true
                        queenNote = "Queen pocketed and covered (+$qPts)!"
                    } else if (opponent == 0) {
                        queenPendingFor = shooter
                        keep = true
                        queenNote = "Queen pocketed. Pocket one of your coins now to cover it."
                    } else {
                        queenToCentre()
                        keep = false
                        queenNote = "Queen goes back: an opponent coin fell too."
                    }
                }

                // Your last coin may not go in before you have covered the queen.
                if (!foul && coinsLeft(shooter) == 0 && queenCoveredBy != shooter && queenCoveredBy == null) {
                    val back = returnCoinFor(shooter)
                    if (queenPendingFor == shooter) {
                        queenPendingFor = null
                        queenToCentre()
                    }
                    if (back) queenNote = (queenNote + " Last coin goes back: pocket the queen first.").trim()
                    keep = false
                }
                keepTurn = keep
            }
            GameMode.FREESTYLE -> {
                gained = whites * rules.freestyleWhitePoints + blacks * rules.freestyleBlackPoints +
                    (if (queen) rules.freestyleQueenPoints else 0)
                scores[shooter.ordinal] += gained
                if (foul) scores[shooter.ordinal] = (scores[shooter.ordinal] - rules.freestyleFoulPenalty).coerceAtLeast(0)
                keepTurn = !foul && gained > 0
            }
            GameMode.PRACTICE -> {
                gained = (whites + blacks) * rules.practiceCoinPoints + (if (queen) rules.practiceQueenPoints else 0)
                scores[shooter.ordinal] += gained
                keepTurn = true
            }
        }

        // The striker is always taken off the board and placed again for whoever plays next.
        striker?.let { world.remove(it) }
        striker = null

        val next = if (keepTurn) shooter else shooter.other
        val msg = buildString {
            if (foul) {
                append("Foul: striker pocketed. ")
                if (returned) append("One coin goes back to the centre. ")
            }
            if (queenNote.isNotEmpty()) append("$queenNote ")
            else if (queen) append("Queen pocketed. ")
            when (mode) {
                GameMode.CLASSIC -> {
                    if (own > 0) append("$own own coin${if (own > 1) "s" else ""} pocketed. ")
                    if (opponent > 0) append("$opponent opponent coin${if (opponent > 1) "s" else ""} pocketed (point to ${shooter.other.label}). ")
                }
                else -> if (gained > 0) append("+$gained points. ")
            }
            if (!foul && gained == 0 && opponent == 0 && !queen) append("No coin pocketed. ")
            if (mode != GameMode.PRACTICE) append(if (keepTurn) "${shooter.label} plays again." else "${next.label}'s turn.")
        }.trim()
        lastResult = ShotResult(shooter, own, opponent, queen, foul, msg)

        // ----- match end -----
        var over = false
        var win: Player? = null
        var endMsg = ""
        when (mode) {
            GameMode.CLASSIC -> {
                // A player wins when all their coins are gone and the queen is covered (by them, or by nobody
                // is impossible because the queen must be pocketed first).
                val queenDone = !queenOnBoard() && queenPendingFor == null
                win = when {
                    queenDone && coinsLeft(Player.ONE) == 0 -> Player.ONE
                    queenDone && coinsLeft(Player.TWO) == 0 -> Player.TWO
                    else -> null
                }
                over = win != null
                if (over) endMsg = "${win!!.label} wins: all coins pocketed and the queen covered."
            }
            GameMode.FREESTYLE -> {
                val one = scores[0]
                val two = scores[1]
                val noCoins = world.bodies.none { it.active && it.kind != BodyKind.STRIKER }
                if (one >= rules.freestyleTarget || two >= rules.freestyleTarget || noCoins) {
                    over = true
                    win = when {
                        one > two -> Player.ONE
                        two > one -> Player.TWO
                        else -> null
                    }
                    endMsg = if (win != null) "${win.label} wins $one to $two." else "Draw at $one each."
                }
            }
            GameMode.PRACTICE -> {
                if (world.bodies.none { it.active && it.kind != BodyKind.STRIKER }) {
                    over = true
                    win = Player.ONE
                    endMsg = "Board cleared!"
                }
            }
        }
        if (over) {
            winner = win
            phase = Phase.GAME_OVER
            lastResult = lastResult?.copy(message = endMsg)
            return
        }
        current = next
        strikerX = 0.0
        spawnStriker()
        // If the centre of the baseline is blocked, slide to the nearest free spot.
        if (strikerBlocked()) findFreeBaselineSpot()
        phase = Phase.AIMING
    }

    private fun findFreeBaselineSpot() {
        val s = striker ?: return
        val steps = 84
        for (i in 0..steps) {
            val off = i * 0.5
            for (sign in intArrayOf(1, -1)) {
                val x = off * sign
                if (x < -config.baselineHalfLength || x > config.baselineHalfLength) continue
                if (!world.overlapsAny(x, s.y, s.radius, ignore = s)) {
                    placeStriker(x)
                    return
                }
            }
        }
    }

    /** Puts the pocketed queen back at the centre (or the nearest free spot). */
    private fun queenToCentre() {
        val q = world.bodies.firstOrNull { it.kind == BodyKind.QUEEN } ?: return
        val spot = findFreeSpotNearCentre(q.radius) ?: return
        q.x = spot.first
        q.y = spot.second
        q.vx = 0.0
        q.vy = 0.0
        q.active = true
    }

    /** Foul penalty: one coin the player pocketed earlier goes back to the centre. Returns true if one returned. */
    private fun returnCoinFor(p: Player): Boolean {
        val idx = p.ordinal
        if (ownPocketed[idx] <= 0) return false
        val coin = world.bodies.firstOrNull { !it.active && it.kind == p.coinKind } ?: return false
        val spot = findFreeSpotNearCentre(coin.radius) ?: return false
        coin.x = spot.first
        coin.y = spot.second
        coin.vx = 0.0
        coin.vy = 0.0
        coin.active = true
        ownPocketed[idx]--
        scores[idx] = (scores[idx] - 1).coerceAtLeast(0)
        return true
    }

    /** Searches outward from the centre in small steps for a place where a coin fits without touching anything. */
    fun findFreeSpotNearCentre(radius: Double): Pair<Double, Double>? {
        val step = radius
        var ring = 0
        while (ring < 20) {
            if (ring == 0) {
                if (!world.overlapsAny(0.0, 0.0, radius, ignore = striker)) return 0.0 to 0.0
            } else {
                val n = 6 * ring
                for (k in 0 until n) {
                    val a = 2 * Math.PI * k / n
                    val x = hypot(ring * step, 0.0) * cos(a)
                    val y = ring * step * sin(a)
                    if (!world.overlapsAny(x, y, radius, ignore = striker)) return x to y
                }
            }
            ring++
        }
        return null
    }
}
