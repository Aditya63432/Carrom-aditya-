package com.aditya.carromlegends.economy

import com.aditya.carromlegends.save.SaveData
import java.time.LocalDate
import java.time.ZoneOffset

data class Milestone(val points: Int, val coins: Long, val gems: Long, val puckId: String? = null)

/** A seasonal event: earn points by playing during the dates, claim milestone rewards. Dates are in UTC game time. */
data class EventDef(
    val id: String, val name: String, val blurb: String, val start: String, val end: String,
    val pointsPerMatch: Int, val pointsPerWin: Int, val milestones: List<Milestone>,
) {
    val startMs: Long get() = LocalDate.parse(start).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    /** The end date is the last day of the event, inclusive. */
    val endMs: Long get() = LocalDate.parse(end).plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

enum class EventState { UPCOMING, ACTIVE, ENDED }

object Events {
    val all: List<EventDef> = listOf(
        EventDef("winter26", "Winter Carnival", "Play through the holidays and fill the reward track.", "2026-12-15", "2027-01-05", 3, 10,
            listOf(Milestone(30, 150, 0), Milestone(80, 300, 2), Milestone(150, 500, 3), Milestone(250, 800, 5, "ice"), Milestone(400, 1500, 10))),
        EventDef("republic27", "Champions Week", "A week of wins. Beat the computer to climb.", "2027-01-20", "2027-01-27", 3, 10,
            listOf(Milestone(30, 150, 0), Milestone(80, 300, 2), Milestone(150, 600, 4), Milestone(250, 1000, 6))),
        EventDef("spring27", "Spring Colours", "Bright boards, bright rewards.", "2027-03-01", "2027-03-14", 3, 10,
            listOf(Milestone(30, 150, 0), Milestone(80, 300, 2), Milestone(150, 500, 3, "neon"), Milestone(300, 1200, 8))),
        EventDef("monsoon27", "Monsoon Masters", "Rainy-day tournament season.", "2027-07-01", "2027-07-21", 3, 10,
            listOf(Milestone(40, 200, 1), Milestone(100, 400, 3), Milestone(200, 800, 5), Milestone(350, 1500, 10))),
        EventDef("lights27", "Festival of Lights", "Light up the board with golden rewards.", "2027-10-20", "2027-11-05", 3, 10,
            listOf(Milestone(40, 200, 1), Milestone(100, 400, 3), Milestone(200, 800, 5, "royal"), Milestone(350, 1500, 10))),
    )

    fun state(e: EventDef, nowMs: Long): EventState = when {
        nowMs < e.startMs -> EventState.UPCOMING
        nowMs >= e.endMs -> EventState.ENDED
        else -> EventState.ACTIVE
    }

    fun active(nowMs: Long): EventDef? = all.firstOrNull { state(it, nowMs) == EventState.ACTIVE }
    fun points(d: SaveData, e: EventDef): Int = d.missions["ev:${e.id}"] ?: 0
    private fun claimKey(e: EventDef, m: Milestone) = "evc:${e.id}:${m.points}"
    fun claimed(d: SaveData, e: EventDef, m: Milestone) = claimKey(e, m) in d.claimedMissions

    /** Adds event points for a finished match, if an event is running. */
    fun record(d: SaveData, won: Boolean, deviceNowMs: Long): SaveData {
        val now = DailyRewards.effectiveNow(d, deviceNowMs)
        val e = active(now) ?: return d
        val add = e.pointsPerMatch + if (won) e.pointsPerWin else 0
        return d.copy(missions = d.missions + ("ev:${e.id}" to (points(d, e) + add)))
    }

    fun claim(d: SaveData, e: EventDef, m: Milestone, deviceNowMs: Long): Pair<SaveData, Long>? {
        val now = DailyRewards.effectiveNow(d, deviceNowMs)
        // rewards of an event can be claimed until 7 days after it ends
        if (now < e.startMs || now >= e.endMs + 7 * 86_400_000L) return null
        if (points(d, e) < m.points || claimed(d, e, m)) return null
        val r = Economy.earn(d, m.coins, "${e.name} reward", "${Economy.ONCE_PREFIX}${claimKey(e, m)}", now) as? TxResult.Ok ?: return null
        var nd = Gems.earn(r.data.copy(claimedMissions = r.data.claimedMissions + claimKey(e, m)), m.gems, claimKey(e, m))
        if (m.puckId != null) nd = nd.copy(ownedCosmetics = nd.ownedCosmetics + "puck:${m.puckId}")
        return nd to m.coins
    }
}
