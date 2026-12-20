package com.aditya.carromlegends.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aditya.carromlegends.audio.LocalAudio
import com.aditya.carromlegends.audio.Sfx
import com.aditya.carromlegends.economy.ClaimResult
import com.aditya.carromlegends.economy.DailyRewards
import com.aditya.carromlegends.economy.EconomyConfig
import com.aditya.carromlegends.economy.FreeShotTier
import com.aditya.carromlegends.save.SaveManager
import kotlinx.coroutines.delay
import kotlin.math.abs

private fun fmtRemaining(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
}

/** Daily login reward and the daily free shot (a timing challenge). */
@Composable
fun RewardsScreen(save: SaveManager, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val cfg = remember { EconomyConfig() }
    val audio = LocalAudio.current
    val fx = LocalFx.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var message by remember { mutableStateOf("") }
    var shooting by remember { mutableStateOf(false) }
    var needle by remember { mutableStateOf(0.0) }

    LaunchedEffect(Unit) {
        save.touchClock()
        while (true) { now = System.currentTimeMillis(); delay(500) }
    }
    // The needle swings back and forth while the challenge runs.
    LaunchedEffect(shooting) {
        if (!shooting) return@LaunchedEffect
        val start = System.nanoTime()
        while (true) {
            val t = (System.nanoTime() - start) / 1_000_000_000.0
            val ph = (t / 1.5) % 2.0
            needle = if (ph < 1.0) ph else 2.0 - ph
            delay(16)
        }
    }

    val d = save.data
    val login = DailyRewards.loginStatus(d, now, cfg)
    val free = DailyRewards.freeShotStatus(d, now, cfg)
    val nextStreak = DailyRewards.nextStreak(d, now, cfg)

    Box(Modifier.fillMaxSize().background(Palette.background)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = Palette.GoldLight, fontSize = 34.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 12.dp))
                Text("Daily rewards", color = Palette.GoldLight, fontSize = 26.sp, fontWeight = FontWeight.Black)
            }
            if (login.clockWentBack || free.clockWentBack) {
                Text("Your phone clock was set back. Timers keep counting from the latest time the game has seen.", color = Color(0xFFFFB4A8), fontSize = 12.sp)
            }
            if (message.isNotEmpty()) Text(message, color = Palette.Teal, fontSize = 15.sp, fontWeight = FontWeight.Bold)

            Panel("Daily login reward") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (i in 1..cfg.loginRewards.size) {
                        val done = if (login.available) i < nextStreak else i <= d.loginStreak.coerceAtMost(cfg.loginRewards.size)
                        val isNext = login.available && i == ((nextStreak - 1) % cfg.loginRewards.size) + 1
                        Column(
                            Modifier.weight(1f).height(62.dp)
                                .background(if (done) Color(0xFF1F9D6B) else if (isNext) Color(0x55F6BD3C) else Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                                .border(if (isNext) 2.dp else 1.dp, if (isNext) Palette.Gold else Color(0x44FFFFFF), RoundedCornerShape(10.dp)),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        ) {
                            Text("Day $i", color = Color.White, fontSize = 10.sp)
                            Text("${cfg.loginRewards[i - 1]}", color = Palette.GoldLight, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("Current streak: ${d.loginStreak} day(s). Come back within 48 hours to keep it.", color = Palette.TextSoft, fontSize = 12.sp)
                if (login.available) {
                    GoldButton("Claim ${DailyRewards.loginRewardFor(nextStreak, cfg)} coins", Modifier.fillMaxWidth()) {
                        when (val r = save.claimLogin()) {
                            is ClaimResult.Ok -> { if (r.streak % 7 == 0) fx?.chest(r.coins) else fx?.coins(r.coins); message = "+${r.coins} coins! Day ${r.streak} streak." }
                            else -> message = "Could not claim right now."
                        }
                    }
                } else {
                    Text("Next reward in ${fmtRemaining(login.remainingMs)}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Panel("Daily free shot") {
                Text("Stop the needle in the middle. Closer to the centre pays more: ${cfg.freeShotBasic}, ${cfg.freeShotGood} or ${cfg.freeShotPerfect} coins. One try every 24 hours.", color = Palette.TextSoft, fontSize = 13.sp)
                Canvas(Modifier.fillMaxWidth().height(46.dp)) {
                    val w = size.width
                    val h = size.height
                    drawRect(Color(0x55FFFFFF), Offset(0f, h * 0.3f), Size(w, h * 0.4f))
                    drawRect(Color(0xFFF2A21F), Offset(w * 0.30f, h * 0.3f), Size(w * 0.40f, h * 0.4f))
                    drawRect(Color(0xFF1F9D6B), Offset(w * 0.44f, h * 0.3f), Size(w * 0.12f, h * 0.4f))
                    val x = (if (shooting) needle else 0.5).toFloat() * w
                    drawRect(Color.White, Offset(x - 3f, 0f), Size(6f, h))
                }
                if (shooting) {
                    GoldButton("STOP", Modifier.fillMaxWidth()) {
                        val dist = abs(needle - 0.5)
                        val tier = if (dist < 0.06) FreeShotTier.PERFECT else if (dist < 0.20) FreeShotTier.GOOD else FreeShotTier.BASIC
                        shooting = false
                        when (val r = save.claimFreeShot(tier)) {
                            is ClaimResult.Ok -> { if (tier == FreeShotTier.PERFECT) fx?.chest(r.coins) else fx?.coins(r.coins); message = (if (tier == FreeShotTier.PERFECT) "Perfect shot! " else if (tier == FreeShotTier.GOOD) "Good shot! " else "Nice try! ") + "+${r.coins} coins" }
                            else -> message = "Could not claim right now."
                        }
                    }
                } else if (free.available) {
                    GoldButton("Take your free shot", Modifier.fillMaxWidth()) { shooting = true; message = "" }
                } else {
                    Text("Next free shot in ${fmtRemaining(free.remainingMs)}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Panel("Recent claims") {
                val h = d.claimHistory.filter { !it.startsWith("match:") }.takeLast(8).reversed()
                if (h.isEmpty()) Text("Nothing yet.", color = Palette.TextSoft, fontSize = 13.sp)
                for (e in h) {
                    val p = e.split(":")
                    val label = if (p[0] == "login") "Login reward ${p.getOrElse(2) { "" }}  +${p.getOrElse(3) { "" }}" else "Free shot (${p.getOrElse(2) { "" }.lowercase()})  +${p.getOrElse(3) { "" }}"
                    Text(label, color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun Panel(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Palette.Panel, RoundedCornerShape(16.dp)).border(1.dp, Color(0x55F6BD3C), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, color = Palette.GoldLight, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        content()
    }
}
