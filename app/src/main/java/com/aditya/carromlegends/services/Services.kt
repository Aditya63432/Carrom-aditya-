package com.aditya.carromlegends.services

import com.aditya.carromlegends.economy.CoinWalletService

/**
 * The seams where online play will connect. Each interface has an [Offline] implementation that says plainly
 * "not available" instead of inventing data. When a server exists, a new implementation replaces the offline one
 * and the screens do not change.
 */
sealed class ServiceResult<out T> {
    data class Success<T>(val value: T) : ServiceResult<T>()
    data class Unavailable(val reason: String = "Online features need a server and are not available yet.") : ServiceResult<Nothing>()
}

data class RemotePlayer(val id: String, val name: String, val level: Int)
data class LeaderboardEntry(val rank: Int, val player: RemotePlayer, val score: Long)

interface AuthenticationService { fun signIn(): ServiceResult<RemotePlayer>; fun signOut() }
interface PlayerProfileService { fun fetch(playerId: String): ServiceResult<RemotePlayer> }
interface MatchmakingService { fun findMatch(level: Int): ServiceResult<String> }
interface MultiplayerMatchService { fun join(matchId: String): ServiceResult<Unit>; fun sendShot(angle: Double, power: Double): ServiceResult<Unit> }
interface TournamentService { fun list(): ServiceResult<List<String>> }
interface LeaderboardService { fun top(count: Int): ServiceResult<List<LeaderboardEntry>> }
interface DailyRewardService { fun claim(): ServiceResult<Long> }
interface CloudSaveService { fun upload(json: String): ServiceResult<Unit>; fun download(): ServiceResult<String> }

/** Everything offline. */
object Offline :
    AuthenticationService, PlayerProfileService, MatchmakingService, MultiplayerMatchService,
    TournamentService, LeaderboardService, DailyRewardService, CloudSaveService {
    private val no = ServiceResult.Unavailable()
    override fun signIn() = no
    override fun signOut() {}
    override fun fetch(playerId: String) = no
    override fun findMatch(level: Int) = no
    override fun join(matchId: String) = no
    override fun sendShot(angle: Double, power: Double) = no
    override fun list() = no
    override fun top(count: Int) = no
    override fun claim() = no
    override fun upload(json: String) = no
    override fun download() = no
}

/** Services the game uses. Swap these when a backend is available. */
object Services {
    var auth: AuthenticationService = Offline
    var profiles: PlayerProfileService = Offline
    var matchmaking: MatchmakingService = Offline
    var matches: MultiplayerMatchService = Offline
    var tournaments: TournamentService = Offline
    var leaderboards: LeaderboardService = Offline
    var dailyRewards: DailyRewardService = Offline
    var cloudSave: CloudSaveService = Offline
    var wallet: CoinWalletService? = null
}
