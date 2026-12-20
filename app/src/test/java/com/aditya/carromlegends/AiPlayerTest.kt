package com.aditya.carromlegends

import com.aditya.carromlegends.ai.AiLevel
import com.aditya.carromlegends.ai.AiPlayer
import com.aditya.carromlegends.game.CarromMatch
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.game.Phase
import com.aditya.carromlegends.game.Player
import com.aditya.carromlegends.physics.BodyKind
import com.aditya.carromlegends.physics.PhysicsConfig
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class AiPlayerTest {
    private val cfg = PhysicsConfig()

    private fun playOut(m: CarromMatch) {
        var t = 0.0
        while (m.phase == Phase.SIMULATING && t < 40.0) {
            m.update(1.0 / 60.0); t += 1.0 / 60.0
        }
    }

    private fun takeAiTurn(m: CarromMatch, level: AiLevel, rnd: Random): Boolean {
        val shot = AiPlayer.chooseShot(m, level, rnd) ?: return false
        m.placeStriker(shot.strikerX)
        if (!m.shoot(shot.angle, shot.power)) return false
        playOut(m)
        return true
    }

    @Test
    fun everyLevelFindsALegalShotOnTheOpeningBoard() {
        for (level in AiLevel.values()) {
            val m = CarromMatch(cfg)
            val shot = AiPlayer.chooseShot(m, level, Random(5))
            assertNotNull("${level.title} found no shot", shot)
            assertTrue(m.placeStriker(shot!!.strikerX))
            assertTrue("${level.title} shot must be accepted", m.shoot(shot.angle, shot.power))
        }
    }

    @Test
    fun theAiDoesNotChangeTheRealBoardWhileThinking() {
        val m = CarromMatch(cfg)
        val before = m.world.bodies.map { Triple(it.x, it.y, it.active) }
        AiPlayer.chooseShot(m, AiLevel.HARD, Random(1))
        val after = m.world.bodies.map { Triple(it.x, it.y, it.active) }
        assertTrue(before == after)
    }

    @Test
    fun aComputerVersusComputerMatchStaysValidAndMakesProgress() {
        val m = CarromMatch(cfg)
        val rnd = Random(42)
        var shots = 0
        while (m.phase != Phase.GAME_OVER && shots < 120) {
            assertTrue("AI should always find a shot", takeAiTurn(m, AiLevel.MEDIUM, rnd))
            shots++
            assertTrue(m.coinsLeft(Player.ONE) in 0..9 && m.coinsLeft(Player.TWO) in 0..9)
            assertTrue(m.world.bodies.count { it.active && it.kind == BodyKind.QUEEN } <= 1)
        }
        val pocketed = 18 - m.coinsLeft(Player.ONE) - m.coinsLeft(Player.TWO)
        assertTrue("the AI should pocket coins, only $pocketed in $shots shots", pocketed >= 4)
    }

    @Test
    fun aStrongAiClearsCoinsInFreestyle() {
        val m = CarromMatch(cfg, GameMode.FREESTYLE)
        val rnd = Random(7)
        var shots = 0
        while (m.phase != Phase.GAME_OVER && shots < 25) {
            assertTrue(takeAiTurn(m, AiLevel.EXPERT, rnd))
            shots++
        }
        val total = m.score(Player.ONE) + m.score(Player.TWO)
        assertTrue("Expert should score in freestyle, got $total in $shots shots", total >= 40)
    }
}
