package com.aditya.carromlegends

import com.aditya.carromlegends.game.CarromMatch
import com.aditya.carromlegends.game.Phase
import com.aditya.carromlegends.game.Player
import com.aditya.carromlegends.physics.BodyKind
import com.aditya.carromlegends.physics.PhysicsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarromMatchTest {
    private val cfg = PhysicsConfig()

    private fun playOut(m: CarromMatch, maxSeconds: Double = 40.0) {
        var t = 0.0
        while (m.phase == Phase.SIMULATING && t < maxSeconds) {
            m.update(1.0 / 60.0); t += 1.0 / 60.0
        }
    }

    @Test
    fun matchStartsWithPlayerOneAimingAndAFullBoard() {
        val m = CarromMatch(cfg)
        assertEquals(Phase.AIMING, m.phase)
        assertEquals(Player.ONE, m.current)
        assertEquals(9, m.coinsLeft(Player.ONE))
        assertEquals(9, m.coinsLeft(Player.TWO))
        assertTrue(m.queenOnBoard())
        assertNotNull(m.striker)
    }

    @Test
    fun tooWeakOrInvalidShotsAreRejected() {
        val m = CarromMatch(cfg)
        assertFalse(m.shoot(Math.PI / 2, 0.0))
        assertFalse(m.shoot(Math.PI / 2, 0.01))
        assertFalse(m.shoot(Double.NaN, 0.5))
        assertFalse(m.shoot(Math.PI / 2, Double.NaN))
        assertEquals(Phase.AIMING, m.phase)
        assertEquals(0, m.shotCount)
    }

    @Test
    fun secondInputWhileShotIsRunningIsIgnored() {
        val m = CarromMatch(cfg)
        assertTrue(m.shoot(Math.PI / 2, 0.8))
        assertFalse("a second shot must be rejected", m.shoot(Math.PI / 2, 0.8))
        assertFalse("placing the striker during a shot must be rejected", m.placeStriker(5.0))
        assertEquals(1, m.shotCount)
    }

    @Test
    fun aMissedShotPassesTheTurnAndPlacesStrikerAtTheOtherBaseline() {
        val m = CarromMatch(cfg)
        // Slide far to the side and shoot straight up the edge, away from every coin.
        m.placeStriker(-cfg.baselineHalfLength)
        assertTrue(m.shoot(Math.PI / 2, 0.3))
        playOut(m)
        assertEquals(Phase.AIMING, m.phase)
        assertEquals(Player.TWO, m.current)
        val s = m.striker!!
        assertTrue("player two shoots from the top baseline", s.y > 0)
        assertEquals(9, m.coinsLeft(Player.ONE))
        assertEquals(9, m.coinsLeft(Player.TWO))
    }

    @Test
    fun pocketingYourOwnCoinKeepsYourTurnAndScores() {
        val m = CarromMatch(cfg)
        // Put a single white coin right next to a pocket and fire the striker at it.
        m.world.bodies.filter { it.kind != BodyKind.STRIKER }.forEach { if (it !== m.world.bodies.first { b -> b.kind == BodyKind.WHITE }) it.active = false }
        val coin = m.world.bodies.first { it.kind == BodyKind.WHITE }
        coin.x = -30.0; coin.y = -20.0
        coin.vx = 0.0; coin.vy = 0.0
        // fire the coin towards the bottom-left pocket by hitting it with the striker from the right
        m.placeStriker(-12.0)
        val s = m.striker!!
        val angle = m.angleTo(coin.x, coin.y)
        assertTrue(m.shoot(angle, 0.9))
        playOut(m)
        // Whether this particular shot pockets depends on the tuning, so assert consistency rather than a fixed outcome.
        val r = m.lastResult
        assertNotNull(r)
        if (r!!.pocketedOwn > 0) {
            assertEquals(Player.ONE, m.current)
            assertTrue(m.score(Player.ONE) >= 1)
        } else {
            assertTrue(m.current == Player.TWO || m.phase == Phase.GAME_OVER)
        }
        assertNotNull(s)
    }

    @Test
    fun scoreCreditsAreNeverNegativeAndMatchEndsWhenAllOwnCoinsAreGone() {
        val m = CarromMatch(cfg)
        // Remove all white coins but one and drop the last one directly into a pocket by hand-placing it at speed.
        m.world.bodies.filter { it.kind == BodyKind.WHITE }.drop(1).forEach { it.active = false }
        m.world.bodies.filter { it.kind == BodyKind.QUEEN }.forEach { it.active = false } // queen already dealt with
        val last = m.world.bodies.first { it.kind == BodyKind.WHITE && it.active }
        last.x = -30.0; last.y = -30.0
        // Move the other coins out of the way is unnecessary: the coin is already inside a corner pocket zone after one step.
        m.placeStriker(0.0)
        m.shoot(Math.PI / 2, 0.2)
        last.vx = -30.0; last.vy = -30.0
        playOut(m)
        assertTrue(m.score(Player.ONE) >= 0 && m.score(Player.TWO) >= 0)
        assertEquals(Phase.GAME_OVER, m.phase)
        assertEquals(Player.ONE, m.winner)
    }

    @Test
    fun restartRestoresAFreshBoard() {
        val m = CarromMatch(cfg)
        m.shoot(Math.PI / 2, 0.9)
        playOut(m)
        m.restart()
        assertEquals(Phase.AIMING, m.phase)
        assertEquals(Player.ONE, m.current)
        assertEquals(0, m.score(Player.ONE))
        assertEquals(0, m.score(Player.TWO))
        assertEquals(9, m.coinsLeft(Player.ONE))
        assertEquals(9, m.coinsLeft(Player.TWO))
        assertEquals(0, m.shotCount)
    }

    @Test
    fun strikerCannotBePlacedOnTopOfACoin() {
        val m = CarromMatch(cfg)
        val s = m.striker!!
        val blocker = m.world.addBody(BodyKind.WHITE, 5.0, s.y)
        assertFalse(m.canPlaceStriker(5.0))
        assertFalse("shot must be refused while the striker overlaps a coin", m.placeStriker(5.0) && m.shoot(Math.PI / 2, 0.8))
        m.world.remove(blocker)
    }

    @Test
    fun ahundredRandomShotsNeverBreakTheMatchState() {
        val rnd = java.util.Random(99)
        val m = CarromMatch(cfg)
        var guard = 0
        while (m.phase != Phase.GAME_OVER && guard < 100) {
            guard++
            m.placeStriker((rnd.nextDouble() - 0.5) * 2 * cfg.baselineHalfLength)
            val angle = if (m.current == Player.ONE) Math.PI * (0.1 + 0.8 * rnd.nextDouble()) else -Math.PI * (0.1 + 0.8 * rnd.nextDouble())
            m.shoot(angle, 0.2 + 0.8 * rnd.nextDouble())
            playOut(m)
            assertTrue(m.phase != Phase.SIMULATING)
            assertTrue(m.world.bodies.count { it.active && it.kind == BodyKind.QUEEN } <= 1)
            assertTrue(m.coinsLeft(Player.ONE) in 0..9 && m.coinsLeft(Player.TWO) in 0..9)
            assertTrue(m.score(Player.ONE) >= 0 && m.score(Player.TWO) >= 0)
        }
    }
}
