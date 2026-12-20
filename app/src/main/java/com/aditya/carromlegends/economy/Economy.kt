package com.aditya.carromlegends.economy

import com.aditya.carromlegends.save.SaveData
import com.aditya.carromlegends.save.Transaction

/** Every number that decides rewards and prices. Change here, never in game code. */
data class EconomyConfig(
    val welcomeCoins: Long = 1000,
    val winCoins: Map<String, Long> = mapOf("CLASSIC" to 80, "FREESTYLE" to 60),
    val lossCoins: Long = 10,
    val drawCoins: Long = 25,
    /** Winning against the computer pays more at higher levels, so the easy level cannot be farmed. */
    val aiWinMultiplier: Map<String, Double> = mapOf("EASY" to 0.4, "MEDIUM" to 1.0, "HARD" to 1.5, "EXPERT" to 2.0),
    /** Two-player matches on one phone pay little, because a second person on the same phone can simply let you win. */
    val localTwoPlayerWinMultiplier: Double = 0.25,
    val freeShotBasic: Long = 50,
    val freeShotGood: Long = 100,
    val freeShotPerfect: Long = 200,
    val loginRewards: List<Long> = listOf(50, 75, 100, 125, 150, 200, 300),
    val freeShotCooldownMs: Long = 24L * 60 * 60 * 1000,
    val loginCooldownMs: Long = 24L * 60 * 60 * 1000,
    /** Playing on after missing a day keeps the streak if the gap is shorter than this. */
    val loginStreakWindowMs: Long = 48L * 60 * 60 * 1000,
    val xpPlay: Long = 30,
    val xpWin: Long = 50,
    val xpPractice: Long = 5,
    val xpFreeShot: Long = 10,
    val maxTransactionsKept: Int = 200,
)

sealed class TxResult {
    data class Ok(val data: SaveData) : TxResult()
    /** The same transaction id was already applied. Nothing changed. */
    object Duplicate : TxResult()
    object Insufficient : TxResult()
    object Invalid : TxResult()
}

/**
 * The single place where the coin balance changes. Everything that adds or removes coins calls [earn] or [spend].
 * Each call needs a unique transaction id. Replaying an id (a double tap, a repeated callback) does nothing.
 * The balance can never go below zero.
 *
 * These are pure functions so they can be tested easily, and so a server-checked wallet can replace them later
 * without touching the rest of the game (see [CoinWalletService]).
 */
object Economy {
    /** Ids starting with this prefix are never dropped from the ledger, so one-time grants stay one-time. */
    const val ONCE_PREFIX = "once:"
    private const val MAX_AMOUNT = 1_000_000_000L

    fun earn(d: SaveData, amount: Long, reason: String, txId: String, nowUtcMs: Long, cfg: EconomyConfig = EconomyConfig()): TxResult {
        if (amount <= 0 || amount > MAX_AMOUNT || txId.isBlank()) return TxResult.Invalid
        if (d.transactions.any { it.id == txId }) return TxResult.Duplicate
        return TxResult.Ok(record(d, amount, reason, txId, nowUtcMs, cfg))
    }

    fun spend(d: SaveData, amount: Long, reason: String, txId: String, nowUtcMs: Long, cfg: EconomyConfig = EconomyConfig()): TxResult {
        if (amount <= 0 || amount > MAX_AMOUNT || txId.isBlank()) return TxResult.Invalid
        if (d.transactions.any { it.id == txId }) return TxResult.Duplicate
        if (d.coins < amount) return TxResult.Insufficient
        return TxResult.Ok(record(d, -amount, reason, txId, nowUtcMs, cfg))
    }

    private fun record(d: SaveData, delta: Long, reason: String, txId: String, now: Long, cfg: EconomyConfig): SaveData {
        val balance = (d.coins + delta).coerceAtLeast(0)
        val all = d.transactions + Transaction(txId, now, delta, reason, balance)
        val kept = if (all.size <= cfg.maxTransactionsKept) all else {
            // drop the oldest ordinary entries first; keep one-time markers
            var extra = all.size - cfg.maxTransactionsKept
            all.filter { t -> if (extra > 0 && !t.id.startsWith(ONCE_PREFIX)) { extra--; false } else true }
        }
        return d.copy(coins = balance, transactions = kept)
    }

    /** Gives the welcome gift once per install. */
    fun welcome(d: SaveData, nowUtcMs: Long, cfg: EconomyConfig = EconomyConfig()): SaveData =
        when (val r = earn(d, cfg.welcomeCoins, "Welcome gift", ONCE_PREFIX + "welcome", nowUtcMs, cfg)) {
            is TxResult.Ok -> r.data
            else -> d
        }
}

/** The part of the game that talks to a wallet. The local version works on the save file; an online version can ask a server. */
interface CoinWalletService {
    fun balance(): Long
    fun earn(amount: Long, reason: String, txId: String): TxResult
    fun spend(amount: Long, reason: String, txId: String): TxResult
}
