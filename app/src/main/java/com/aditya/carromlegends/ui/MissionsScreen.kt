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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aditya.carromlegends.economy.Achievements
import com.aditya.carromlegends.economy.Missions
import com.aditya.carromlegends.save.SaveManager

@Composable
fun MissionsScreen(save: SaveManager, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val fx = LocalFx.current
    var tab by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { save.refreshMissions() }
    val d = save.data
    val missions = Missions.current(d)
    val daily = missions.filter { !it.def.weekly }
    val weekly = missions.filter { it.def.weekly }
    val ach = Achievements.views(d)

    Box(Modifier.fillMaxSize().background(Palette.background)) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = Palette.GoldLight, fontSize = 34.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 12.dp))
                Text("Missions", color = Palette.GoldLight, fontSize = 26.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                Text("${d.coins} coins", color = Palette.Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((i, t) in listOf("Daily", "Weekly", "Achievements").withIndex()) {
                    val badge = when (i) { 0 -> daily.count { it.done && !it.claimed }; 1 -> weekly.count { it.done && !it.claimed }; else -> Achievements.unclaimed(d) }
                    Box(
                        Modifier.weight(1f).height(38.dp).background(if (tab == i) Palette.Gold else Color(0x33FFFFFF), RoundedCornerShape(19.dp)).clickable { tab = i },
                        contentAlignment = Alignment.Center,
                    ) { Text(t + if (badge > 0) " ($badge)" else "", color = if (tab == i) Color(0xFF2B0C5E) else Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1) }
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tab == 0) Text("New daily missions every 24 hours of game time.", color = Palette.TextSoft, fontSize = 12.sp)
                if (tab == 1) Text("Weekly missions restart on Monday (UTC).", color = Palette.TextSoft, fontSize = 12.sp)
                if (tab < 2) {
                    for (m in if (tab == 0) daily else weekly) {
                        Item(m.def.title, "${m.def.coins} coins  +${m.def.xp} XP", m.progress, m.def.target, m.claimed) {
                            save.claimMission(m.def.id)?.let { fx?.coins(it) }
                        }
                    }
                } else {
                    for (a in ach) {
                        Item(a.def.title, a.def.description + "  •  ${a.def.coins} coins", a.progress, a.def.target, a.claimed) {
                            save.claimAchievement(a.def.id)?.let { fx?.coins(it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Item(title: String, sub: String, progress: Int, target: Int, claimed: Boolean, onClaim: () -> Unit) {
    val done = progress >= target
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().background(Palette.Panel, shape).border(1.dp, if (done && !claimed) Palette.Gold else Color(0x44FFFFFF), shape).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Palette.TextSoft, fontSize = 11.sp)
            Box(Modifier.fillMaxWidth().height(8.dp).background(Color(0x44FFFFFF), RoundedCornerShape(4.dp))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth((progress.toFloat() / target).coerceIn(0f, 1f)).background(if (done) Color(0xFF1F9D6B) else Palette.Teal, RoundedCornerShape(4.dp)))
            }
            Text("$progress / $target", color = Palette.TextSoft, fontSize = 10.sp)
        }
        when {
            claimed -> Text("Claimed", color = Palette.Teal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            done -> GoldButton("Claim", Modifier.size(width = 92.dp, height = 40.dp), onClick = onClaim)
            else -> Text("Locked", color = Color(0x88FFFFFF), fontSize = 12.sp)
        }
    }
}
