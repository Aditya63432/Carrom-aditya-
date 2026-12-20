package com.aditya.carromlegends.economy

import com.aditya.carromlegends.catalog.Catalog
import com.aditya.carromlegends.catalog.Rarity
import com.aditya.carromlegends.save.SaveData

/** Gems: the premium currency. Earned in game only; each grant has a unique id so it is paid once. */
object Gems {
    fun earn(d: SaveData, amount: Long, txId: String): SaveData {
        if (amount <= 0) return d
        val marker = "g:$txId"
        if (marker in d.claimHistory) return d
        return d.copy(gems = d.gems + amount, claimHistory = (d.claimHistory + marker).takeLast(150))
    }

    fun spend(d: SaveData, amount: Long, txId: String): SaveData? {
        if (amount <= 0 || d.gems < amount) return null
        val marker = "g:$txId"
        if (marker in d.claimHistory) return null
        return d.copy(gems = d.gems - amount, claimHistory = (d.claimHistory + marker).takeLast(150))
    }
}

enum class ChestTier(val label: String) { WOODEN("Wooden"), SILVER("Silver"), GOLDEN("Golden") }

data class ChestReward(val tier: ChestTier, val coins: Long, val gems: Long, val puckId: String?)

/**
 * Victory chests. Opening is instant (no timers, nothing to pay). The contents come from the match id, so
 * they are fixed for that match and cannot be re-rolled by repeating an action.
 */
object Chests {
    fun tierFor(aiLevel: String?): ChestTier = when (aiLevel) {
        "HARD", "EXPERT" -> ChestTier.GOLDEN
        "MEDIUM" -> ChestTier.SILVER
        else -> ChestTier.WOODEN
    }

    private fun rnd(seed: String): java.util.Random = java.util.Random(seed.hashCode().toLong() * 2654435761L)

    fun roll(matchId: String, tier: ChestTier, d: SaveData): ChestReward {
        val r = rnd("chest:$matchId")
        val coins: Long
        var gems = 0L
        var puck: String? = null
        when (tier) {
            ChestTier.WOODEN -> { coins = 30L + r.nextInt(31); if (r.nextInt(10) == 0) gems = 1 }
            ChestTier.SILVER -> { coins = 60L + r.nextInt(61); if (r.nextInt(100) < 30) gems = 1 }
            ChestTier.GOLDEN -> {
                coins = 120L + r.nextInt(131)
                if (r.nextInt(100) < 60) gems = 2L + r.nextInt(2)
                if (r.nextInt(100) < 8) {
                    val level = Progression.levelFor(d.xp)
                    val pool = Catalog.pucks.filter { it.gemPrice == 0L && it.price > 0 && "puck:${it.id}" !in d.ownedCosmetics && it.rarity != Rarity.COMMON && level >= it.unlockLevel }
                    if (pool.isNotEmpty()) puck = pool[r.nextInt(pool.size)].id
                }
            }
        }
        return ChestReward(tier, coins, gems, puck)
    }

    fun open(d0: SaveData, matchId: String, tier: ChestTier, nowMs: Long): Pair<SaveData, ChestReward>? {
        val reward = roll(matchId, tier, d0)
        val r = Economy.earn(d0, reward.coins, "${tier.label} chest", "chest:$matchId", nowMs) as? TxResult.Ok ?: return null
        var d = Gems.earn(r.data, reward.gems, "chest:$matchId")
        if (reward.puckId != null) d = d.copy(ownedCosmetics = d.ownedCosmetics + "puck:${reward.puckId}")
        return d to reward
    }
}
