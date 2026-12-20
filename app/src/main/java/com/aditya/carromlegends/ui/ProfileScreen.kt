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
                        .background(Brush.linearGradient(listOf(Color(0xFF3FA7D6), Color(0xFF1B4F8A))), RoundedCornerShape(14.dp)),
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
                Text("Music and sound switches are saved now; the audio itself arrives in a later version.", color = Palette.TextSoft, fontSize = 11.sp)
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
private fun Panel(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Palette.Panel, RoundedCornerShape(16.dp)).border(1.dp, Color(0x55F6BD3C), RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, color = Palette.GoldLight, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        content()
    }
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
