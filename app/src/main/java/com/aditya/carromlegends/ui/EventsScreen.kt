package com.aditya.carromlegends.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aditya.carromlegends.catalog.Catalog
import com.aditya.carromlegends.economy.DailyRewards
import com.aditya.carromlegends.economy.EventState
import com.aditya.carromlegends.economy.Events
import com.aditya.carromlegends.save.SaveManager

/** Seasonal events. Dates are in game time, which cannot be moved backwards by changing the phone clock. */
@Composable
fun EventsScreen(save: SaveManager, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val fx = LocalFx.current
    val d = save.data
    val now = DailyRewards.effectiveNow(d, System.currentTimeMillis())
    Box(Modifier.fillMaxSize().background(Palette.background)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = Palette.GoldLight, fontSize = 34.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 12.dp))
                Text("Events", color = Palette.GoldLight, fontSize = 26.sp, fontWeight = FontWeight.Black)
            }
            Text("Earn event points by finishing matches (more for wins) while an event is running. Reward milestones can be claimed until a week after it ends.", color = Palette.TextSoft, fontSize = 12.sp)
            for (e in Events.all) {
                val st = Events.state(e, now)
                if (st == EventState.ENDED && now >= e.endMs + 7 * 86_400_000L) continue
                val pts = Events.points(d, e)
                Panel(e.name + when (st) { EventState.ACTIVE -> "  (live)"; EventState.UPCOMING -> "  (starts ${e.start})"; EventState.ENDED -> "  (ended)" }) {
                    Text(e.blurb + "  ${e.start} to ${e.end}", color = Palette.TextSoft, fontSize = 12.sp)
                    Text("Points: $pts   (+${e.pointsPerMatch} per match, +${e.pointsPerWin} more per win)", color = Palette.GoldLight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    val top = e.milestones.last().points
                    Box(Modifier.fillMaxWidth().height(8.dp).background(Color(0x44FFFFFF), RoundedCornerShape(4.dp))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth((pts.toFloat() / top).coerceIn(0f, 1f)).background(Palette.Teal, RoundedCornerShape(4.dp)))
                    }
                    for (m in e.milestones) {
                        val got = Events.claimed(d, e, m)
                        val can = pts >= m.points && !got && st != EventState.UPCOMING
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${m.points} points", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("${m.coins} coins" + (if (m.gems > 0) "  ${m.gems} gems" else "") + (m.puckId?.let { "  ${Catalog.puck(it).name} coins set" } ?: ""), color = Palette.TextSoft, fontSize = 12.sp)
                            }
                            when {
                                got -> Text("Claimed", color = Palette.Teal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                can -> GoldButton("Claim", Modifier.size(width = 92.dp, height = 40.dp)) { save.claimEvent(e, m)?.let { fx?.coins(it) } }
                                else -> Text("Locked", color = Color(0x88FFFFFF), fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
