package com.aditya.carromlegends.economy

import com.aditya.carromlegends.catalog.Catalog
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.save.MatchOutcome
import com.aditya.carromlegends.save.SaveData

data class MatchReward(
    val coins: Long, val xp: Long, val levelsGained: List<Int>, val levelUpCoins: Long, val unlocked: List<String>,
    val chest: ChestReward? = null,
) {
    companion object { val NONE = MatchReward(0, 0, emptyList(), 0, emptyList()) }
}

sealed class ShopResult {
    data class Ok(val data: SaveData) : ShopResult()
    data class LevelTooLow(val needed: Int) : ShopResult()
    object NotEnoughCoins : ShopResult()
    object AlreadyOwned : ShopResult()
    object NotOwned : ShopResult()
    object Unknown : ShopResult()
}

/** Rules that turn what happens in the game into coins, XP, levels, purchases and equipment. Pure and testable. */
object GameProgress {
    /** A fresh save gets the welcome gift, the starter striker and board, and them equipped. Safe to call every launch. */
    fun ensureStarted(d0: SaveData, nowUtcMs: Long, cfg: EconomyConfig = EconomyConfig()): SaveData {
        var d = Economy.welcome(d0, nowUtcMs, cfg)
        val free = Catalog.strikers.filter { it.price == 0L }.map { it.id }
        val freeB = Catalog.boards.filter { it.price == 0L }.map { it.id }
        d = d.copy(ownedStrikers = d.ownedStrikers + free, ownedBoards = d.ownedBoards + freeB)
        if (d.equippedStriker !in d.ownedStrikers) d = d.copy(equippedStriker = Catalog.strikers[0].id)
        if (d.equippedBoard !in d.ownedBoards) d = d.copy(equippedBoard = Catalog.boards[0].id)
        d = d.copy(ownedCosmetics = d.ownedCosmetics + "puck:classic")
        if (d.equippedPuck.isEmpty() || "puck:${d.equippedPuck}" !in d.ownedCosmetics) d = d.copy(equippedPuck = "classic")
        return DailyRewards.touch(d, nowUtcMs)
    }

    fun level(d: SaveData, pc: ProgressionConfig = ProgressionConfig()): Int = Progression.levelFor(d.xp, pc)

    /** Adds XP and pays level-up rewards (each level exactly once). */
    fun addXp(d0: SaveData, xp: Long, nowUtcMs: Long, cfg: EconomyConfig = EconomyConfig(), pc: ProgressionConfig = ProgressionConfig()): Pair<SaveData, MatchReward> {
        if (xp <= 0) return d0 to MatchReward.NONE
        val before = Progression.levelFor(d0.xp, pc)
        var d = d0.copy(xp = d0.xp + xp)
        val after = Progression.levelFor(d.xp, pc)
        val gained = (before + 1..after).toList()
        var bonus = 0L
        val unlocked = ArrayList<String>()
        for (l in gained) {
            val c = Progression.levelUpCoins(l, pc)
            val r = Economy.earn(d, c, "Reached level $l", "${Economy.ONCE_PREFIX}level:$l", nowUtcMs, cfg)
            if (r is TxResult.Ok) { d = r.data; bonus += c }
            unlocked += Progression.unlocksAt(l)
        }
        return d to MatchReward(0, xp, gained, bonus, unlocked)
    }

    fun matchCoins(o: MatchOutcome, cfg: EconomyConfig = EconomyConfig()): Long {
        if (o.mode == GameMode.PRACTICE) return 0
        return when (o.humanWon) {
            true -> {
                val base = (cfg.winCoins[o.mode.name] ?: 50L).toDouble()
                val mult = if (o.vsComputer) (cfg.aiWinMultiplier[o.aiLevel ?: "MEDIUM"] ?: 1.0) else cfg.localTwoPlayerWinMultiplier
                (base * mult).toLong().coerceAtLeast(1)
            }
            false -> if (o.vsComputer) cfg.lossCoins else 0
            null -> if (o.vsComputer) cfg.drawCoins else 0
        }
    }

    fun matchXp(o: MatchOutcome, cfg: EconomyConfig = EconomyConfig()): Long = when {
        o.mode == GameMode.PRACTICE -> cfg.xpPractice
        o.humanWon == true -> cfg.xpPlay + cfg.xpWin
        else -> cfg.xpPlay
    }

    /** Pays coins and XP for a finished match once. A match id that was already paid does nothing. */
    fun rewardMatch(d0: SaveData, o: MatchOutcome, nowUtcMs: Long, cfg: EconomyConfig = EconomyConfig(), pc: ProgressionConfig = ProgressionConfig()): Pair<SaveData, MatchReward> {
        if (o.matchId.isBlank()) return d0 to MatchReward.NONE
        val marker = "match:${o.matchId}"
        if (marker in d0.claimHistory) return d0 to MatchReward.NONE
        var d = d0.copy(claimHistory = (d0.claimHistory + marker).takeLast(100))
        val coins = matchCoins(o, cfg)
        if (coins > 0) {
            val r = Economy.earn(d, coins, "Match reward", marker, nowUtcMs, cfg)
            if (r is TxResult.Ok) d = r.data
        }
        var chest: ChestReward? = null
        if (o.humanWon == true && o.vsComputer && o.mode != GameMode.PRACTICE) {
            Chests.open(d, o.matchId, Chests.tierFor(o.aiLevel), nowUtcMs)?.let { d = it.first; chest = it.second }
        }
        val (d2, xr) = addXp(d, matchXp(o, cfg), nowUtcMs, cfg, pc)
        return d2 to xr.copy(coins = coins, chest = chest)
    }

    fun buyStriker(d: SaveData, id: String, nowUtcMs: Long, cfg: EconomyConfig = EconomyConfig()): ShopResult {
        val def = Catalog.findStriker(id) ?: return ShopResult.Unknown
        if (id in d.ownedStrikers) return ShopResult.AlreadyOwned
        if (level(d) < def.unlockLevel) return ShopResult.LevelTooLow(def.unlockLevel)
        return when (val r = Economy.spend(d, def.price, "Bought ${def.name} striker", "buy:striker:$id", nowUtcMs, cfg)) {
            is TxResult.Ok -> ShopResult.Ok(r.data.copy(ownedStrikers = r.data.ownedStrikers + id))
            TxResult.Insufficient -> ShopResult.NotEnoughCoins
            TxResult.Duplicate -> ShopResult.AlreadyOwned
            TxResult.Invalid -> ShopResult.Unknown
        }
    }

    fun buyBoard(d: SaveData, id: String, nowUtcMs: Long, cfg: EconomyConfig = EconomyConfig()): ShopResult {
        val def = Catalog.findBoard(id) ?: return ShopResult.Unknown
        if (id in d.ownedBoards) return ShopResult.AlreadyOwned
        if (level(d) < def.unlockLevel) return ShopResult.LevelTooLow(def.unlockLevel)
        return when (val r = Economy.spend(d, def.price, "Bought ${def.name} board", "buy:board:$id", nowUtcMs, cfg)) {
            is TxResult.Ok -> ShopResult.Ok(r.data.copy(ownedBoards = r.data.ownedBoards + id))
            TxResult.Insufficient -> ShopResult.NotEnoughCoins
            TxResult.Duplicate -> ShopResult.AlreadyOwned
            TxResult.Invalid -> ShopResult.Unknown
        }
    }

    fun buyPuck(d: SaveData, id: String, nowUtcMs: Long, cfg: EconomyConfig = EconomyConfig()): ShopResult {
        val def = Catalog.findPuck(id) ?: return ShopResult.Unknown
        if ("puck:$id" in d.ownedCosmetics) return ShopResult.AlreadyOwned
        if (level(d) < def.unlockLevel) return ShopResult.LevelTooLow(def.unlockLevel)
        if (def.gemPrice > 0) {
            val g = Gems.spend(d, def.gemPrice, "buy:puck:$id") ?: return ShopResult.NotEnoughCoins
            return ShopResult.Ok(g.copy(ownedCosmetics = g.ownedCosmetics + "puck:$id"))
        }
        return when (val r = Economy.spend(d, def.price, "Bought ${def.name} coins", "buy:puck:$id", nowUtcMs, cfg)) {
            is TxResult.Ok -> ShopResult.Ok(r.data.copy(ownedCosmetics = r.data.ownedCosmetics + "puck:$id"))
            TxResult.Insufficient -> ShopResult.NotEnoughCoins
            TxResult.Duplicate -> ShopResult.AlreadyOwned
            TxResult.Invalid -> ShopResult.Unknown
        }
    }

    fun equipPuck(d: SaveData, id: String): ShopResult =
        if (Catalog.findPuck(id) == null) ShopResult.Unknown
        else if ("puck:$id" !in d.ownedCosmetics) ShopResult.NotOwned
        else ShopResult.Ok(d.copy(equippedPuck = id))

    fun equipStriker(d: SaveData, id: String): ShopResult =
        if (Catalog.findStriker(id) == null) ShopResult.Unknown
        else if (id !in d.ownedStrikers) ShopResult.NotOwned
        else ShopResult.Ok(d.copy(equippedStriker = id))

    fun equipBoard(d: SaveData, id: String): ShopResult =
        if (Catalog.findBoard(id) == null) ShopResult.Unknown
        else if (id !in d.ownedBoards) ShopResult.NotOwned
        else ShopResult.Ok(d.copy(equippedBoard = id))
}
