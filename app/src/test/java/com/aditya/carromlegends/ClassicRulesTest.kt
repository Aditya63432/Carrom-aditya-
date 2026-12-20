package com.aditya.carromlegends

import com.aditya.carromlegends.game.CarromMatch
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.game.Phase
import com.aditya.carromlegends.game.Player
import com.aditya.carromlegends.physics.Body
import com.aditya.carromlegends.physics.BodyKind
import com.aditya.carromlegends.physics.PhysicsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules tests. Each builds a tiny board by hand so the outcome is known, then plays one or two real shots. */
class ClassicRulesTest {
    private val cfg = PhysicsConfig()

    private fun playOut(m: CarromMatch) {
        var t = 0.0
        while (m.phase == Phase.SIMULATING && t < 40.0) {
            m.update(1.0 / 60.0); t += 1.0 / 60.0
        }
    }

    /** Keeps only the listed coins on the board (everything else is taken off) and returns them by kind. */
    private fun board(m: CarromMatch, whites: Int, blacks: Int, queen: Boolean): Triple<List<Body>, List<Body>, Body?> {
        val w = ArrayList<Body>()
        val b = ArrayList<Body>()
        var q: Body? = null
        for (body in m.world.bodies) {
            when (body.kind) {
                BodyKind.WHITE -> if (w.size < whites) w.add(body) else body.active = false
                BodyKind.BLACK -> if (b.size < blacks) b.add(body) else body.active = false
                BodyKind.QUEEN -> if (queen) q = body else body.active = false
                BodyKind.STRIKER -> Unit
            }
        }
        // park the kept coins far from the shooting lane (x = 21) and from the pockets
        w.forEachIndexed { i, c -> c.x = -10.0 - i * 4; c.y = 20.0 }
        b.forEachIndexed { i, c -> c.x = -10.0 - i * 4; c.y = 28.0 }
        q?.let { it.x = 0.0; it.y = 12.0 }
        return Triple(w, b, q)
    }

    /** Fires a weak shot up the right-hand lane that touches nothing, then sends the given coins towards pockets. */
    private fun shotWith(m: CarromMatch, sendIntoPocket: List<Triple<Body, Double, Double>>): Boolean {
        m.placeStriker(21.0)
        if (!m.shoot(Math.PI / 2, 0.2)) return false
        for ((coin, px, py) in sendIntoPocket) {
            coin.x = px; coin.y = py
            coin.vx = if (px < 0) -30.0 else 30.0
            coin.vy = if (py < 0) -30.0 else 30.0
        }
        playOut(m)
        return true
    }

    private fun missShot(m: CarromMatch) {
        m.placeStriker(21.0)
        assertTrue(m.shoot(Math.PI / 2, 0.2))
        playOut(m)
    }

    @Test
    fun queenPocketedAloneWaitsForACoverShotAndKeepsTheTurn() {
        val m = CarromMatch(cfg)
        val (_, _, q) = board(m, whites = 3, blacks = 3, queen = true)
        assertTrue(shotWith(m, listOf(Triple(q!!, -30.0, -30.0))))
        assertEquals(Player.ONE, m.queenPendingFor)
        assertEquals(Player.ONE, m.current)
        assertEquals(Phase.AIMING, m.phase)
        assertFalse(q.active)
        assertNull(m.queenCoveredBy)
    }

    @Test
    fun failedCoverSendsTheQueenBackAndPassesTheTurn() {
        val m = CarromMatch(cfg)
        val (_, _, q) = board(m, 3, 3, true)
        shotWith(m, listOf(Triple(q!!, -30.0, -30.0)))
        missShot(m)
        assertTrue("queen is back on the board", q.active)
        assertNull(m.queenPendingFor)
        assertNull(m.queenCoveredBy)
        assertEquals(Player.TWO, m.current)
        assertTrue(m.lastResult!!.message.contains("not covered"))
    }

    @Test
    fun coveringTheQueenScoresItAndKeepsTheTurn() {
        val m = CarromMatch(cfg)
        val (w, _, q) = board(m, 3, 3, true)
        shotWith(m, listOf(Triple(q!!, -30.0, -30.0)))
        assertTrue(shotWith(m, listOf(Triple(w[0], 30.0, -30.0))))
        assertEquals(Player.ONE, m.queenCoveredBy)
        assertNull(m.queenPendingFor)
        assertEquals(Player.ONE, m.current)
        assertEquals("1 coin + 3 for the queen", 4, m.score(Player.ONE))
    }

    @Test
    fun queenAndOwnCoinInTheSameShotCountsAtOnce() {
        val m = CarromMatch(cfg)
        val (w, _, q) = board(m, 3, 3, true)
        assertTrue(shotWith(m, listOf(Triple(q!!, -30.0, -30.0), Triple(w[0], 30.0, -30.0))))
        assertEquals(Player.ONE, m.queenCoveredBy)
        assertEquals(4, m.score(Player.ONE))
        assertEquals(Player.ONE, m.current)
    }

    @Test
    fun queenWithAnOpponentCoinGoesBackAndEndsTheTurn() {
        val m = CarromMatch(cfg)
        val (_, b, q) = board(m, 3, 3, true)
        assertTrue(shotWith(m, listOf(Triple(q!!, -30.0, -30.0), Triple(b[0], 30.0, -30.0))))
        assertTrue(q.active)
        assertNull(m.queenCoveredBy)
        assertEquals(Player.TWO, m.current)
        assertEquals("opponent coin counts for the opponent", 1, m.score(Player.TWO))
    }

    @Test
    fun opponentCoinEndsTheTurnAndScoresForTheOpponent() {
        val m = CarromMatch(cfg)
        val (_, b, _) = board(m, 3, 3, false)
        assertTrue(shotWith(m, listOf(Triple(b[0], -30.0, -30.0))))
        assertEquals(Player.TWO, m.current)
        assertEquals(1, m.score(Player.TWO))
        assertEquals(0, m.score(Player.ONE))
    }

    @Test
    fun strikerInAPocketIsAFoulAndReturnsOneEarlierCoin() {
        val m = CarromMatch(cfg)
        val (w, _, _) = board(m, 3, 3, false)
        assertTrue(shotWith(m, listOf(Triple(w[0], -30.0, -30.0))))
        assertEquals(1, m.score(Player.ONE))
        assertEquals(2, m.coinsLeft(Player.ONE))
        // Now drive the striker into the bottom-left pocket.
        m.placeStriker(-21.0)
        val s = m.striker!!
        assertTrue(m.shoot(m.angleTo(-35.4, -35.4), 0.55))
        playOut(m)
        assertTrue("striker pocketed is a foul", m.lastResult!!.foul)
        assertEquals("the coin comes back", 3, m.coinsLeft(Player.ONE))
        assertEquals(0, m.score(Player.ONE))
        assertEquals(Player.TWO, m.current)
        assertFalse(s.active)
    }

    @Test
    fun lastCoinCannotGoInBeforeTheQueen() {
        val m = CarromMatch(cfg)
        val (w, _, _) = board(m, 1, 2, true)
        assertTrue(shotWith(m, listOf(Triple(w[0], -30.0, -30.0))))
        assertEquals("coin returned to the board", 1, m.coinsLeft(Player.ONE))
        assertEquals(Phase.AIMING, m.phase)
        assertEquals(Player.TWO, m.current)
        assertNull(m.winner)
    }

    @Test
    fun winningNeedsTheQueenCoveredByTheWinner() {
        val m = CarromMatch(cfg)
        val (w, _, q) = board(m, 1, 2, true)
        shotWith(m, listOf(Triple(q!!, -30.0, -30.0)))
        assertEquals(Player.ONE, m.queenPendingFor)
        assertTrue(shotWith(m, listOf(Triple(w[0], 30.0, -30.0))))
        assertEquals(Phase.GAME_OVER, m.phase)
        assertEquals(Player.ONE, m.winner)
    }

    @Test
    fun withNoCoinsLeftTheQueenCountsWithoutCover() {
        val m = CarromMatch(cfg)
        val (_, _, q) = board(m, 0, 2, true)
        assertTrue(shotWith(m, listOf(Triple(q!!, -30.0, -30.0))))
        assertEquals(Player.ONE, m.queenCoveredBy)
        assertEquals(Phase.GAME_OVER, m.phase)
        assertEquals(Player.ONE, m.winner)
    }

    @Test
    fun theModeIsClassicByDefault() {
        assertEquals(GameMode.CLASSIC, CarromMatch(cfg).mode)
    }
}
