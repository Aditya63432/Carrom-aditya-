package com.aditya.carromlegends.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aditya.carromlegends.ai.AiLevel
import com.aditya.carromlegends.audio.LocalAudio
import com.aditya.carromlegends.audio.Sfx
import com.aditya.carromlegends.economy.DailyRewards
import com.aditya.carromlegends.economy.Progression
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.save.SaveManager
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class Icon { BOARD, DISC, TARGET, GIFT, BOLT, TROPHY, GLOBE, PEOPLE, PODIUM, STRIKER, BAG, PERSON }

private class Tile(val title: String, val sub: String, val icon: Icon, val c1: Long, val c2: Long, val badge: String = "", val action: () -> Unit)

/** The home screen: profile strip on top, then large illustrated cards for every part of the game. */
@Composable
fun MenuScreen(save: SaveManager, onNavigate: (String) -> Unit, onPlay: (GameMode, AiLevel?) -> Unit) {
    val d = save.data
    val audio = LocalAudio.current
    val info = Progression.info(d.xp)
    val now = System.currentTimeMillis()
    val loginReady = DailyRewards.loginStatus(d, now).available
    val shotReady = DailyRewards.freeShotStatus(d, now).available
    val missionsReady = com.aditya.carromlegends.economy.Missions.current(d).count { it.done && !it.claimed } + com.aditya.carromlegends.economy.Achievements.unclaimed(d)
    val ev = com.aditya.carromlegends.economy.Events.active(com.aditya.carromlegends.economy.DailyRewards.effectiveNow(d, now))
    val eventOn = ev != null
    val eventSub = ev?.name ?: "Seasonal rewards"
    var choosing by remember { mutableStateOf<GameMode?>(null) }
    val nav = { id: String -> audio?.play(Sfx.MENU_OPEN, 0.6f); onNavigate(id) }

    val hero = listOf(
        Tile("Play Carrom", "9 coins and the queen. Vs computer or a friend.", Icon.BOARD, 0xFF1F9D6B, 0xFF0F5A3E) { audio?.play(Sfx.CLICK); choosing = GameMode.CLASSIC },
        Tile("Freestyle", "Every coin scores. First to 155.", Icon.DISC, 0xFFF2A21F, 0xFFB4650A) { audio?.play(Sfx.CLICK); choosing = GameMode.FREESTYLE },
    )
    val tiles = listOf(
        Tile("Practice", "Alone, no penalties", Icon.TARGET, 0xFF3B6FD8, 0xFF1C3A85) { audio?.play(Sfx.CLICK); onPlay(GameMode.PRACTICE, null) },
        Tile("Daily Rewards", "Login bonus and streak", Icon.GIFT, 0xFFD6477A, 0xFF7A1B4A, if (loginReady) "!" else "") { nav("rewards") },
        Tile("Lucky Shot", "Free shot every 24 h", Icon.BOLT, 0xFFF26B2B, 0xFF9A2E08, if (shotReady) "!" else "") { nav("rewards") },
        Tile("Tournaments", "Practice cups vs computer", Icon.TROPHY, 0xFF8B4CE0, 0xFF4A218F) { nav("feature:tournaments") },
        Tile("Online", "Needs a server", Icon.GLOBE, 0xFF2A9DB5, 0xFF135A6B, "Soon") { nav("feature:online") },
        Tile("Friends", "Needs a server", Icon.PEOPLE, 0xFF4C7BE0, 0xFF22408F, "Soon") { nav("feature:friends") },
        Tile("Leaderboards", "Your best records", Icon.PODIUM, 0xFFC59A1E, 0xFF6E4E08) { nav("feature:leaderboards") },
        Tile("Strikers & Boards", "20 strikers, 10 boards", Icon.STRIKER, 0xFF1FA6A0, 0xFF0C5A5A) { nav("collection") },
        Tile("Events", eventSub, Icon.GIFT, 0xFFE06B2B, 0xFF8A2E0A, if (eventOn) "Live" else "") { nav("events") },
        Tile("Missions", "Daily, weekly, achievements", Icon.TARGET, 0xFF2E9B5A, 0xFF145A30, if (missionsReady > 0) "!" else "") { nav("missions") },
        Tile("Shop", "Spend your coins", Icon.BAG, 0xFFE0568A, 0xFF8A1B52) { nav("shop") },
        Tile("Profile", "Stats and settings", Icon.PERSON, 0xFF7A5AD6, 0xFF3E2A8A) { nav("profile") },
    )

    Box(Modifier.fillMaxSize().background(Palette.background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // profile strip
            Row(
                Modifier.fillMaxWidth().background(Palette.Panel, RoundedCornerShape(18.dp)).border(1.dp, Color(0x66F6BD3C), RoundedCornerShape(18.dp)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier.size(52.dp).background(Brush.linearGradient(Avatars.colors(d.avatar)), CircleShape).border(2.dp, Palette.goldBrush, CircleShape).clickable { nav("profile") },
                    contentAlignment = Alignment.Center,
                ) { Text(d.name.take(1).uppercase(), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(d.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("Level ${info.level}" + if (info.maxed) " (max)" else "   ${info.xpIntoLevel}/${info.xpForNext} XP", color = Palette.TextSoft, fontSize = 11.sp)
                    Box(Modifier.fillMaxWidth().height(7.dp).background(Color(0x44FFFFFF), RoundedCornerShape(4.dp))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(info.fraction.coerceAtLeast(0.02f)).background(Brush.horizontalGradient(listOf(Palette.Teal, Color(0xFF2E9BF0))), RoundedCornerShape(4.dp)))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { CoinPill("${d.coins}"); CoinPill("${d.gems}", gem = true) }
                RoundIcon("⚙") { nav("profile") }
                RoundIcon("🔔", dot = loginReady || shotReady) { nav("rewards") }
            }

            // title
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("CARROM", fontSize = 40.sp, fontWeight = FontWeight.Black, color = Palette.GoldLight, letterSpacing = 6.sp)
                Text("LEGENDS", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Palette.Gold, letterSpacing = 10.sp)
                Text("powered by Adi", fontSize = 12.sp, color = Palette.TextSoft)
            }

            for (t in hero) BigCard(t)
            val rows = tiles.chunked(2)
            for (r in rows) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (t in r) SmallCard(t, Modifier.weight(1f))
                if (r.size == 1) Spacer(Modifier.weight(1f))
            }
            Text("Version 0.6.0", color = Color(0x88FFFFFF), fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 8.dp))
        }
        val c = choosing
        if (c != null) OpponentDialog(c, onPick = { lvl -> choosing = null; onPlay(c, lvl) }, onDismiss = { choosing = null })
    }
}

@Composable
private fun CoinPill(text: String, gem: Boolean = false) {
    val shimmer = rememberInfiniteTransition(label = "coin")
    val a by shimmer.animateFloat(0.7f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "a")
    Row(
        Modifier.background(Color(0x66000000), RoundedCornerShape(16.dp)).border(1.dp, Palette.Gold.copy(alpha = a), RoundedCornerShape(16.dp)).padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(16.dp).background(if (gem) Brush.verticalGradient(listOf(Color(0xFFBFF3FF), Color(0xFF3FA7D6))) else Palette.goldBrush, if (gem) RoundedCornerShape(4.dp) else CircleShape).border(1.dp, if (gem) Color(0xFF1B4F8A) else Palette.GoldDark, if (gem) RoundedCornerShape(4.dp) else CircleShape))
        Text(text, color = Palette.GoldLight, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun RoundIcon(glyph: String, dot: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.size(36.dp).background(Color(0x44FFFFFF), CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(glyph, fontSize = 16.sp)
        if (dot) Box(Modifier.align(Alignment.TopEnd).size(10.dp).background(Color(0xFFFF4A4A), CircleShape))
    }
}

@Composable
private fun BigCard(t: Tile) {
    val shape = RoundedCornerShape(20.dp)
    val pulse = rememberInfiniteTransition(label = "big")
    val glow by pulse.animateFloat(0.5f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "g")
    Row(
        Modifier.fillMaxWidth().height(104.dp)
            .background(Brush.horizontalGradient(listOf(Color(t.c1), Color(t.c2))), shape)
            .border(2.dp, Palette.GoldLight.copy(alpha = glow), shape)
            .clickable(onClick = t.action).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Canvas(Modifier.size(72.dp)) { drawIcon(t.icon) }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(t.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Text(t.sub, color = Color(0xFFEFE6FF), fontSize = 12.sp)
        }
    }
}

@Composable
private fun SmallCard(t: Tile, modifier: Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier.height(112.dp)
            .background(Brush.linearGradient(listOf(Color(t.c1), Color(t.c2))), shape)
            .border(1.5.dp, Palette.goldBrush, shape)
            .clickable(onClick = t.action).padding(10.dp),
    ) {
        Canvas(Modifier.size(46.dp).align(Alignment.TopStart)) { drawIcon(t.icon) }
        Column(Modifier.align(Alignment.BottomStart)) {
            Text(t.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1)
            Text(t.sub, color = Color(0xFFEFE6FF), fontSize = 10.sp, maxLines = 2, lineHeight = 12.sp)
        }
        if (t.badge.isNotEmpty()) {
            Text(
                t.badge, color = if (t.badge == "!") Color.White else Color(0xFF3A1B00), fontSize = 11.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopEnd).background(if (t.badge == "!") Color(0xFFFF4A4A) else Palette.Gold, RoundedCornerShape(10.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}

/** Simple original icons drawn with shapes. They fill the canvas. */
private fun DrawScope.drawIcon(icon: Icon) {
    val s = size.minDimension
    val c = Offset(s / 2, s / 2)
    val gold = Palette.GoldLight
    val dark = Color(0x66000000)
    fun ring(r: Float, col: Color, w: Float) = drawCircle(col, r, c, style = Stroke(w))
    when (icon) {
        Icon.BOARD -> {
            drawRoundRect(Color(0xFF7A4B2A), Offset(s * 0.06f, s * 0.06f), Size(s * 0.88f, s * 0.88f), androidx.compose.ui.geometry.CornerRadius(s * 0.1f))
            drawRect(Color(0xFFE1BC82), Offset(s * 0.16f, s * 0.16f), Size(s * 0.68f, s * 0.68f))
            for (p in listOf(Offset(s * .18f, s * .18f), Offset(s * .82f, s * .18f), Offset(s * .18f, s * .82f), Offset(s * .82f, s * .82f))) drawCircle(Color(0xFF1B0F08), s * 0.07f, p)
            ring(s * 0.16f, Color(0xFF7B2D1F), s * 0.015f)
            drawCircle(Color(0xFFC0281C), s * 0.05f, c)
            for (i in 0 until 6) drawCircle(if (i % 2 == 0) Color.White else Color(0xFF222222), s * 0.045f, c + Offset((cos(i * PI / 3) * s * 0.11).toFloat(), (sin(i * PI / 3) * s * 0.11).toFloat()))
        }
        Icon.DISC -> {
            for ((k, col) in listOf(Color.White, Color(0xFF222222), Color(0xFFC0281C)).withIndex()) drawCircle(col, s * 0.2f, Offset(s * (0.3f + 0.2f * k), s * (0.38f + 0.2f * (k % 2))))
            drawCircle(gold, s * 0.12f, Offset(s * 0.5f, s * 0.78f))
        }
        Icon.TARGET -> { for (k in 1..3) ring(s * 0.14f * k, Color.White, s * 0.05f); drawCircle(Color(0xFFFF4A4A), s * 0.08f, c) }
        Icon.GIFT -> {
            drawRect(Color(0xFFFFE08A), Offset(s * .2f, s * .4f), Size(s * .6f, s * .45f))
            drawRect(Color(0xFFFF4A6A), Offset(s * .45f, s * .4f), Size(s * .1f, s * .45f))
            drawRect(Color(0xFFFF4A6A), Offset(s * .15f, s * .3f), Size(s * .7f, s * .12f))
            ring(s * 0.1f, Color(0xFFFF4A6A), s * 0.05f)
        }
        Icon.BOLT -> {
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(s * .58f, s * .08f); lineTo(s * .22f, s * .55f); lineTo(s * .46f, s * .55f); lineTo(s * .38f, s * .92f); lineTo(s * .78f, s * .4f); lineTo(s * .54f, s * .4f); close()
            }
            drawPath(p, gold)
        }
        Icon.TROPHY -> {
            drawRect(gold, Offset(s * .3f, s * .12f), Size(s * .4f, s * .4f))
            drawCircle(gold, s * .2f, Offset(s * .5f, s * .5f))
            drawRect(gold, Offset(s * .46f, s * .62f), Size(s * .08f, s * .16f))
            drawRect(gold, Offset(s * .3f, s * .78f), Size(s * .4f, s * .1f))
            ring(s * .12f, gold, s * .04f)
        }
        Icon.GLOBE -> { ring(s * .38f, Color.White, s * .04f); drawOval(Color.White, Offset(s * .3f, s * .12f), Size(s * .4f, s * .76f), style = Stroke(s * .03f)); drawLine(Color.White, Offset(s * .12f, s * .5f), Offset(s * .88f, s * .5f), s * .03f) }
        Icon.PEOPLE -> { for (k in listOf(0.34f, 0.66f)) { drawCircle(Color.White, s * .12f, Offset(s * k, s * .34f)); drawArc(Color.White, 180f, 180f, true, Offset(s * (k - 0.17f), s * .5f), Size(s * .34f, s * .36f)) } }
        Icon.PODIUM -> {
            drawRect(gold, Offset(s * .36f, s * .3f), Size(s * .28f, s * .6f))
            drawRect(Color(0xFFD9D9E8), Offset(s * .08f, s * .5f), Size(s * .28f, s * .4f))
            drawRect(Color(0xFFD08A4A), Offset(s * .64f, s * .6f), Size(s * .28f, s * .3f))
        }
        Icon.STRIKER -> { drawCircle(dark, s * .36f, c + Offset(3f, 4f)); drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF0B0), Color(0xFFE08A1E), Color(0xFF8A3E0A)), c, s * .5f), s * .36f, c); ring(s * .22f, Color(0xFF5A2706), s * .03f); drawCircle(Color.White, s * .07f, c) }
        Icon.BAG -> {
            drawRoundRect(Color(0xFFFFE08A), Offset(s * .2f, s * .32f), Size(s * .6f, s * .56f), androidx.compose.ui.geometry.CornerRadius(s * .1f))
            drawArc(Color(0xFFFFE08A), 180f, 180f, false, Offset(s * .32f, s * .12f), Size(s * .36f, s * .4f), style = Stroke(s * .06f))
            drawCircle(Color(0xFFB9761A), s * .12f, Offset(s * .5f, s * .6f))
        }
        Icon.PERSON -> { drawCircle(Color.White, s * .2f, Offset(s * .5f, s * .32f)); drawArc(Color.White, 180f, 180f, true, Offset(s * .18f, s * .52f), Size(s * .64f, s * .6f)) }
    }
}

@Composable
private fun OpponentDialog(mode: GameMode, onPick: (AiLevel?) -> Unit, onDismiss: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xCC12052A)).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(28.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF3A1A78), Color(0xFF241050))), RoundedCornerShape(22.dp))
                .border(2.dp, Palette.goldBrush, RoundedCornerShape(22.dp))
                .clickable(enabled = false, onClick = {})
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("${mode.title}: choose opponent", color = Palette.GoldLight, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            for (lvl in AiLevel.values()) GoldButton("Computer: ${lvl.title}", Modifier.fillMaxWidth()) { onPick(lvl) }
            GoldButton("Two players, one phone", Modifier.fillMaxWidth()) { onPick(null) }
        }
    }
}
