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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import com.aditya.carromlegends.economy.Progression
import com.aditya.carromlegends.save.SaveManager

@Composable
private fun FeatureShell(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize().background(Palette.background)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = Palette.GoldLight, fontSize = 34.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 12.dp))
                Text(title, color = Palette.GoldLight, fontSize = 26.sp, fontWeight = FontWeight.Black)
            }
            content()
        }
    }
}

@Composable
private fun Chip(text: String, color: Color) {
    Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(color, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 4.dp))
}

/** Online features that need a server. Honest about what exists: nothing fake is shown. */
@Composable
fun OnlineFeatureScreen(kind: String, onBack: () -> Unit) {
    val (title, headline, lines) = when (kind) {
        "friends" -> Triple(
            "Friends", "Play and chat with friends",
            listOf("Add friends by player code", "See who is online and invite them to a match", "Compare stats with friends"),
        )
        else -> Triple(
            "Online Multiplayer", "Real players, real-time matches",
            listOf("Quick Match against players of your level", "Private rooms with a code", "Ranked matches with the standard striker, so skill decides"),
        )
    }
    FeatureShell(title, onBack) {
        Panel(headline) {
            Chip("Coming soon: needs an online server", Color(0xFF8B4CE0))
            for (l in lines) Text("•  $l", color = Color.White, fontSize = 14.sp)
        }
        Panel("What is ready") {
            Text("The game already has the service layer that online play will plug into (player profile, wallet, matchmaking, match, leaderboard and cloud save interfaces) with offline versions behind them.", color = Palette.TextSoft, fontSize = 13.sp)
            Text("No online data is shown here because there is no server yet. Nothing on this screen is simulated.", color = Palette.TextSoft, fontSize = 13.sp)
        }
    }
}

/** Personal records from this phone's save. A global board needs a server. */
@Composable
fun LeaderboardScreen(save: SaveManager, onBack: () -> Unit) {
    val d = save.data
    val s = d.stats
    FeatureShell("Leaderboards", onBack) {
        Panel("Your records") {
            Row2("Level", "${Progression.levelFor(d.xp)}")
            Row2("Matches won", "${s.matchesWon}")
            Row2("Win rate", "${s.winPercent}%")
            Row2("Best win streak", "${s.bestStreak}")
            Row2("Coins pocketed", "${s.coinsPocketed}")
            Row2("Tournament wins", "${s.tournamentWins}")
            Row2("Coins now", "${d.coins}")
        }
        Panel("Global ranking") {
            Chip("Coming soon: needs an online server", Color(0xFF8B4CE0))
            Text("Global and friends rankings will appear here once online accounts exist. Until then these are your own records only.", color = Palette.TextSoft, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Row2(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Palette.TextSoft, fontSize = 14.sp)
        Text(value, color = Palette.GoldLight, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
