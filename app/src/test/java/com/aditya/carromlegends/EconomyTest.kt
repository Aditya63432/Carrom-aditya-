package com.aditya.carromlegends

import com.aditya.carromlegends.catalog.Catalog
import com.aditya.carromlegends.catalog.Rarity
import com.aditya.carromlegends.economy.ClaimResult
import com.aditya.carromlegends.economy.DailyRewards
import com.aditya.carromlegends.economy.Economy
import com.aditya.carromlegends.economy.EconomyConfig
import com.aditya.carromlegends.economy.FreeShotTier
import com.aditya.carromlegends.economy.GameProgress
import com.aditya.carromlegends.economy.Progression
import com.aditya.carromlegends.economy.ShopResult
import com.aditya.carromlegends.economy.TxResult
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.save.MatchOutcome
import com.aditya.carromlegends.save.SaveData
import com.aditya.carromlegends.save.saveDataFromJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EconomyTest {
    private val H = 3_600_000L
    private val T0 = 1_800_000_000_000L
    private fun fresh() = GameProgress.ensureStarted(SaveData(), T0)

    @Test fun welcomeGiftIsGivenOnlyOnce() {
        val d = fresh()
        assertEquals(1000L, d.coins)
        assertEquals(1000L, GameProgress.ensureStarted(d, T0 + 5).coins)
        assertEquals("classic", d.equippedStriker)
        assertEquals("wood", d.equippedBoard)
    }

    @Test fun coinsNeverGoNegativeAndDuplicatesAreIgnored() {
        val d = fresh()
        assertTrue(Economy.spend(d, 5000, "x", "a", T0) is TxResult.Insufficient)
        assertTrue(Economy.spend(d, 0, "x", "b", T0) is TxResult.Invalid)
        assertTrue(Economy.earn(d, -5, "x", "c", T0) is TxResult.Invalid)
        val ok = Economy.earn(d, 100, "x", "same", T0) as TxResult.Ok
        assertEquals(1100L, ok.data.coins)
        assertTrue(Economy.earn(ok.data, 100, "x", "same", T0) is TxResult.Duplicate)
        val sp = Economy.spend(ok.data, 1100, "x", "spend1", T0) as TxResult.Ok
        assertEquals(0L, sp.data.coins)
        assertTrue(Economy.spend(sp.data, 1, "x", "spend2", T0) is TxResult.Insufficient)
    }

    @Test fun ledgerIsCappedButOneTimeMarkersStay() {
        var d = fresh()
        for (i in 0 until 300) d = (Economy.earn(d, 1, "t", "t$i", T0) as TxResult.Ok).data
        assertTrue(d.transactions.size <= 200)
        assertTrue(d.transactions.any { it.id == "once:welcome" })
        assertTrue(Economy.earn(d, 5, "again", "once:welcome", T0) is TxResult.Duplicate)
    }

    @Test fun ledgerSurvivesSaveAndLoad() {
        val d = fresh()
        val back = saveDataFromJson(d.toJson())
        assertEquals(d.transactions, back.transactions)
        assertEquals(d.coins, back.coins)
    }

    @Test fun freeShotWaits24RealHours() {
        val d = fresh()
        assertTrue(DailyRewards.freeShotStatus(d, T0).available)
        val a = DailyRewards.claimFreeShot(d, FreeShotTier.PERFECT, T0) as ClaimResult.Ok
        assertEquals(200L, a.coins)
        assertEquals(1200L, a.data.coins)
        val early = DailyRewards.claimFreeShot(a.data, FreeShotTier.BASIC, T0 + 23 * H)
        assertTrue(early is ClaimResult.NotReady)
        assertTrue(DailyRewards.claimFreeShot(a.data, FreeShotTier.BASIC, T0 + 24 * H) is ClaimResult.Ok)
    }

    @Test fun freeShotTiersPay50100200() {
        val d = fresh()
        assertEquals(50L, DailyRewards.freeShotCoins(FreeShotTier.BASIC))
        assertEquals(100L, DailyRewards.freeShotCoins(FreeShotTier.GOOD))
        assertEquals(200L, DailyRewards.freeShotCoins(FreeShotTier.PERFECT))
        assertEquals(1050L, (DailyRewards.claimFreeShot(d, FreeShotTier.BASIC, T0) as ClaimResult.Ok).data.coins)
    }

    @Test fun settingTheClockBackDoesNotGiveAnEarlyReward() {
        val d = fresh()
        val a = DailyRewards.claimFreeShot(d, FreeShotTier.GOOD, T0 + 10 * H) as ClaimResult.Ok
        // phone clock moved back to before the claim
        val st = DailyRewards.freeShotStatus(a.data, T0)
        assertFalse(st.available)
        assertTrue(st.clockWentBack)
        assertTrue(DailyRewards.claimFreeShot(a.data, FreeShotTier.GOOD, T0) is ClaimResult.NotReady)
        // and the remaining time is still a full 24 hours from the claim, not longer
        assertEquals(24 * H, st.remainingMs)
    }

    @Test fun clockMovedBackAfterTouchStillCountsFromLatestSeenTime() {
        val d = DailyRewards.touch(fresh(), T0 + 30 * H)
        assertEquals(T0 + 30 * H, DailyRewards.effectiveNow(d, T0))
    }

    @Test fun loginStreakGrowsResetsAndCyclesRewards() {
        var d = fresh()
        val cfg = EconomyConfig()
        var t = T0
        for (day in 1..8) {
            val r = DailyRewards.claimLogin(d, t) as ClaimResult.Ok
            assertEquals(day, r.streak)
            assertEquals(cfg.loginRewards[(day - 1) % 7], r.coins)
            d = r.data
            t += 25 * H
        }
        // miss two days: streak restarts at 1
        t += 60 * H
        val r = DailyRewards.claimLogin(d, t) as ClaimResult.Ok
        assertEquals(1, r.streak)
    }

    @Test fun loginCannotBeClaimedTwiceInADay() {
        val d = fresh()
        val a = DailyRewards.claimLogin(d, T0) as ClaimResult.Ok
        assertTrue(DailyRewards.claimLogin(a.data, T0 + H) is ClaimResult.NotReady)
    }

    @Test fun levelCurveIsIncreasingAndReaches50() {
        var prev = 0L
        for (l in 1 until 50) {
            val need = Progression.xpToAdvance(l)
            assertTrue(need > prev)
            prev = need
        }
        assertEquals(1, Progression.levelFor(0))
        val at50 = Progression.xpAtLevelStart(50)
        assertEquals(49, Progression.levelFor(at50 - 1))
        assertEquals(50, Progression.levelFor(at50))
        assertEquals(50, Progression.levelFor(at50 * 10))
        assertTrue(Progression.info(at50 * 10).maxed)
    }

    @Test fun levelUpPaysEachLevelOnce() {
        val d = fresh()
        val (d1, r1) = GameProgress.addXp(d, Progression.xpAtLevelStart(5), T0)
        assertEquals(listOf(2, 3, 4, 5), r1.levelsGained)
        assertTrue(r1.unlocked.contains("Silver striker"))
        val expected = (2..5).sumOf { Progression.levelUpCoins(it) }
        assertEquals(d.coins + expected, d1.coins)
        val (d2, r2) = GameProgress.addXp(d1, 1, T0)
        assertTrue(r2.levelsGained.isEmpty())
        assertEquals(d1.coins, d2.coins)
    }

    @Test fun matchRewardIsPaidOnlyOncePerMatch() {
        val d = fresh()
        val o = MatchOutcome(GameMode.CLASSIC, true, true, 5, 100, "m1", "MEDIUM")
        val (a, r) = GameProgress.rewardMatch(d, o, T0)
        assertEquals(80L, r.coins)
        assertTrue(a.coins >= d.coins + 80)
        val (b, r2) = GameProgress.rewardMatch(a, o, T0)
        assertEquals(a.coins, b.coins)
        assertEquals(0L, r2.coins)
    }

    @Test fun easyIsWorthLessThanExpertAndPracticePaysNoCoins() {
        val easy = GameProgress.matchCoins(MatchOutcome(GameMode.CLASSIC, true, true, 1, 1, "a", "EASY"))
        val exp = GameProgress.matchCoins(MatchOutcome(GameMode.CLASSIC, true, true, 1, 1, "b", "EXPERT"))
        assertTrue(easy < exp)
        assertEquals(0L, GameProgress.matchCoins(MatchOutcome(GameMode.PRACTICE, false, true, 1, 1, "c", null)))
        assertEquals(10L, GameProgress.matchCoins(MatchOutcome(GameMode.CLASSIC, true, false, 1, 1, "d", "EASY")))
        assertEquals(0L, GameProgress.matchCoins(MatchOutcome(GameMode.CLASSIC, false, false, 1, 1, "e", null)))
    }

    @Test fun shopRespectsLevelAndCoins() {
        val d = fresh()
        assertTrue(GameProgress.buyStriker(d, "silver", T0) is ShopResult.LevelTooLow)
        val lv5 = GameProgress.addXp(d, Progression.xpAtLevelStart(5), T0).first
        val bought = GameProgress.buyStriker(lv5, "silver", T0) as ShopResult.Ok
        assertEquals(lv5.coins - 300, bought.data.coins)
        assertTrue("silver" in bought.data.ownedStrikers)
        assertTrue(GameProgress.buyStriker(bought.data, "silver", T0) is ShopResult.AlreadyOwned)
        assertTrue(GameProgress.equipStriker(d, "silver") is ShopResult.NotOwned)
        val eq = GameProgress.equipStriker(bought.data, "silver") as ShopResult.Ok
        assertEquals("silver", eq.data.equippedStriker)
        val broke = lv5.copy(coins = 10)
        assertTrue(GameProgress.buyStriker(broke, "silver", T0) is ShopResult.NotEnoughCoins)
    }

    @Test fun catalogIsComplete() {
        assertTrue(Catalog.strikers.size >= 20)
        assertTrue(Catalog.boards.size >= 10)
        for (n in listOf("wood", "royal", "neon", "fire", "ice", "diamond", "mumbai", "maharaja", "champ")) assertNotNull(Catalog.findBoard(n))
        assertEquals(Catalog.strikers.size, Catalog.strikers.map { it.id }.toSet().size)
        assertEquals(Catalog.boards.size, Catalog.boards.map { it.id }.toSet().size)
        for (r in Rarity.values()) assertTrue("no striker of rarity $r", Catalog.strikers.any { it.rarity == r })
        for (s in Catalog.strikers) assertTrue(s.speed in 1..10 && s.power in 1..10 && s.control in 1..10 && s.precision in 1..10)
        assertNotNull(Catalog.findStriker("classic"))
        // the spec's unlock table
        assertEquals(5, Catalog.striker("silver").unlockLevel)
        assertEquals(10, Catalog.striker("golden").unlockLevel)
        assertEquals(15, Catalog.board("neon").unlockLevel)
        assertEquals(20, Catalog.striker("diamond").unlockLevel)
        assertEquals(25, Catalog.board("royal").unlockLevel)
        assertEquals(30, Catalog.striker("fire").unlockLevel)
        assertEquals(40, Catalog.board("maharaja").unlockLevel)
        assertEquals(50, Catalog.striker("champion").unlockLevel)
    }

    @Test fun strikerStatsOnlyChangeShotsByAFewPercent() {
        for (s in Catalog.strikers) {
            val m = com.aditya.carromlegends.catalog.StrikerStats.shotSpeedMultiplier(s)
            assertTrue(m in 0.97..1.04)
        }
    }
}
