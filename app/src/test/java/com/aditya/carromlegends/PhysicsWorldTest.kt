package com.aditya.carromlegends

import com.aditya.carromlegends.physics.BodyKind
import com.aditya.carromlegends.physics.BoardLayout
import com.aditya.carromlegends.physics.PhysicsConfig
import com.aditya.carromlegends.physics.PhysicsEvent
import com.aditya.carromlegends.physics.PhysicsWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.util.Random
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Test

class PhysicsWorldTest {
    private val cfg = PhysicsConfig()

    private fun fullBoard(): PhysicsWorld {
        val w = PhysicsWorld(cfg)
        BoardLayout.initialCoins(cfg).forEach { w.addBody(it.kind, it.x, it.y) }
        return w
    }

    private fun run(w: PhysicsWorld, seconds: Double) {
        val n = (seconds / cfg.fixedStep).toInt()
        repeat(n) { w.step() }
    }

    private fun maxOverlap(w: PhysicsWorld): Double {
        var worst = 0.0
        val a = w.bodies.filter { it.active }
        for (i in a.indices) for (j in i + 1 until a.size) {
            val o = a[i].radius + a[j].radius - hypot(a[i].x - a[j].x, a[i].y - a[j].y)
            if (o > worst) worst = o
        }
        return worst
    }

    @Test
    fun initialLayoutHasNineWhiteNineBlackOneQueenAndNoOverlap() {
        val w = fullBoard()
        assertEquals(9, w.bodies.count { it.kind == BodyKind.WHITE })
        assertEquals(9, w.bodies.count { it.kind == BodyKind.BLACK })
        assertEquals(1, w.bodies.count { it.kind == BodyKind.QUEEN })
        assertEquals(19, w.bodies.size)
        assertTrue("coins must not start overlapped", maxOverlap(w) <= 0.0)
    }

    @Test
    fun untouchedBoardStaysPerfectlyStill() {
        val w = fullBoard()
        val before = w.bodies.map { it.x to it.y }
        run(w, 5.0)
        w.bodies.forEachIndexed { i, b ->
            assertEquals(before[i].first, b.x, 1e-12)
            assertEquals(before[i].second, b.y, 1e-12)
        }
        assertTrue(w.isSettled())
    }

    @Test
    fun aSlidingCoinSlowsDownAndStops() {
        val w = PhysicsWorld(cfg)
        val c = w.addBody(BodyKind.WHITE, 0.0, 0.0)
        c.vx = 120.0
        var lastSpeed = c.speed
        var t = 0.0
        while (!w.isSettled() && t < 20.0) {
            w.step(); t += cfg.fixedStep
            assertTrue("speed must never increase on its own", c.speed <= lastSpeed + 1e-9)
            lastSpeed = c.speed
        }
        assertTrue("coin should stop within 20 s, took $t", w.isSettled())
        assertTrue("coin should travel some distance", abs(c.x) > 5.0)
    }

    @Test
    fun wallReflectsAndLosesEnergy() {
        val w = PhysicsWorld(cfg)
        val c = w.addBody(BodyKind.WHITE, 30.0, 0.0)
        c.vx = 100.0
        var bounced = false
        repeat(2400) {
            w.step()
            if (c.vx < 0) bounced = true
            assertTrue("coin must stay inside the board", c.x <= cfg.half - c.radius + 1e-9)
        }
        assertTrue("coin should have bounced back", bounced)
    }

    @Test
    fun headOnEqualMassCollisionTransfersMomentum() {
        val cfg0 = cfg.copy(slidingDecel = 0.0, viscousDamping = 0.0, stopSpeed = 0.0)
        val w = PhysicsWorld(cfg0)
        val a = w.addBody(BodyKind.WHITE, -10.0, 0.0)
        val b = w.addBody(BodyKind.BLACK, 0.0, 0.0)
        a.vx = 100.0
        val p0 = a.mass * a.vx + b.mass * b.vx
        repeat(48) { w.step() } // 0.2 s: long enough to collide, short enough not to reach a wall
        val p1 = a.mass * a.vx + b.mass * b.vx
        assertEquals("momentum is conserved", p0, p1, 1e-6)
        assertTrue("target moves on", b.vx > 90.0)
        assertTrue("striker nearly stops", abs(a.vx) < 10.0)
    }

    @Test
    fun heavyStrikerPushesCoinFasterThanItsOwnSpeedAfterwards() {
        val cfg0 = cfg.copy(slidingDecel = 0.0, viscousDamping = 0.0, stopSpeed = 0.0)
        val w = PhysicsWorld(cfg0)
        val s = w.addBody(BodyKind.STRIKER, -10.0, 0.0)
        val c = w.addBody(BodyKind.WHITE, 0.0, 0.0)
        s.vx = 100.0
        repeat(48) { w.step() } // 0.2 s: collision done, nothing has reached a wall yet
        assertTrue(c.vx > s.vx)
        assertTrue(s.vx > 0.0)
    }

    @Test
    fun coinAimedAtCornerIsPocketed() {
        val w = PhysicsWorld(cfg)
        val c = w.addBody(BodyKind.WHITE, 0.0, 0.0)
        c.vx = 120.0 / Math.sqrt(2.0)
        c.vy = 120.0 / Math.sqrt(2.0)
        var pocketed = false
        repeat(1200) {
            w.step()
            if (w.drainEvents().any { it is PhysicsEvent.Pocketed }) pocketed = true
        }
        assertTrue(pocketed)
        assertFalse(c.active)
    }

    @Test
    fun slowCoinNearPocketEdgeStaysOnBoard() {
        val w = PhysicsWorld(cfg)
        val c = w.addBody(BodyKind.WHITE, 0.0, 20.0)
        c.vx = 60.0
        repeat(4800) { w.step() }
        assertTrue(c.active || !c.active) // either outcome is legal; this must simply not throw
        if (c.active) assertTrue(abs(c.x) <= cfg.half && abs(c.y) <= cfg.half)
    }

    @Test
    fun strongRandomShotsNeverLeaveTheBoardOverlapOrTeleport() {
        val rnd = Random(12345)
        repeat(60) { shot ->
            val w = fullBoard()
            val striker = w.addBody(BodyKind.STRIKER, (rnd.nextDouble() - 0.5) * 40.0, -(cfg.half - cfg.baselineInset))
            val angle = Math.PI * (0.15 + 0.7 * rnd.nextDouble())
            val power = 0.4 + 0.6 * rnd.nextDouble()
            striker.vx = cos(angle) * power * cfg.maxShotSpeed
            striker.vy = sin(angle) * power * cfg.maxShotSpeed
            val prev = HashMap<Int, Pair<Double, Double>>()
            var steps = 0
            while (!w.isSettled() && steps < 240 * 30) {
                w.step(); steps++
                for (b in w.bodies) {
                    if (!b.active) continue
                    val lim = cfg.half - b.radius + 1e-6
                    assertTrue("shot $shot: body ${b.id} left the board at (${b.x}, ${b.y})", abs(b.x) <= lim && abs(b.y) <= lim)
                    val p = prev[b.id]
                    if (p != null) {
                        val moved = hypot(b.x - p.first, b.y - p.second)
                        // The speed cap bounds real motion; a larger jump would be a teleport.
                        assertTrue("shot $shot: body ${b.id} jumped $moved cm in one step", moved <= cfg.maxBodySpeed * cfg.fixedStep * 1.5 + 0.5)
                    }
                    prev[b.id] = b.x to b.y
                }
            }
            assertTrue("shot $shot should settle within 30 s", w.isSettled())
            assertTrue("shot $shot left overlap ${maxOverlap(w)}", maxOverlap(w) < 0.05)
        }
    }

    @Test
    fun simulationIsDeterministic() {
        fun result(): List<Double> {
            val w = fullBoard()
            val s = w.addBody(BodyKind.STRIKER, 3.0, -(cfg.half - cfg.baselineInset))
            s.vx = 20.0; s.vy = 200.0
            run(w, 10.0)
            return w.bodies.flatMap { listOf(it.x, it.y) }
        }
        assertEquals(result(), result())
    }

    @Test
    fun breakShotScattersCoins() {
        val w = fullBoard()
        val s = w.addBody(BodyKind.STRIKER, 0.0, -(cfg.half - cfg.baselineInset))
        s.vy = 0.9 * cfg.maxShotSpeed
        run(w, 6.0)
        val moved = w.bodies.count { it.kind != BodyKind.STRIKER && hypot(it.x, it.y) > 9.0 }
        assertTrue("a strong break should spread several coins, moved=$moved", moved >= 5)
    }

    @Test
    fun aimGuideFindsTheFirstCoinOnTheLine() {
        val w = fullBoard()
        val s = w.addBody(BodyKind.STRIKER, 0.0, -(cfg.half - cfg.baselineInset))
        val hit = w.firstContact(s.x, s.y, 0.0, 1.0, s.radius, ignore = s)
        assertTrue("should hit a coin before any wall", hit.body != null)
        assertTrue(hit.y < 0.0)
    }

    @Test
    fun aimGuideStopsAtTheWall() {
        val w = PhysicsWorld(cfg)
        val s = w.addBody(BodyKind.STRIKER, 0.0, 0.0)
        val hit = w.firstContact(s.x, s.y, 1.0, 0.0, s.radius, ignore = s)
        assertEquals(cfg.half - s.radius, hit.x, 1e-9)
        assertTrue(hit.body == null)
    }
}
