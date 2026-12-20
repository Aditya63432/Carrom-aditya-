package com.aditya.carromlegends.economy

import com.aditya.carromlegends.catalog.Catalog

/** XP needed to get from one level to the next: base + step * k + curve * k^2, where k = level - 1. Tune freely. */
data class ProgressionConfig(
    val maxLevel: Int = 50,
    val base: Double = 60.0,
    val step: Double = 25.0,
    val curve: Double = 1.2,
    val levelUpCoinsBase: Long = 100,
    val levelUpCoinsPerLevel: Long = 25,
)

data class LevelInfo(val level: Int, val xpIntoLevel: Long, val xpForNext: Long, val maxed: Boolean) {
    val fraction: Float get() = if (maxed || xpForNext <= 0) 1f else (xpIntoLevel.toFloat() / xpForNext).coerceIn(0f, 1f)
}

object Progression {
    /** XP required to advance from [level] to level + 1. */
    fun xpToAdvance(level: Int, cfg: ProgressionConfig = ProgressionConfig()): Long {
        val k = (level - 1).coerceAtLeast(0)
        return (cfg.base + cfg.step * k + cfg.curve * k * k).toLong()
    }

    /** Total XP at which a level begins. Level 1 begins at 0. */
    fun xpAtLevelStart(level: Int, cfg: ProgressionConfig = ProgressionConfig()): Long {
        var sum = 0L
        for (l in 1 until level.coerceIn(1, cfg.maxLevel)) sum += xpToAdvance(l, cfg)
        return sum
    }

    fun info(totalXp: Long, cfg: ProgressionConfig = ProgressionConfig()): LevelInfo {
        var level = 1
        var left = totalXp.coerceAtLeast(0)
        while (level < cfg.maxLevel) {
            val need = xpToAdvance(level, cfg)
            if (left < need) return LevelInfo(level, left, need, false)
            left -= need
            level++
        }
        return LevelInfo(cfg.maxLevel, 0, 0, true)
    }

    fun levelFor(totalXp: Long, cfg: ProgressionConfig = ProgressionConfig()): Int = info(totalXp, cfg).level

    /** Coins given when reaching [level]. */
    fun levelUpCoins(level: Int, cfg: ProgressionConfig = ProgressionConfig()): Long =
        cfg.levelUpCoinsBase + cfg.levelUpCoinsPerLevel * level

    /** Names of the strikers and boards that become available at exactly this level. */
    fun unlocksAt(level: Int): List<String> =
        Catalog.strikers.filter { it.unlockLevel == level }.map { "${it.name} striker" } +
            Catalog.boards.filter { it.unlockLevel == level }.map { "${it.name} board" }
}
