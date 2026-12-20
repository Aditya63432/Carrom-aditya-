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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.aditya.carromlegends.ai.AiLevel
import com.aditya.carromlegends.audio.LocalAudio
import com.aditya.carromlegends.audio.Sfx
import com.aditya.carromlegends.save.SaveManager
import com.aditya.carromlegends.tournament.CupDef
import com.aditya.carromlegends.tournament.CupKind
import com.aditya.carromlegends.tournament.EnterResult
import com.aditya.carromlegends.tournament.Tournaments

/** Local practice cups against computer opponents. [onPlayRound] starts the match for the current round. */
@Composable
fun TournamentScreen(save: SaveManager, lastMessage: String, onPlayRound: (AiLevel) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val audio = LocalAudio.current
    var message by remember { mutableStateOf(lastMessage) }
    val d = save.data
    val run = Tournaments.activeRun(d)
    val activeDef = run?.let { Tournaments.cup(it.cupId) }
    val now = System.currentTimeMillis()

    Box(Modifier.fillMaxSize().background(Palette.background)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = Palette.GoldLight, fontSize = 34.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 12.dp))
                Text("Tournaments", color = Palette.GoldLight, fontSize = 26.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                Text("${d.coins} coins", color = Palette.Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Text("Practice cups. Every opponent is a computer, clearly labelled. Online tournaments need a server and are not available yet.", color = Palette.TextSoft, fontSize = 12.sp)
            if (message.isNotEmpty()) Text(message, color = Palette.Teal, fontSize = 14.sp, fontWeight = FontWeight.Bold)

            if (run != null && activeDef != null) {
                Panel("${activeDef.name} in progress") {
                    for (i in activeDef.rounds.indices) {
                        val state = if (i < run.round) "Won" else if (i == run.round) "Next" else "Waiting"
                        val col = if (i < run.round) Color(0xFF1F9D6B) else if (i == run.round) Palette.Gold else Color(0x55FFFFFF)
                        Row(
                            Modifier.fillMaxWidth().background(Color(0x22FFFFFF), RoundedCornerShape(10.dp)).border(1.dp, col, RoundedCornerShape(10.dp)).padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(activeDef.roundNames[i], color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("${run.opponents.getOrElse(i) { "Opponent" }} (Computer, ${activeDef.rounds[i].title})", color = Palette.TextSoft, fontSize = 12.sp)
                            }
                            Text(state, color = col, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    Text("Prize: ${activeDef.prize} coins. Lose one match and you are out. Quitting mid-match does not count as a loss.", color = Palette.TextSoft, fontSize = 12.sp)
                    GoldButton("Play ${activeDef.roundNames[run.round]}", Modifier.fillMaxWidth()) {
                        audio?.play(Sfx.MATCH_START)
                        onPlayRound(activeDef.rounds[run.round])
                    }
                    GoldButton("Give up this cup", Modifier.fillMaxWidth()) { save.forfeitCup(); message = "You gave up ${activeDef.name}. The entry fee is not refunded." }
                }
            }

            for (cup in Tournaments.cups) CupCard(cup, Tournaments.refusal(d, cup, now), run != null) {
                when (val r = save.enterCup(cup)) {
                    is EnterResult.Ok -> { audio?.play(Sfx.TOURNAMENT_ENTRY); message = "Entered ${cup.name}. Good luck!" }
                    is EnterResult.Refused -> message = r.reason
                }
            }

            Panel("History") {
                val h = d.tournamentHistory.takeLast(10).reversed()
                if (h.isEmpty()) Text("No cups played yet.", color = Palette.TextSoft, fontSize = 13.sp)
                for (e in h) {
                    val p = e.split("|")
                    Text("${p.getOrElse(1) { "" }}: ${p.getOrElse(2) { "" }}", color = Color.White, fontSize = 13.sp)
                }
                Text("Cups won: ${d.stats.tournamentWins}", color = Palette.GoldLight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CupCard(cup: CupDef, refusal: String?, busy: Boolean, onEnter: () -> Unit) {
    val (c1, c2) = when (cup.kind) {
        CupKind.DAILY -> 0xFF2A9DB5 to 0xFF135A6B
        CupKind.WEEKLY -> 0xFF8B4CE0 to 0xFF4A218F
        CupKind.STANDARD -> 0xFFD6477A to 0xFF7A1B4A
        CupKind.CHAMPIONSHIP -> 0xFFC59A1E to 0xFF6E4E08
    }
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(c1), Color(c2))), shape).border(1.5.dp, Palette.goldBrush, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(cup.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(cup.kind.name.lowercase().replaceFirstChar { it.uppercase() }, color = Palette.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Text("Entry ${if (cup.entryFee == 0L) "free" else "${cup.entryFee} coins"}   Prize ${cup.prize} coins   ${cup.rounds.size} matches", color = Color.White, fontSize = 13.sp)
        Text("Opponents: ${cup.rounds.joinToString(", ") { it.title }}   Level ${cup.minLevel}+", color = Color(0xFFEFE6FF), fontSize = 12.sp)
        if (refusal != null && !busy) Text(refusal, color = Color(0xFFFFE08A), fontSize = 12.sp)
        GoldButton(if (busy) "Finish current cup first" else "Enter", Modifier.fillMaxWidth(), enabled = refusal == null && !busy, onClick = onEnter)
    }
}
