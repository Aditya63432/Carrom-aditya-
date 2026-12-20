package com.aditya.carromlegends

import com.aditya.carromlegends.economy.GameProgress
import com.aditya.carromlegends.economy.Progression
import com.aditya.carromlegends.save.SaveData
import com.aditya.carromlegends.tournament.EnterResult
import com.aditya.carromlegends.tournament.RoundOutcome
import com.aditya.carromlegends.tournament.Tournaments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TournamentTest {
    private val T0 = 1_800_000_000_000L
    private val H = 3_600_000L
    private fun fresh() = GameProgress.ensureStarted(SaveData(), T0)
    private fun enter(d: SaveData, id: String, now: Long = T0, run: String = "r1") =
        Tournaments.enter(d, Tournaments.cup(id)!!, now, run)

    @Test fun enteringTakesTheFeeOnce() {
        val d = fresh()
        val e = enter(d, "beginner") as EnterResult.Ok
        assertEquals(d.coins - 100, e.data.coins)
        assertNotNull(Tournaments.activeRun(e.data))
        assertTrue(Tournaments.enter(e.data, Tournaments.cup("beginner")!!, T0, "r2") is EnterResult.Refused)
    }

    @Test fun levelAndCoinRequirementsAreEnforced() {
        val d = fresh()
        assertTrue(enter(d, "pro") is EnterResult.Refused)
        val lv = GameProgress.addXp(d, Progression.xpAtLevelStart(10), T0).first
        assertTrue(enter(lv, "pro") is EnterResult.Ok)
        assertTrue(enter(lv.copy(coins = 100), "pro") is EnterResult.Refused)
    }

    @Test fun winningEveryRoundPaysThePrizeOnce() {
        var cur = (enter(fresh(), "beginner") as EnterResult.Ok).data
        val afterFee = cur.coins
        cur = (Tournaments.reportResult(cur, true, T0) as RoundOutcome.NextRound).data
        val r2 = Tournaments.reportResult(cur, true, T0) as RoundOutcome.Won
        assertEquals(250L, r2.prize)
        assertTrue(r2.data.coins >= afterFee + 250)
        assertNull(Tournaments.activeRun(r2.data))
        assertEquals(1, r2.data.stats.tournamentWins)
        assertTrue(Tournaments.reportResult(r2.data, true, T0) is RoundOutcome.NoActiveRun)
    }

    @Test fun losingEliminatesAndKeepsTheFeeGone() {
        val cur = (enter(fresh(), "beginner") as EnterResult.Ok).data
        val out = Tournaments.reportResult(cur, false, T0) as RoundOutcome.Eliminated
        assertEquals(cur.coins, out.data.coins)
        assertNull(Tournaments.activeRun(out.data))
        assertTrue(out.data.tournamentHistory.isNotEmpty())
    }

    @Test fun drawReplaysTheRound() {
        val cur = (enter(fresh(), "beginner") as EnterResult.Ok).data
        val r = Tournaments.reportResult(cur, null, T0) as RoundOutcome.Replay
        assertEquals(0, Tournaments.activeRun(r.data)!!.round)
    }

    @Test fun dailyCupHasA24HourCooldownAndSurvivesClockRollback() {
        val cur = (enter(fresh(), "daily", T0) as EnterResult.Ok).data
        val done = (Tournaments.reportResult(cur, false, T0) as RoundOutcome.Eliminated).data
        val daily = Tournaments.cup("daily")!!
        assertNotNull(Tournaments.refusal(done, daily, T0 + 23 * H))
        assertNull(Tournaments.refusal(done, daily, T0 + 24 * H))
        val seen = done.copy(highestSeenUtcMs = T0 + 5 * H)
        assertNotNull(Tournaments.refusal(seen, daily, T0 - 100 * H))
    }

    @Test fun opponentsAreDistinctAndStateRoundTrips() {
        assertEquals(4, Tournaments.opponentsFor("abc", 4).toSet().size)
        val cur = (enter(fresh(), "beginner") as EnterResult.Ok).data
        assertEquals(cur.tournamentState, Tournaments.activeRun(cur)!!.encode())
    }

    @Test fun forfeitClearsTheRun() {
        val cur = (enter(fresh(), "beginner") as EnterResult.Ok).data
        assertNull(Tournaments.activeRun(Tournaments.forfeit(cur, T0)))
    }
}
