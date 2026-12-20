package com.aditya.carromlegends

import com.aditya.carromlegends.game.CarromMatch
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.game.GameRules
import com.aditya.carromlegends.game.Phase
import com.aditya.carromlegends.game.Player
import com.aditya.carromlegends.physics.BodyKind
import com.aditya.carromlegends.physics.PhysicsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameModesTest {
    private val cfg = PhysicsConfig()

    private fun playOut(m: CarromMatch) {
        var t = 0.0
        while (m.phase == Phase.SIMULATING && t < 40.0) {
            m.update(1.0 / 60.0); t += 1.0 / 60.0
        }
    }

    /** Leaves exactly one coin of [kind] on the board, next to the bottom-left pocket, and fires a weak shot that misses it. */
    private fun lastCoinHeadingForPocket(m: CarromMatch, kind: BodyKind) {
        m.world.bodies.filter { it.kind != BodyKind.STRIKER }.forEach { it.active = false }
        val coin = m.world.bodies.first { it.kind == kind }
        coin.active = true
        coin.x = -30.0; coin.y = -30.0
        m.placeStriker(0.0)
        assertTrue(m.shoot(Math.PI / 2, 0.2))
        coin.vx = -30.0; coin.vy = -30.0
    }

    @Test
    fun freestyleScoresByColourAndEndsAtTheTarget() {
        val m = CarromMatch(cfg, GameMode.FREESTYLE, GameRules(freestyleTarget = 20))
        lastCoinHeadingForPocket(m, BodyKind.WHITE)
        playOut(m)
        assertEquals(20, m.score(Player.ONE))
        assertEquals(Phase.GAME_OVER, m.phase)
        assertEquals(Player.ONE, m.winner)
    }

    @Test
    fun freestyleBlackCoinIsWorthTenAndQueenFifty() {
        val rules = GameRules()
        assertEquals(10, rules.freestyleBlackPoints)
        assertEquals(20, rules.freestyleWhitePoints)
        assertEquals(50, rules.freestyleQueenPoints)
        val m = CarromMatch(cfg, GameMode.FREESTYLE, GameRules(freestyleTarget = 1000))
        m.world.bodies.filter { it.kind != BodyKind.STRIKER && it.kind != BodyKind.QUEEN }.forEach { it.active = false }
        val q = m.world.bodies.first { it.kind == BodyKind.QUEEN }
        q.x = -30.0; q.y = -30.0
        m.placeStriker(0.0)
        assertTrue(m.shoot(Math.PI / 2, 0.2))
        q.vx = -30.0; q.vy = -30.0
        playOut(m)
        assertEquals(50, m.score(Player.ONE))
        // scored, so the same player keeps the turn
        assertEquals(Player.ONE, m.current)
    }

    @Test
    fun freestyleMissPassesTheTurn() {
        val m = CarromMatch(cfg, GameMode.FREESTYLE)
        m.placeStriker(-cfg.baselineHalfLength)
        assertTrue(m.shoot(Math.PI / 2, 0.3))
        playOut(m)
        assertEquals(Player.TWO, m.current)
        assertEquals(0, m.score(Player.ONE))
    }

    @Test
    fun practiceNeverPassesTheTurnAndClearsTheBoard() {
        val m = CarromMatch(cfg, GameMode.PRACTICE)
        m.placeStriker(-cfg.baselineHalfLength)
        assertTrue(m.shoot(Math.PI / 2, 0.3))
        playOut(m)
        assertEquals(Player.ONE, m.current)
        assertEquals(Phase.AIMING, m.phase)
        lastCoinHeadingForPocket(m, BodyKind.WHITE)
        playOut(m)
        assertEquals(Phase.GAME_OVER, m.phase)
        assertEquals(1, m.score(Player.ONE))
    }

    @Test
    fun classicRulesAreStillTheDefault() {
        val m = CarromMatch(cfg)
        assertEquals(GameMode.CLASSIC, m.mode)
    }
}
