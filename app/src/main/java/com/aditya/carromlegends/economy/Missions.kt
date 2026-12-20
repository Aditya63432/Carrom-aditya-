package com.aditya.carromlegends.economy

import com.aditya.carromlegends.save.SaveData

enum class Metric { PLAY, WIN, POCKET, WIN_HARD, FREE_SHOT }

data class MissionDef(val id: String, val title: String, val metric: Metric, val target: Int, val coins: Long, val xp: Long, val weekly: Boolean)

data class MissionView(val def: MissionDef, val progress: Int, val claimed: Boolean) {
    val done: Boolean get() = progress >= def.target
}

/**
 * Daily and weekly missions. Three daily missions rotate out of a pool of five; weekly missions are fixed.
 * Periods change by UTC day / UTC week of the protected game time, so changing the phone clock cannot refresh them early.
 */
object Missions {
    private const val DAY_MS = 86_400_000L

    val dailyPool = listOf(
        MissionDef("d_play3", "Play 3 matches", Metric.PLAY, 3, 60, 20, false),
        MissionDef("d_win1", "Win a match", Metric.WIN, 1, 80, 25, false),
        MissionDef("d_pocket10", "Pocket 10 coins", Metric.POCKET, 10, 70, 20, false),
        MissionDef("d_winhard", "Beat a Hard or Expert computer", Metric.WIN_HARD, 1, 150, 40, false),
        MissionDef("d_freeshot", "Take your daily free shot", Metric.FREE_SHOT, 1, 50, 10, false),
    )
    val weekly = listOf(
        MissionDef("w_play15", "Play 15 matches", Metric.PLAY, 15, 300, 80, true),
        MissionDef("w_win7", "Win 7 matches", Metric.WIN, 7, 500, 120, true),
        MissionDef("w_pocket80", "Pocket 80 coins", Metric.POCKET, 80, 400, 100, true),
    )

    fun dayKey(nowMs: Long): String = (nowMs / DAY_MS).toString()
    fun weekKey(nowMs: Long): String = ((nowMs / DAY_MS + 3) / 7).toString() // weeks start on Monday (epoch day 0 was a Thursday)

    fun activeDaily(dayKey: String): List<MissionDef> {
        val start = (dayKey.toLongOrNull() ?: 0L).mod(dailyPool.size.toLong()).toInt()
        return (0 until 3).map { dailyPool[(start + it) % dailyPool.size] }
    }

    /** Starts new periods when the day or week changed: progress and claims of the old period are cleared. */
    fun refresh(d: SaveData, deviceNowMs: Long): SaveData {
        val now = DailyRewards.effectiveNow(d, deviceNowMs)
        val dk = dayKey(now)
        val wk = weekKey(now)
        var m = d.missions
        var c = d.claimedMissions
        var out = d
        if (d.missionDayKey != dk) {
            val ids = dailyPool.map { it.id }.toSet()
            m = m.filterKeys { it !in ids }; c = c.filter { it !in ids }.toSet()
            out = out.copy(missionDayKey = dk)
        }
        if (d.missionWeekKey != wk) {
            val ids = weekly.map { it.id }.toSet()
            m = m.filterKeys { it !in ids }; c = c.filter { it !in ids }.toSet()
            out = out.copy(missionWeekKey = wk)
        }
        return out.copy(missions = m, claimedMissions = c)
    }

    fun current(d: SaveData): List<MissionView> =
        (activeDaily(d.missionDayKey) + weekly).map { MissionView(it, d.missions[it.id] ?: 0, it.id in d.claimedMissions) }

    /** Adds progress to every active mission with this metric. */
    fun record(d0: SaveData, metric: Metric, amount: Int, deviceNowMs: Long): SaveData {
        if (amount <= 0) return d0
        val d = refresh(d0, deviceNowMs)
        var m = d.missions
        for (def in activeDaily(d.missionDayKey) + weekly) {
            if (def.metric != metric || def.id in d.claimedMissions) continue
            m = m + (def.id to ((m[def.id] ?: 0) + amount).coerceAtMost(def.target))
        }
        return d.copy(missions = m)
    }

    fun claim(d0: SaveData, id: String, deviceNowMs: Long): Pair<SaveData, Long>? {
        val d = refresh(d0, deviceNowMs)
        val v = current(d).firstOrNull { it.def.id == id } ?: return null
        if (!v.done || v.claimed) return null
        val now = DailyRewards.effectiveNow(d, deviceNowMs)
        val key = if (v.def.weekly) d.missionWeekKey else d.missionDayKey
        val r = Economy.earn(d, v.def.coins, "Mission: ${v.def.title}", "mission:$id:$key", now) as? TxResult.Ok ?: return null
        val withClaim = r.data.copy(claimedMissions = r.data.claimedMissions + id)
        return GameProgress.addXp(withClaim, v.def.xp, now).first to v.def.coins
    }
}

data class AchievementDef(val id: String, val title: String, val description: String, val target: Int, val coins: Long, val xp: Long, val progress: (SaveData) -> Int)
data class AchievementView(val def: AchievementDef, val progress: Int, val claimed: Boolean) {
    val done: Boolean get() = progress >= def.target
}

object Achievements {
    /** Extra gems for the bigger achievements. */
    val gemRewards = mapOf("wins_10" to 2L, "wins_50" to 5L, "streak_7" to 5L, "cup_1" to 3L, "level_10" to 3L, "level_25" to 10L)

    val all: List<AchievementDef> = listOf(
        AchievementDef("first_win", "First Victory", "Win your first match", 1, 100, 30) { it.stats.matchesWon },
        AchievementDef("wins_10", "Rising Player", "Win 10 matches", 10, 300, 60) { it.stats.matchesWon },
        AchievementDef("wins_50", "Veteran", "Win 50 matches", 50, 1000, 200) { it.stats.matchesWon },
        AchievementDef("streak_3", "On a Roll", "Win 3 matches in a row", 3, 150, 40) { it.stats.bestStreak },
        AchievementDef("streak_7", "Unstoppable", "Win 7 matches in a row", 7, 600, 150) { it.stats.bestStreak },
        AchievementDef("pocket_100", "Sharp Eye", "Pocket 100 coins", 100, 200, 50) { it.stats.coinsPocketed },
        AchievementDef("pocket_500", "Coin Collector", "Pocket 500 coins", 500, 700, 150) { it.stats.coinsPocketed },
        AchievementDef("level_10", "Level 10", "Reach level 10", 10, 400, 0) { Progression.levelFor(it.xp) },
        AchievementDef("level_25", "Level 25", "Reach level 25", 25, 1200, 0) { Progression.levelFor(it.xp) },
        AchievementDef("cup_1", "Cup Winner", "Win a tournament cup", 1, 300, 80) { it.stats.tournamentWins },
        AchievementDef("strikers_5", "Striker Collector", "Own 5 strikers", 5, 300, 60) { it.ownedStrikers.size },
        AchievementDef("boards_5", "Board Collector", "Own 5 boards", 5, 300, 60) { it.ownedBoards.size },
        AchievementDef("login_7", "Loyal Player", "Reach a 7 day login streak", 7, 500, 100) { it.loginStreak },
    )

    fun views(d: SaveData): List<AchievementView> =
        all.map { AchievementView(it, minOf(it.progress(d), it.target), it.id in d.claimedAchievements) }

    fun claim(d: SaveData, id: String, deviceNowMs: Long): Pair<SaveData, Long>? {
        val v = views(d).firstOrNull { it.def.id == id } ?: return null
        if (!v.done || v.claimed) return null
        val now = DailyRewards.effectiveNow(d, deviceNowMs)
        val r = Economy.earn(d, v.def.coins, "Achievement: ${v.def.title}", "${Economy.ONCE_PREFIX}ach:$id", now) as? TxResult.Ok ?: return null
        val withClaim = Gems.earn(r.data.copy(claimedAchievements = r.data.claimedAchievements + id), gemRewards[id] ?: 0L, "ach:$id")
        return GameProgress.addXp(withClaim, v.def.xp, now).first to v.def.coins
    }

    /** Achievements that are finished but not yet claimed. */
    fun unclaimed(d: SaveData): Int = views(d).count { it.done && !it.claimed }
}
