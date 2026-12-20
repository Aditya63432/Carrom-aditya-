package com.aditya.carromlegends

import com.aditya.carromlegends.economy.Achievements
import com.aditya.carromlegends.economy.GameProgress
import com.aditya.carromlegends.economy.Metric
import com.aditya.carromlegends.economy.Missions
import com.aditya.carromlegends.save.SaveData
import com.aditya.carromlegends.save.Stats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MissionsTest {
    private val DAY = 86_400_000L
    private val T0 = 1_800_000_000_000L
    private fun fresh() = Missions.refresh(GameProgress.ensureStarted(SaveData(), T0), T0)

    @Test fun threeDailyAndThreeWeeklyAreActive() {
        val v = Missions.current(fresh())
        assertEquals(3, v.count { !it.def.weekly })
        assertEquals(3, v.count { it.def.weekly })
    }

    @Test fun progressCapsAndClaimPaysOnce() {
        var d = fresh()
        val daily = Missions.current(d).first { !it.def.weekly }
        d = Missions.record(d, daily.def.metric, 100, T0)
        val p = Missions.current(d).first { it.def.id == daily.def.id }
        assertEquals(p.def.target, p.progress)
        val before = d.coins
        val (d2, coins) = Missions.claim(d, daily.def.id, T0)!!
        assertEquals(daily.def.coins, coins)
        assertTrue(d2.coins >= before + coins)
        assertNull(Missions.claim(d2, daily.def.id, T0))
    }

    @Test fun cannotClaimUnfinished() {
        val d = fresh()
        assertNull(Missions.claim(d, Missions.current(d).first().def.id, T0))
    }

    @Test fun dailyResetsNextDayButWeeklyKeepsProgress() {
        var d = fresh()
        d = Missions.record(d, Metric.PLAY, 2, T0)
        d = Missions.record(d, Metric.WIN, 1, T0)
        val weeklyBefore = Missions.current(d).filter { it.def.weekly }.sumOf { it.progress }
        val next = Missions.refresh(d, T0 + DAY)
        assertTrue(Missions.current(next).filter { !it.def.weekly }.all { it.progress == 0 })
        if (Missions.weekKey(T0) == Missions.weekKey(T0 + DAY)) {
            assertEquals(weeklyBefore, Missions.current(next).filter { it.def.weekly }.sumOf { it.progress })
        }
    }

    @Test fun clockRollbackDoesNotResetMissions() {
        var d = fresh().copy(highestSeenUtcMs = T0 + 3 * DAY)
        d = Missions.refresh(d, T0 + 3 * DAY)
        val key = d.missionDayKey
        d = Missions.refresh(d, T0) // device clock set back
        assertEquals(key, d.missionDayKey)
    }

    @Test fun achievementsUnlockFromStatsAndPayOnce() {
        var d = fresh().copy(stats = Stats(matchesWon = 1, matchesPlayed = 1))
        assertTrue(Achievements.views(d).first { it.def.id == "first_win" }.done)
        val r = Achievements.claim(d, "first_win", T0)!!
        d = r.first
        assertEquals(100L, r.second)
        assertNull(Achievements.claim(d, "first_win", T0))
        assertNull(Achievements.claim(d, "wins_50", T0))
        assertFalse(Achievements.views(d).first { it.def.id == "wins_50" }.done)
    }

    @Test fun achievementProgressIsCappedAtTarget() {
        val d = fresh().copy(stats = Stats(matchesWon = 500))
        val v = Achievements.views(d).first { it.def.id == "wins_10" }
        assertEquals(10, v.progress)
        assertNotNull(v)
    }
}
