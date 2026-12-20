package com.aditya.carromlegends.save

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.economy.ClaimResult
import com.aditya.carromlegends.economy.DailyRewards
import com.aditya.carromlegends.economy.FreeShotTier
import com.aditya.carromlegends.economy.GameProgress
import com.aditya.carromlegends.economy.Achievements
import com.aditya.carromlegends.economy.EventDef
import com.aditya.carromlegends.economy.Events
import com.aditya.carromlegends.economy.Milestone
import com.aditya.carromlegends.economy.Metric
import com.aditya.carromlegends.economy.Missions
import com.aditya.carromlegends.economy.MatchReward
import com.aditya.carromlegends.economy.ShopResult
import java.util.UUID

/** What happened in a finished match, from the human player's side. */
data class MatchOutcome(
    val mode: GameMode,
    val vsComputer: Boolean,
    /** true = the human won, false = lost, null = draw. */
    val humanWon: Boolean?,
    val coinsPocketed: Int,
    val seconds: Long,
    /** Unique per match. A reward is paid once per id. Empty = no reward (used by older tests). */
    val matchId: String = "",
    val aiLevel: String? = null,
)

/**
 * Holds the live save data for the UI and writes every change to disk.
 * All changes go through [update], so there is one place that touches the save.
 */
class SaveManager(private val repo: SaveRepository) {
    var data: SaveData by mutableStateOf(SaveData())
        private set

    /** True if the last load had to fall back to the backup or start fresh because of damage. */
    var recoveredFromDamage: Boolean = false
        private set

    init {
        val r = repo.load()
        recoveredFromDamage = r.recoveredFromCorruption
        var d = r.data
        if (d.installId.isBlank()) d = d.copy(installId = UUID.randomUUID().toString())
        d = Missions.refresh(GameProgress.ensureStarted(d, System.currentTimeMillis()), System.currentTimeMillis())
        data = d
        persist(d)
    }

    @Synchronized
    fun update(change: (SaveData) -> SaveData) {
        val next = change(data)
        data = next
        persist(next)
    }

    private fun persist(d: SaveData) {
        try {
            repo.save(d)
        } catch (e: Exception) {
            // Storage full or unavailable: keep playing with the in-memory copy.
        }
    }

    /** The reward from the latest finished match, shown on the result dialog. */
    var lastReward: MatchReward by mutableStateOf(MatchReward.NONE)
        private set

    fun recordMatch(o: MatchOutcome): MatchReward {
        var reward = MatchReward.NONE
        update {
            val now = System.currentTimeMillis()
            val (d0, r) = GameProgress.rewardMatch(it.withMatch(o), o, now)
            reward = r
            var d = d0
            if (o.mode != GameMode.PRACTICE) {
                d = Missions.record(d, Metric.PLAY, 1, now)
                if (o.humanWon == true) {
                    d = Missions.record(d, Metric.WIN, 1, now)
                    if (o.vsComputer && (o.aiLevel == "HARD" || o.aiLevel == "EXPERT")) d = Missions.record(d, Metric.WIN_HARD, 1, now)
                }
            }
            if (o.mode != GameMode.PRACTICE) d = Events.record(d, o.humanWon == true, now)
            Missions.record(d, Metric.POCKET, o.coinsPocketed, now)
        }
        lastReward = reward
        return reward
    }

    private fun shop(r: ShopResult): ShopResult {
        if (r is ShopResult.Ok) update { r.data }
        return r
    }
    fun buyStriker(id: String) = shop(GameProgress.buyStriker(data, id, System.currentTimeMillis()))
    fun buyBoard(id: String) = shop(GameProgress.buyBoard(data, id, System.currentTimeMillis()))
    fun buyPuck(id: String) = shop(GameProgress.buyPuck(data, id, System.currentTimeMillis()))
    fun equipPuck(id: String) = shop(GameProgress.equipPuck(data, id))
    fun claimEvent(e: EventDef, m: Milestone): Long? {
        val r = Events.claim(data, e, m, System.currentTimeMillis()) ?: return null
        update { r.first }
        return r.second
    }
    fun equipStriker(id: String) = shop(GameProgress.equipStriker(data, id))
    fun equipBoard(id: String) = shop(GameProgress.equipBoard(data, id))

    fun claimFreeShot(tier: FreeShotTier): ClaimResult {
        val r = claim { DailyRewards.claimFreeShot(it, tier, System.currentTimeMillis()) }
        if (r is ClaimResult.Ok) update { Missions.record(it, Metric.FREE_SHOT, 1, System.currentTimeMillis()) }
        return r
    }

    fun refreshMissions() = update { Missions.refresh(it, System.currentTimeMillis()) }

    /** Returns the coins paid, or null if nothing could be claimed. */
    fun claimMission(id: String): Long? {
        val r = Missions.claim(data, id, System.currentTimeMillis()) ?: return null
        update { r.first }
        return r.second
    }

    fun claimAchievement(id: String): Long? {
        val r = Achievements.claim(data, id, System.currentTimeMillis()) ?: return null
        update { r.first }
        return r.second
    }
    fun claimLogin(): ClaimResult = claim { DailyRewards.claimLogin(it, System.currentTimeMillis()) }

    private fun claim(f: (SaveData) -> ClaimResult): ClaimResult {
        val r = f(data)
        if (r is ClaimResult.Ok) update { r.data }
        return r
    }

    fun enterCup(def: com.aditya.carromlegends.tournament.CupDef): com.aditya.carromlegends.tournament.EnterResult {
        val r = com.aditya.carromlegends.tournament.Tournaments.enter(data, def, System.currentTimeMillis(), UUID.randomUUID().toString())
        if (r is com.aditya.carromlegends.tournament.EnterResult.Ok) update { r.data }
        return r
    }

    fun reportCupResult(humanWon: Boolean?): com.aditya.carromlegends.tournament.RoundOutcome {
        val r = com.aditya.carromlegends.tournament.Tournaments.reportResult(data, humanWon, System.currentTimeMillis())
        val nd = when (r) {
            is com.aditya.carromlegends.tournament.RoundOutcome.NextRound -> r.data
            is com.aditya.carromlegends.tournament.RoundOutcome.Won -> r.data
            is com.aditya.carromlegends.tournament.RoundOutcome.Eliminated -> r.data
            is com.aditya.carromlegends.tournament.RoundOutcome.Replay -> r.data
            else -> null
        }
        if (nd != null) update { nd }
        return r
    }

    fun forfeitCup() = update { com.aditya.carromlegends.tournament.Tournaments.forfeit(it, System.currentTimeMillis()) }

    /** Remembers the latest time seen. Call on app start and when a screen opens. */
    fun touchClock() = update { DailyRewards.touch(it, System.currentTimeMillis()) }

    fun setName(name: String) = update { it.copy(name = name.trim().take(16).ifBlank { "Player" }) }
    fun setAvatar(i: Int) = update { it.copy(avatar = i.coerceIn(0, 7)) }
    fun setSettings(s: Settings) = update { it.copy(settings = s) }
}

/** Pure update of the statistics after a match, so it can be tested without any UI. */
fun SaveData.withMatch(o: MatchOutcome): SaveData {
    val s = stats
    if (o.mode == GameMode.PRACTICE) {
        return copy(stats = s.copy(coinsPocketed = s.coinsPocketed + o.coinsPocketed, playSeconds = s.playSeconds + o.seconds))
    }
    val won = o.humanWon == true
    val lost = o.humanWon == false
    val streak = if (won) s.currentStreak + 1 else 0
    return copy(
        stats = s.copy(
            matchesPlayed = s.matchesPlayed + 1,
            matchesWon = s.matchesWon + if (won) 1 else 0,
            matchesLost = s.matchesLost + if (lost) 1 else 0,
            matchesDrawn = s.matchesDrawn + if (o.humanWon == null) 1 else 0,
            currentStreak = streak,
            bestStreak = maxOf(s.bestStreak, streak),
            coinsPocketed = s.coinsPocketed + o.coinsPocketed,
            playSeconds = s.playSeconds + o.seconds,
        ),
    )
}
