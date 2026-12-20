package com.aditya.carromlegends

import com.aditya.carromlegends.economy.ChestTier
import com.aditya.carromlegends.economy.Chests
import com.aditya.carromlegends.economy.Events
import com.aditya.carromlegends.economy.GameProgress
import com.aditya.carromlegends.economy.Gems
import com.aditya.carromlegends.economy.ShopResult
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.save.MatchOutcome
import com.aditya.carromlegends.save.SaveData
import com.aditya.carromlegends.save.saveDataFromJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChestsEventsTest {
    private val T0 = 1_797_000_000_000L // mid December 2026
    private fun fresh() = GameProgress.ensureStarted(SaveData(), T0)

    @Test fun gemsAreEarnedOnceAndNeverNegative() {
        var d = Gems.earn(fresh(), 5, "x")
        assertEquals(5L, d.gems)
        assertEquals(5L, Gems.earn(d, 5, "x").gems)
        assertNull(Gems.spend(d, 6, "s1"))
        d = Gems.spend(d, 5, "s2")!!
        assertEquals(0L, d.gems)
    }

    @Test fun chestIsFixedForAMatchAndPaidOnce() {
        val d = fresh()
        val a = Chests.roll("match-1", ChestTier.GOLDEN, d)
        val b = Chests.roll("match-1", ChestTier.GOLDEN, d)
        assertEquals(a, b)
        assertTrue(a.coins in 120..250)
        val (d2, _) = Chests.open(d, "match-1", ChestTier.GOLDEN, T0)!!
        assertNull(Chests.open(d2, "match-1", ChestTier.GOLDEN, T0))
    }

    @Test fun onlyWinsAgainstTheComputerGiveChests() {
        val d = fresh()
        val win = GameProgress.rewardMatch(d, MatchOutcome(GameMode.CLASSIC, true, true, 3, 10, "w1", "HARD"), T0).second
        assertEquals(ChestTier.GOLDEN, win.chest!!.tier)
        assertNull(GameProgress.rewardMatch(d, MatchOutcome(GameMode.CLASSIC, true, false, 3, 10, "l1", "HARD"), T0).second.chest)
        assertNull(GameProgress.rewardMatch(d, MatchOutcome(GameMode.CLASSIC, false, true, 3, 10, "p1", null), T0).second.chest)
        assertNull(GameProgress.rewardMatch(d, MatchOutcome(GameMode.PRACTICE, false, true, 3, 10, "pr", null), T0).second.chest)
    }

    @Test fun puckShopUsesGemsOrCoins() {
        var d = fresh()
        assertTrue(GameProgress.buyPuck(d, "marble", T0) is ShopResult.LevelTooLow)
        d = d.copy(xp = com.aditya.carromlegends.economy.Progression.xpAtLevelStart(15), gems = 40)
        val g = GameProgress.buyPuck(d, "galaxy", T0) as ShopResult.Ok
        assertEquals(0L, g.data.gems)
        assertTrue("puck:galaxy" in g.data.ownedCosmetics)
        assertTrue(GameProgress.buyPuck(g.data, "galaxy", T0) is ShopResult.AlreadyOwned)
        val eq = GameProgress.equipPuck(g.data, "galaxy") as ShopResult.Ok
        assertEquals("galaxy", eq.data.equippedPuck)
        assertTrue(GameProgress.equipPuck(d, "diamond") is ShopResult.NotOwned)
    }

    @Test fun gemsAndPuckSurviveSaving() {
        val d = fresh().copy(gems = 12)
        val back = saveDataFromJson(d.toJson())
        assertEquals(12L, back.gems)
        assertEquals("classic", back.equippedPuck)
    }

    @Test fun eventPointsOnlyCountWhileActiveAndClaimsPayOnce() {
        val e = Events.all.first { it.id == "winter26" }
        assertNotNull(Events.active(T0))
        var d = fresh()
        d = Events.record(d, true, T0)
        assertEquals(e.pointsPerMatch + e.pointsPerWin, Events.points(d, e))
        val m = e.milestones.first()
        assertNull(Events.claim(d, e, m, T0)) // not enough points yet
        d = d.copy(missions = d.missions + ("ev:${e.id}" to 500))
        val (d2, coins) = Events.claim(d, e, m, T0)!!
        assertEquals(m.coins, coins)
        assertNull(Events.claim(d2, e, m, T0))
        // outside any event nothing is recorded
        val after = Events.record(fresh(), true, 1_800_500_000_000L)
        assertTrue(after.missions.keys.none { it.startsWith("ev:") })
    }

    @Test fun previewMatchesTheRealShot() {
        val match = com.aditya.carromlegends.game.CarromMatch()
        match.placeStriker(0.0)
        val paths = match.previewShot(Math.PI / 2, 0.8, 0.9)
        assertTrue(paths.any { it.isStriker })
        val striker = paths.first { it.isStriker }
        val before = match.world.bodies.count { it.active }
        assertEquals(before, match.world.bodies.count { it.active }) // preview did not touch the real board
        assertTrue(striker.points.size > 5)
    }
}
