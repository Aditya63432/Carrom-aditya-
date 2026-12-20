package com.aditya.carromlegends.save

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aditya.carromlegends.game.GameMode
import java.util.UUID

/** What happened in a finished match, from the human player's side. */
data class MatchOutcome(
    val mode: GameMode,
    val vsComputer: Boolean,
    /** true = the human won, false = lost, null = draw. */
    val humanWon: Boolean?,
    val coinsPocketed: Int,
    val seconds: Long,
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
        data = d
        if (r.source == LoadSource.FRESH || d !== r.data) persist(d)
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

    fun recordMatch(o: MatchOutcome) = update { it.withMatch(o) }

    fun setName(name: String) = update { it.copy(name = name.trim().take(16).ifBlank { "Player" }) }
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
