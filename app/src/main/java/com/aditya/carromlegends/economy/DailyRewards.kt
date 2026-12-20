package com.aditya.carromlegends.economy

import com.aditya.carromlegends.save.SaveData

enum class FreeShotTier { BASIC, GOOD, PERFECT }

data class DailyStatus(
    /** True if the reward can be claimed right now. */
    val available: Boolean,
    /** Milliseconds until it can be claimed (0 if available). */
    val remainingMs: Long,
    /** True if the device clock is earlier than a time the game has already seen. */
    val clockWentBack: Boolean,
)

sealed class ClaimResult {
    data class Ok(val data: SaveData, val coins: Long, val streak: Int = 0) : ClaimResult()
    data class NotReady(val remainingMs: Long) : ClaimResult()
    object Failed : ClaimResult()
}

/**
 * Daily free shot and daily login reward. Both use real elapsed time (24 hours), not calendar days.
 *
 * Clock protection: the game remembers the latest time it ever saw ([SaveData.highestSeenUtcMs]).
 * The time used for every check is max(device time, that remembered time), so setting the phone clock back
 * never makes a reward available sooner. (Setting it forward can still skip waiting; only a server can stop that,
 * which is why [CloudSaveService] and a server wallet are part of the online plan.)
 */
object DailyRewards {
    fun effectiveNow(d: SaveData, deviceNowUtcMs: Long): Long = maxOf(deviceNowUtcMs, d.highestSeenUtcMs)

    /** Call whenever the game opens or a reward is claimed. */
    fun touch(d: SaveData, deviceNowUtcMs: Long): SaveData =
        if (deviceNowUtcMs > d.highestSeenUtcMs) d.copy(highestSeenUtcMs = deviceNowUtcMs) else d

    private fun status(d: SaveData, last: Long, cooldown: Long, deviceNow: Long): DailyStatus {
        val now = effectiveNow(d, deviceNow)
        val back = deviceNow < d.highestSeenUtcMs - 60_000 // one minute of slack for normal clock corrections
        if (last <= 0L) return DailyStatus(true, 0, back)
        val left = (last + cooldown - now).coerceAtLeast(0)
        return DailyStatus(left == 0L, left, back)
    }

    fun freeShotStatus(d: SaveData, deviceNowUtcMs: Long, cfg: EconomyConfig = EconomyConfig()) =
        status(d, d.lastFreeShotClaimUtcMs, cfg.freeShotCooldownMs, deviceNowUtcMs)

    fun loginStatus(d: SaveData, deviceNowUtcMs: Long, cfg: EconomyConfig = EconomyConfig()) =
        status(d, d.lastLoginClaimUtcMs, cfg.loginCooldownMs, deviceNowUtcMs)

    fun freeShotCoins(tier: FreeShotTier, cfg: EconomyConfig = EconomyConfig()): Long = when (tier) {
        FreeShotTier.BASIC -> cfg.freeShotBasic
        FreeShotTier.GOOD -> cfg.freeShotGood
        FreeShotTier.PERFECT -> cfg.freeShotPerfect
    }

    fun claimFreeShot(d0: SaveData, tier: FreeShotTier, deviceNowUtcMs: Long, cfg: EconomyConfig = EconomyConfig()): ClaimResult {
        val st = freeShotStatus(d0, deviceNowUtcMs, cfg)
        if (!st.available) return ClaimResult.NotReady(st.remainingMs)
        val now = effectiveNow(d0, deviceNowUtcMs)
        val coins = freeShotCoins(tier, cfg)
        val r = Economy.earn(d0, coins, "Daily free shot (${tier.name.lowercase()})", "freeshot:$now", now, cfg)
        if (r !is TxResult.Ok) return ClaimResult.Failed
        val d = r.data.copy(
            lastFreeShotClaimUtcMs = now,
            highestSeenUtcMs = maxOf(d0.highestSeenUtcMs, now),
            xp = r.data.xp + cfg.xpFreeShot,
            claimHistory = (r.data.claimHistory + "freeshot:$now:${tier.name}:$coins").takeLast(100),
        )
        return ClaimResult.Ok(d, coins)
    }

    /** The streak that claiming right now would give. */
    fun nextStreak(d: SaveData, deviceNowUtcMs: Long, cfg: EconomyConfig = EconomyConfig()): Int {
        val now = effectiveNow(d, deviceNowUtcMs)
        return if (d.lastLoginClaimUtcMs <= 0L || now - d.lastLoginClaimUtcMs >= cfg.loginStreakWindowMs) 1 else d.loginStreak + 1
    }

    fun loginRewardFor(streak: Int, cfg: EconomyConfig = EconomyConfig()): Long =
        cfg.loginRewards[(streak - 1).coerceAtLeast(0) % cfg.loginRewards.size]

    fun claimLogin(d0: SaveData, deviceNowUtcMs: Long, cfg: EconomyConfig = EconomyConfig()): ClaimResult {
        val st = loginStatus(d0, deviceNowUtcMs, cfg)
        if (!st.available) return ClaimResult.NotReady(st.remainingMs)
        val now = effectiveNow(d0, deviceNowUtcMs)
        val streak = nextStreak(d0, deviceNowUtcMs, cfg)
        val coins = loginRewardFor(streak, cfg)
        val r = Economy.earn(d0, coins, "Daily login reward (day $streak)", "login:$now", now, cfg)
        if (r !is TxResult.Ok) return ClaimResult.Failed
        val d = r.data.copy(
            lastLoginClaimUtcMs = now,
            loginStreak = streak,
            highestSeenUtcMs = maxOf(d0.highestSeenUtcMs, now),
            claimHistory = (r.data.claimHistory + "login:$now:day$streak:$coins").takeLast(100),
        )
        return ClaimResult.Ok(d, coins, streak)
    }
}
