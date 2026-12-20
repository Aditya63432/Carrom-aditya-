package com.aditya.carromlegends.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aditya.carromlegends.save.SaveManager

@Composable
fun ProfileScreen(save: SaveManager, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val d = save.data
    var name by remember { mutableStateOf(d.name) }
    Box(Modifier.fillMaxSize().background(Palette.background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("‹", color = Palette.GoldLight, fontSize = 34.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 8.dp))
                Text("Profile", color = Palette.GoldLight, fontSize = 26.sp, fontWeight = FontWeight.Black)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(64.dp)
                        .border(2.dp, Palette.Gold, RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(Avatars.colors(d.avatar)), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text(d.name.take(1).uppercase(), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold) }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(16) },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            GoldButton("Save name", Modifier.fillMaxWidth(), enabled = name.trim().isNotEmpty() && name.trim() != d.name) { save.setName(name) }

            Panel("Avatar") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in Avatars.styles.indices) {
                        Box(
                            Modifier.weight(1f).height(36.dp)
                                .background(Brush.linearGradient(Avatars.colors(i)), androidx.compose.foundation.shape.CircleShape)
                                .border(if (d.avatar == i) 3.dp else 1.dp, if (d.avatar == i) Palette.GoldLight else Color(0x55FFFFFF), androidx.compose.foundation.shape.CircleShape)
                                .clickable { save.setAvatar(i) },
                        )
                    }
                }
            }

            Panel("Collection") {
                StatRow("Level", "${com.aditya.carromlegends.economy.Progression.levelFor(d.xp)}")
                StatRow("Equipped striker", com.aditya.carromlegends.catalog.Catalog.striker(d.equippedStriker).name)
                StatRow("Strikers owned", "${d.ownedStrikers.size} / ${com.aditya.carromlegends.catalog.Catalog.strikers.size}")
                StatRow("Boards unlocked", "${d.ownedBoards.size} / ${com.aditya.carromlegends.catalog.Catalog.boards.size}")
                StatRow("Achievements claimed", "${d.claimedAchievements.size} / ${com.aditya.carromlegends.economy.Achievements.all.size}")
            }

            Panel("Statistics") {
                StatRow("Matches played", "${d.stats.matchesPlayed}")
                StatRow("Won", "${d.stats.matchesWon}")
                StatRow("Lost", "${d.stats.matchesLost}")
                StatRow("Drawn", "${d.stats.matchesDrawn}")
                StatRow("Win rate", "${d.stats.winPercent}%")
                StatRow("Current win streak", "${d.stats.currentStreak}")
                StatRow("Best win streak", "${d.stats.bestStreak}")
                StatRow("Coins pocketed", "${d.stats.coinsPocketed}")
                StatRow("Time played", formatTime(d.stats.playSeconds))
            }

            Panel("Settings") {
                ToggleRow("Music", d.settings.music) { save.setSettings(d.settings.copy(music = it)) }
                ToggleRow("Sound effects", d.settings.sound) { save.setSettings(d.settings.copy(sound = it)) }
                ToggleRow("Vibration", d.settings.vibration) { save.setSettings(d.settings.copy(vibration = it)) }
                Text("All sounds and music are generated inside the app. Settings are saved.", color = Palette.TextSoft, fontSize = 11.sp)
            }
            if (save.recoveredFromDamage) {
                Text("Your save file was damaged and has been recovered from a backup or reset.", color = Color(0xFFFFB4A8), fontSize = 12.sp)
            }
            Text("Saved on this phone only. It is not protected against someone editing the phone's files.", color = Color(0x99FFFFFF), fontSize = 11.sp)
        }
    }
}

private fun formatTime(secs: Long): String {
    val h = secs / 3600
    val m = (secs % 3600) / 60
    return if (h > 0) "${h}h ${m}m" else "${m}m ${secs % 60}s"
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Palette.TextSoft, fontSize = 14.sp)
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ToggleRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 15.sp)
        Switch(checked = on, onCheckedChange = onChange)
    }
}
