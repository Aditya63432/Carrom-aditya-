package com.aditya.carromlegends.save

import org.json.JSONArray
import org.json.JSONObject

/** Counters shown on the profile. */
data class Stats(
    val matchesPlayed: Int = 0,
    val matchesWon: Int = 0,
    val matchesLost: Int = 0,
    val matchesDrawn: Int = 0,
    val tournamentWins: Int = 0,
    val coinsPocketed: Int = 0,
    val queensPocketed: Int = 0,
    val perfectShots: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val playSeconds: Long = 0,
) {
    val winPercent: Int get() = if (matchesPlayed == 0) 0 else (matchesWon * 100.0 / matchesPlayed).toInt()
}

data class Settings(
    val music: Boolean = true,
    val sound: Boolean = true,
    val vibration: Boolean = true,
)

/** One line of the coin ledger. [id] is unique, so replaying the same transaction does nothing. */
data class Transaction(
    val id: String,
    val atUtcMs: Long,
    val delta: Long,
    val reason: String,
    val balanceAfter: Long,
)

/**
 * Everything the game remembers. The model already holds the fields the later phases need
 * (economy, progression, inventory, missions, tournaments) so the save format stays stable.
 * [version] lets future builds migrate older saves.
 */
data class SaveData(
    val version: Int = CURRENT_VERSION,
    val installId: String = "",
    val name: String = "Player",
    val avatar: Int = 0,
    val coins: Long = 0,
    val xp: Long = 0,
    /** Premium currency. It is only earned in the game (chests, events, achievements), never bought. */
    val gems: Long = 0,
    val equippedPuck: String = "",
    val ownedStrikers: Set<String> = emptySet(),
    val ownedBoards: Set<String> = emptySet(),
    val ownedCosmetics: Set<String> = emptySet(),
    val strikerLevels: Map<String, Int> = emptyMap(),
    val equippedStriker: String = "",
    val equippedBoard: String = "",
    val achievements: Map<String, Int> = emptyMap(),
    val claimedAchievements: Set<String> = emptySet(),
    val missions: Map<String, Int> = emptyMap(),
    val claimedMissions: Set<String> = emptySet(),
    val missionDayKey: String = "",
    val missionWeekKey: String = "",
    val lastFreeShotClaimUtcMs: Long = 0,
    val lastLoginClaimUtcMs: Long = 0,
    val loginStreak: Int = 0,
    /** The latest real time the game has ever seen. A clock set back before this is detected. */
    val highestSeenUtcMs: Long = 0,
    val tournamentState: String = "",
    val tournamentHistory: List<String> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val claimHistory: List<String> = emptyList(),
    val stats: Stats = Stats(),
    val settings: Settings = Settings(),
) {
    companion object {
        const val CURRENT_VERSION = 1
    }

    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("version", version)
        o.put("installId", installId)
        o.put("name", name)
        o.put("avatar", avatar)
        o.put("coins", coins)
        o.put("xp", xp)
        o.put("gems", gems)
        o.put("equippedPuck", equippedPuck)
        o.put("ownedStrikers", JSONArray(ownedStrikers.sorted()))
        o.put("ownedBoards", JSONArray(ownedBoards.sorted()))
        o.put("ownedCosmetics", JSONArray(ownedCosmetics.sorted()))
        o.put("strikerLevels", mapToJson(strikerLevels))
        o.put("equippedStriker", equippedStriker)
        o.put("equippedBoard", equippedBoard)
        o.put("achievements", mapToJson(achievements))
        o.put("claimedAchievements", JSONArray(claimedAchievements.sorted()))
        o.put("missions", mapToJson(missions))
        o.put("claimedMissions", JSONArray(claimedMissions.sorted()))
        o.put("missionDayKey", missionDayKey)
        o.put("missionWeekKey", missionWeekKey)
        o.put("lastFreeShotClaimUtcMs", lastFreeShotClaimUtcMs)
        o.put("lastLoginClaimUtcMs", lastLoginClaimUtcMs)
        o.put("loginStreak", loginStreak)
        o.put("highestSeenUtcMs", highestSeenUtcMs)
        o.put("tournamentState", tournamentState)
        o.put("tournamentHistory", JSONArray(tournamentHistory))
        o.put(
            "transactions",
            JSONArray().also { a ->
                transactions.forEach { t ->
                    a.put(JSONObject().put("id", t.id).put("at", t.atUtcMs).put("d", t.delta).put("r", t.reason).put("b", t.balanceAfter))
                }
            },
        )
        o.put("claimHistory", JSONArray(claimHistory))
        o.put(
            "stats",
            JSONObject()
                .put("played", stats.matchesPlayed).put("won", stats.matchesWon).put("lost", stats.matchesLost)
                .put("drawn", stats.matchesDrawn).put("tWins", stats.tournamentWins).put("coins", stats.coinsPocketed)
                .put("queens", stats.queensPocketed).put("perfect", stats.perfectShots)
                .put("streak", stats.currentStreak).put("best", stats.bestStreak).put("secs", stats.playSeconds),
        )
        o.put("settings", JSONObject().put("music", settings.music).put("sound", settings.sound).put("vibration", settings.vibration))
        return o
    }

    private fun mapToJson(m: Map<String, Int>): JSONObject {
        val o = JSONObject()
        m.toSortedMap().forEach { (k, v) -> o.put(k, v) }
        return o
    }
}

private fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).map { getString(it) }

private fun JSONObject?.ints(): Map<String, Int> {
    if (this == null) return emptyMap()
    val out = LinkedHashMap<String, Int>()
    val it = keys()
    while (it.hasNext()) {
        val k = it.next()
        out[k] = getInt(k)
    }
    return out
}

/** Reads a save. Missing fields fall back to defaults, so adding a field never breaks old saves. Throws on malformed JSON. */
fun saveDataFromJson(o: JSONObject): SaveData {
    val d = SaveData()
    val st = o.optJSONObject("stats")
    val se = o.optJSONObject("settings")
    val tx = o.optJSONArray("transactions")
    return SaveData(
        version = o.optInt("version", 1),
        installId = o.optString("installId", d.installId),
        name = o.optString("name", d.name).ifBlank { d.name },
        avatar = o.optInt("avatar", 0),
        coins = o.optLong("coins", 0).coerceAtLeast(0),
        xp = o.optLong("xp", 0).coerceAtLeast(0),
        gems = o.optLong("gems", 0).coerceAtLeast(0),
        equippedPuck = o.optString("equippedPuck", ""),
        ownedStrikers = o.optJSONArray("ownedStrikers").strings().toSet(),
        ownedBoards = o.optJSONArray("ownedBoards").strings().toSet(),
        ownedCosmetics = o.optJSONArray("ownedCosmetics").strings().toSet(),
        strikerLevels = o.optJSONObject("strikerLevels").ints(),
        equippedStriker = o.optString("equippedStriker", ""),
        equippedBoard = o.optString("equippedBoard", ""),
        achievements = o.optJSONObject("achievements").ints(),
        claimedAchievements = o.optJSONArray("claimedAchievements").strings().toSet(),
        missions = o.optJSONObject("missions").ints(),
        claimedMissions = o.optJSONArray("claimedMissions").strings().toSet(),
        missionDayKey = o.optString("missionDayKey", ""),
        missionWeekKey = o.optString("missionWeekKey", ""),
        lastFreeShotClaimUtcMs = o.optLong("lastFreeShotClaimUtcMs", 0),
        lastLoginClaimUtcMs = o.optLong("lastLoginClaimUtcMs", 0),
        loginStreak = o.optInt("loginStreak", 0),
        highestSeenUtcMs = o.optLong("highestSeenUtcMs", 0),
        tournamentState = o.optString("tournamentState", ""),
        tournamentHistory = o.optJSONArray("tournamentHistory").strings(),
        transactions = if (tx == null) emptyList() else (0 until tx.length()).map {
            val t = tx.getJSONObject(it)
            Transaction(t.getString("id"), t.getLong("at"), t.getLong("d"), t.getString("r"), t.getLong("b"))
        },
        claimHistory = o.optJSONArray("claimHistory").strings(),
        stats = if (st == null) Stats() else Stats(
            st.optInt("played", 0), st.optInt("won", 0), st.optInt("lost", 0), st.optInt("drawn", 0),
            st.optInt("tWins", 0), st.optInt("coins", 0), st.optInt("queens", 0), st.optInt("perfect", 0),
            st.optInt("streak", 0), st.optInt("best", 0), st.optLong("secs", 0),
        ),
        settings = if (se == null) Settings() else Settings(se.optBoolean("music", true), se.optBoolean("sound", true), se.optBoolean("vibration", true)),
    )
}
