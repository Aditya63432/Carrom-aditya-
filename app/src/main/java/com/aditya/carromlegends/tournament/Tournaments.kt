package com.aditya.carromlegends.tournament

import com.aditya.carromlegends.ai.AiLevel
import com.aditya.carromlegends.economy.DailyRewards
import com.aditya.carromlegends.economy.Economy
import com.aditya.carromlegends.economy.GameProgress
import com.aditya.carromlegends.economy.TxResult
import com.aditya.carromlegends.save.SaveData
import org.json.JSONObject

enum class CupKind { DAILY, WEEKLY, STANDARD, CHAMPIONSHIP }

/**
 * A local cup. You play a ladder of matches against computer opponents; lose one and you are out.
 * Every opponent is a computer and is labelled as one. These are practice cups: nothing here is online.
 */
data class CupDef(
    val id: String,
    val name: String,
    val kind: CupKind,
    val entryFee: Long,
    val prize: Long,
    val minLevel: Int,
    val rounds: List<AiLevel>,
    /** Hours before the same cup can be entered again. 0 = no limit. */
    val cooldownHours: Int = 0,
    val winXp: Long = 100,
) {
    val roundNames: List<String>
        get() = rounds.indices.map { i ->
            when (rounds.size - i) { 1 -> "Final"; 2 -> "Semi-final"; 3 -> "Quarter-final"; else -> "Round ${i + 1}" }
        }
}

data class CupRun(val runId: String, val cupId: String, val round: Int, val opponents: List<String>) {
    fun encode(): String = JSONObject().put("run", runId).put("cup", cupId).put("round", round).put("opp", opponents.joinToString("|")).toString()
    companion object {
        fun decode(s: String): CupRun? = try {
            if (s.isBlank()) null else JSONObject(s).let { CupRun(it.getString("run"), it.getString("cup"), it.getInt("round"), it.getString("opp").split("|")) }
        } catch (e: Exception) { null }
    }
}

sealed class EnterResult {
    data class Ok(val data: SaveData) : EnterResult()
    data class Refused(val reason: String) : EnterResult()
}

sealed class RoundOutcome {
    data class NextRound(val data: SaveData) : RoundOutcome()
    data class Won(val data: SaveData, val prize: Long) : RoundOutcome()
    data class Eliminated(val data: SaveData) : RoundOutcome()
    data class Replay(val data: SaveData) : RoundOutcome()
    object NoActiveRun : RoundOutcome()
}

object Tournaments {
    val cups: List<CupDef> = listOf(
        CupDef("daily", "Daily Cup", CupKind.DAILY, 0, 150, 1, listOf(AiLevel.EASY, AiLevel.MEDIUM), cooldownHours = 24, winXp = 60),
        CupDef("beginner", "Beginner Cup", CupKind.STANDARD, 100, 250, 1, listOf(AiLevel.EASY, AiLevel.MEDIUM), winXp = 80),
        CupDef("weekly", "Weekly Cup", CupKind.WEEKLY, 300, 900, 5, listOf(AiLevel.MEDIUM, AiLevel.HARD, AiLevel.HARD), cooldownHours = 168, winXp = 150),
        CupDef("pro", "Pro Cup", CupKind.STANDARD, 500, 1200, 10, listOf(AiLevel.MEDIUM, AiLevel.HARD, AiLevel.HARD), winXp = 200),
        CupDef("champion", "Champion Cup", CupKind.STANDARD, 1000, 2500, 20, listOf(AiLevel.HARD, AiLevel.EXPERT, AiLevel.EXPERT), winXp = 350),
        CupDef("championship", "Championship", CupKind.CHAMPIONSHIP, 2000, 6000, 30, listOf(AiLevel.HARD, AiLevel.EXPERT, AiLevel.EXPERT, AiLevel.EXPERT), winXp = 600),
    )

    private val names = listOf("Arjun", "Meera", "Rohan", "Kavya", "Vikram", "Isha", "Karan", "Anaya", "Dev", "Tara", "Neel", "Riya", "Sameer", "Diya", "Kabir", "Zoya")

    fun cup(id: String): CupDef? = cups.firstOrNull { it.id == id }

    fun activeRun(d: SaveData): CupRun? = CupRun.decode(d.tournamentState)

    /** Computer opponent names for a run. Always shown with "(Computer)". */
    fun opponentsFor(runId: String, count: Int): List<String> {
        var h = runId.hashCode().toLong() and 0x7fffffffL
        val pool = names.toMutableList()
        val out = ArrayList<String>()
        repeat(count) {
            h = (h * 1103515245L + 12345L) and 0x7fffffffL
            out += pool.removeAt((h % pool.size).toInt())
        }
        return out
    }

    private fun lastEntryMs(d: SaveData, cupId: String): Long =
        d.claimHistory.filter { it.startsWith("tentry:$cupId:") }.mapNotNull { it.substringAfterLast(":").toLongOrNull() }.maxOrNull() ?: 0L

    /** Why this cup cannot be entered now, or null if it can. */
    fun refusal(d: SaveData, def: CupDef, deviceNowMs: Long): String? {
        if (activeRun(d) != null) return "Finish your current cup first."
        val level = GameProgress.level(d)
        if (level < def.minLevel) return "Reach level ${def.minLevel} to enter."
        if (d.coins < def.entryFee) return "You need ${def.entryFee} coins to enter."
        if (def.cooldownHours > 0) {
            val last = lastEntryMs(d, def.id)
            val left = last + def.cooldownHours * 3_600_000L - DailyRewards.effectiveNow(d, deviceNowMs)
            if (last > 0 && left > 0) return "Available again in ${(left + 3_599_999) / 3_600_000} h."
        }
        return null
    }

    fun enter(d0: SaveData, def: CupDef, deviceNowMs: Long, runId: String): EnterResult {
        refusal(d0, def, deviceNowMs)?.let { return EnterResult.Refused(it) }
        val now = DailyRewards.effectiveNow(d0, deviceNowMs)
        var d = d0
        if (def.entryFee > 0) {
            when (val r = Economy.spend(d, def.entryFee, "${def.name} entry", "tentry:$runId", now)) {
                is TxResult.Ok -> d = r.data
                else -> return EnterResult.Refused("Could not take the entry fee.")
            }
        }
        val run = CupRun(runId, def.id, 0, opponentsFor(runId, def.rounds.size))
        d = d.copy(
            tournamentState = run.encode(),
            claimHistory = (d.claimHistory + "tentry:${def.id}:$now").takeLast(100),
            highestSeenUtcMs = maxOf(d.highestSeenUtcMs, now),
        )
        return EnterResult.Ok(d)
    }

    private fun logResult(d: SaveData, def: CupDef, text: String, now: Long) =
        d.copy(tournamentHistory = (d.tournamentHistory + "$now|${def.name}|$text").takeLast(40))

    /** Applies the result of the current round's match. [humanWon] null = draw (the round is replayed). */
    fun reportResult(d0: SaveData, humanWon: Boolean?, deviceNowMs: Long): RoundOutcome {
        val run = activeRun(d0) ?: return RoundOutcome.NoActiveRun
        val def = cup(run.cupId) ?: return RoundOutcome.NoActiveRun.also { }
        val now = DailyRewards.effectiveNow(d0, deviceNowMs)
        if (humanWon == null) return RoundOutcome.Replay(d0)
        if (!humanWon) {
            val d = logResult(d0.copy(tournamentState = ""), def, "Out in ${def.roundNames[run.round]}", now)
            return RoundOutcome.Eliminated(d)
        }
        if (run.round + 1 < def.rounds.size) {
            return RoundOutcome.NextRound(d0.copy(tournamentState = run.copy(round = run.round + 1).encode()))
        }
        var d = d0.copy(tournamentState = "")
        if (def.prize > 0) {
            val r = Economy.earn(d, def.prize, "${def.name} prize", "tprize:${run.runId}", now)
            if (r is TxResult.Ok) d = r.data
        }
        d = GameProgress.addXp(d, def.winXp, now).first
        d = d.copy(stats = d.stats.copy(tournamentWins = d.stats.tournamentWins + 1))
        d = logResult(d, def, "Winner +${def.prize} coins", now)
        return RoundOutcome.Won(d, def.prize)
    }

    /** Gives up the active cup. The entry fee is not refunded. */
    fun forfeit(d: SaveData, deviceNowMs: Long): SaveData {
        val run = activeRun(d) ?: return d
        val def = cup(run.cupId) ?: return d.copy(tournamentState = "")
        return logResult(d.copy(tournamentState = ""), def, "Forfeited", DailyRewards.effectiveNow(d, deviceNowMs))
    }
}
