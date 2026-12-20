package com.aditya.carromlegends.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aditya.carromlegends.ai.AiLevel
import com.aditya.carromlegends.ai.AiPlayer
import com.aditya.carromlegends.audio.LocalAudio
import com.aditya.carromlegends.audio.Sfx
import com.aditya.carromlegends.physics.BodyKind
import com.aditya.carromlegends.catalog.Catalog
import com.aditya.carromlegends.catalog.StrikerStats
import com.aditya.carromlegends.economy.MatchReward
import com.aditya.carromlegends.game.CarromMatch
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.game.Phase
import com.aditya.carromlegends.game.Player
import com.aditya.carromlegends.physics.PhysicsEvent
import com.aditya.carromlegends.save.MatchOutcome
import com.aditya.carromlegends.save.SaveManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.hypot

/** Remembers the last predicted paths so the physics preview is only recomputed when the aim really changes. */
private class PreviewCache {
    private var key = ""
    private var paths: List<com.aditya.carromlegends.game.PreviewPath> = emptyList()
    fun get(match: CarromMatch, a: AimState): List<com.aditya.carromlegends.game.PreviewPath> {
        val s = match.striker ?: return emptyList()
        val k = "${match.shotCount}|${(a.angle * 400).toInt()}|${(a.power * 100).toInt()}|${(s.x * 10).toInt()}"
        if (k != key) {
            key = k
            paths = try { match.previewShot(a.angle, a.power) } catch (e: Exception) { emptyList() }
        }
        return paths
    }
}

/** A short spark burst where a coin was pocketed. Lives for 0.7 s. */
private class Burst(val x: Double, val y: Double, val kind: BodyKind, val t0: Double)

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBurst(b: Burst, t: BoardTransform, age: Double) {
    val k = (age / 0.7).toFloat().coerceIn(0f, 1f)
    val col = when (b.kind) { BodyKind.QUEEN -> Color(0xFFFF6A5A); BodyKind.BLACK -> Color(0xFFB9B0CC); BodyKind.WHITE -> Color(0xFFFFFFFF); else -> Palette.Gold }
    val c = Offset(t.px(b.x), t.py(b.y))
    for (i in 0 until 10) {
        val a = i * 2 * Math.PI / 10
        val d = t.len(1.0 + 6.0 * k)
        drawCircle(col.copy(alpha = 1f - k), t.len(0.5) * (1f - k * 0.6f), c + Offset((kotlin.math.cos(a) * d).toFloat(), (kotlin.math.sin(a) * d).toFloat()))
    }
    drawCircle(Palette.GoldLight.copy(alpha = 0.5f * (1f - k)), t.len(2.5 + 4.0 * k), c, style = Stroke(t.len(0.3)))
}

/** How far (in board cm) the player must drag back for full power. */
private const val FULL_POWER_DRAG_CM = 14.0

@Composable
fun GameScreen(
    mode: GameMode, ai: AiLevel?, save: SaveManager, onExit: () -> Unit,
    /** Set for tournament matches: called once with the result (null = draw). Normal match rewards are not paid then. */
    onFinished: ((Boolean?) -> Unit)? = null,
) {
    val match = remember(mode) { CarromMatch(mode = mode) }
    val boardDef = Catalog.board(save.data.equippedBoard)
    val strikerDef = Catalog.striker(save.data.equippedStriker)
    val puckDef = Catalog.puck(save.data.equippedPuck)
    val previewCache = remember { PreviewCache() }
    // Casual play against the computer or alone gives the equipped striker a very small power bonus. Two-player games stay equal.
    match.playerOneSpeedScale = if (ai != null || mode == GameMode.PRACTICE) StrikerStats.shotSpeedMultiplier(strikerDef) else 1.0
    var matchId by remember { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    val haptic = LocalHapticFeedback.current
    val audio = LocalAudio.current
    val fx = LocalFx.current
    val bursts = remember { ArrayList<Burst>() }
    var lastCurrent by remember { mutableStateOf(match.current) }
    var thinking by remember { mutableStateOf(false) }
    var startedAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var recorded by remember { mutableStateOf(false) }
    /** Whether a person (not the computer) may use the controls right now. */
    fun humanTurn(): Boolean = ai == null || match.current == Player.ONE
    // Changing this number makes the canvas and HUD redraw. The physics objects are plain mutable data.
    var frame by remember { mutableStateOf(0L) }
    var seconds by remember { mutableStateOf(0.0) }
    var aim by remember { mutableStateOf<AimState?>(null) }
    var paused by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf(startMessage(mode)) }
    var toastUntil by remember { mutableStateOf(4.0) }

    fun say(text: String, forSeconds: Double = 4.0) {
        toast = text
        toastUntil = seconds + forSeconds
    }

    LaunchedEffect(match) {
        var last = 0L
        var shownShot = 0
        while (true) {
            withFrameNanos { now ->
                if (last != 0L && !paused) {
                    val dt = (now - last) / 1_000_000_000.0
                    seconds += dt.coerceAtMost(0.1)
                    val events = match.update(dt)
                    for (e in events) when (e) {
                        is PhysicsEvent.BodyHit -> audio?.play(Sfx.COIN_HIT, (e.impactSpeed / 120.0).toFloat().coerceIn(0.2f, 1f))
                        is PhysicsEvent.WallHit -> audio?.play(Sfx.WALL_HIT, (e.impactSpeed / 120.0).toFloat().coerceIn(0.2f, 1f))
                        is PhysicsEvent.Pocketed -> { bursts.add(Burst(e.body.x, e.body.y, e.body.kind, seconds)); audio?.play(if (e.body.kind == BodyKind.QUEEN) Sfx.QUEEN else Sfx.POCKET) }
                    }
                    if (save.data.settings.vibration && events.any { it is PhysicsEvent.Pocketed }) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    if (match.phase != Phase.SIMULATING) {
                        val r = match.lastResult
                        if (r != null && match.shotCount != shownShot) {
                            shownShot = match.shotCount
                            say(r.message, 5.0)
                            if (r.foul) audio?.play(Sfx.FOUL) else if (r.pocketedOwn > 0 || r.queenPocketed) audio?.play(Sfx.GOOD_SHOT)
                            if (match.phase == Phase.AIMING && match.current != lastCurrent && mode != GameMode.PRACTICE) audio?.play(Sfx.TURN)
                            lastCurrent = match.current
                        }
                    }
                }
                last = now
                frame = now
            }
        }
    }

    // The computer's turn: think on a background thread using a copy of the physics, show its aim briefly, then shoot.
    LaunchedEffect(match, ai) {
        if (ai == null) return@LaunchedEffect
        while (true) {
            if (!paused && match.phase == Phase.AIMING && match.current == Player.TWO) {
                val token = match.shotCount
                thinking = true
                delay(650)
                val shot = if (paused || match.phase != Phase.AIMING || match.shotCount != token) null else try {
                    withContext(Dispatchers.Default) { AiPlayer.chooseShot(match, ai) }
                } catch (e: Exception) {
                    null
                }
                thinking = false
                if (shot != null && !paused && match.phase == Phase.AIMING && match.current == Player.TWO && match.shotCount == token) {
                    match.placeStriker(shot.strikerX)
                    aim = AimState(shot.angle, shot.power)
                    frame++
                    delay(900)
                    if (!paused && match.phase == Phase.AIMING && match.current == Player.TWO && match.shotCount == token) {
                        aim = null
                        audio?.play(Sfx.RELEASE)
                        if (!match.shoot(shot.angle, shot.power)) {
                            // Could not shoot (for example a coin moved into the way): try the middle of the baseline.
                            match.placeStriker(0.0)
                            match.shoot(-Math.PI / 2, 0.6)
                        }
                    } else {
                        aim = null
                    }
                } else if (shot == null && match.phase == Phase.AIMING && match.current == Player.TWO && !paused && match.shotCount == token) {
                    // Nothing sensible found: play a plain shot so the game never stalls.
                    match.placeStriker(0.0)
                    match.shoot(-Math.PI / 2, 0.5)
                }
            }
            delay(120)
        }
    }

    // Record the result once when a match ends.
    LaunchedEffect(match.phase) {
        if (match.phase == Phase.GAME_OVER && !recorded) {
            recorded = true
            audio?.play(if (mode == GameMode.PRACTICE || match.winner == Player.ONE || (ai == null && match.winner != null)) Sfx.WIN else if (match.winner == null) Sfx.REWARD else Sfx.LOSE)
            val humanWon: Boolean? = when {
                mode == GameMode.PRACTICE -> true
                match.winner == null -> null
                else -> match.winner == Player.ONE
            }
            save.recordMatch(
                MatchOutcome(mode, ai != null, humanWon, match.score(Player.ONE), ((System.currentTimeMillis() - startedAt) / 1000).coerceAtLeast(0), if (onFinished != null) "" else matchId, ai?.name),
            )
            onFinished?.invoke(humanWon)
            val chest = save.lastReward.chest
            if (chest != null && onFinished == null) fx?.chest(chest.coins) else if (humanWon == true && mode != GameMode.PRACTICE) fx?.victory()
            val lv = save.lastReward.levelsGained
            if (lv.isNotEmpty() && onFinished == null) { kotlinx.coroutines.delay(2900); fx?.levelUp(lv.last()) }
        }
        if (match.phase != Phase.GAME_OVER) recorded = false
    }

    LaunchedEffect(match.phase) { if (match.phase == Phase.AIMING && match.shotCount == 0) audio?.play(Sfx.MATCH_START) }
    BackHandler { paused = true }

    Box(Modifier.fillMaxSize().background(Palette.background)) {
        @Suppress("UNUSED_VARIABLE") val tick = frame
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TopBar(match, mode, ai, save.data.name, save.data.avatar, tick)

            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val density = LocalDensity.current
                val availW = with(density) { maxWidth.toPx() }
                val availH = with(density) { maxHeight.toPx() }
                val boardPx = minOf(availW, availH)
                val cfg = match.config
                // Leave room for the frame (4.2 cm each side) around the 74 cm playing surface.
                val scale = boardPx / (cfg.boardSize.toFloat() + 2 * 4.2f * 1.05f)
                val originX = (availW - boardPx) / 2f + 4.2f * 1.05f * scale
                val originY = (availH - boardPx) / 2f + 4.2f * 1.05f * scale
                val tf = remember(originX, originY, scale) { BoardTransform(originX, originY, scale, cfg.half.toFloat()) }
                val art = remember(tf) { BoardArt(tf, cfg.boardSize) }

                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(match, tf) {
                            var startX = 0.0
                            var startY = 0.0
                            detectDragGestures(
                                onDragStart = { o -> if (match.phase == Phase.AIMING && humanTurn()) audio?.play(Sfx.PULL); startX = tf.boardX(o.x); startY = tf.boardY(o.y) },
                                onDragCancel = { aim = null },
                                onDragEnd = {
                                    val a = aim
                                    aim = null
                                    if (a != null && match.phase == Phase.AIMING && !paused && humanTurn()) {
                                        if (match.shoot(a.angle, a.power)) audio?.play(Sfx.RELEASE)
                                        else say("Pull back further, and make sure the striker is not touching a coin.", 3.0)
                                    }
                                },
                                onDrag = { change, _ ->
                                    if (match.phase != Phase.AIMING || paused || !humanTurn()) {
                                        aim = null
                                    } else {
                                        val dx = startX - tf.boardX(change.position.x)
                                        val dy = startY - tf.boardY(change.position.y)
                                        val dist = hypot(dx, dy)
                                        aim = if (dist < 0.5) null else AimState(atan2(dy, dx), (dist / FULL_POWER_DRAG_CM).coerceIn(0.0, 1.0))
                                    }
                                    change.consume()
                                },
                            )
                        },
                ) {
                    @Suppress("UNUSED_VARIABLE") val redraw = frame
                    val pv = aim?.let { previewCache.get(match, it) }
                    drawCarrom(match, tf, art, aim, seconds, boardDef, strikerDef, pv, puckDef)
                    bursts.removeAll { seconds - it.t0 > 0.7 }
                    for (b in bursts) drawBurst(b, tf, seconds - b.t0)
                }
            }

            StrikerSlider(match, strikerDef, tick, humanTurn()) { x -> match.placeStriker(x); audio?.play(Sfx.PLACE); frame++ }

            val showToast = thinking || seconds < toastUntil
            Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) {
                if (showToast) {
                    Text(
                        if (thinking) "Computer is thinking..." else toast,
                        Modifier.background(Color(0x99000000), RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 6.dp),
                        color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 2,
                    )
                }
            }
        }
    }

    if (match.phase == Phase.GAME_OVER) {
        ResultDialog(match, mode, ai, save.lastReward, cup = onFinished != null, onAgain = { match.restart(); matchId = java.util.UUID.randomUUID().toString(); startedAt = System.currentTimeMillis(); aim = null; say(startMessage(mode)); frame++ }, onExit = onExit)
    }
    if (paused && match.phase != Phase.GAME_OVER) {
        PauseDialog(
            onResume = { paused = false },
            onRestart = { match.restart(); aim = null; paused = false; say(startMessage(mode)) },
            onQuit = onExit,
        )
    }
}

private fun startMessage(mode: GameMode) = when (mode) {
    GameMode.CLASSIC -> "Player 1 starts. Slide the striker, pull back and release."
    GameMode.FREESTYLE -> "Freestyle: any coin scores. First to 155 wins."
    GameMode.PRACTICE -> "Practice: no turns, no penalties. Clear the board."
}

@Composable
private fun TopBar(match: CarromMatch, mode: GameMode, ai: AiLevel?, myName: String, avatar: Int, @Suppress("UNUSED_PARAMETER") tick: Long) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PlayerCard(match, mode, Player.ONE, myName, Avatars.colors(avatar), Modifier.weight(1f), isAi = false)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
            Text(mode.title.uppercase(), color = Palette.GoldLight, fontWeight = FontWeight.Black, fontSize = 11.sp, letterSpacing = 1.sp, maxLines = 1)
            Text(
                when (mode) {
                    GameMode.CLASSIC -> "9 coins"
                    GameMode.FREESTYLE -> "to ${match.rules.freestyleTarget}"
                    GameMode.PRACTICE -> "Clear all"
                },
                color = Palette.TextSoft, fontSize = 11.sp, maxLines = 1,
            )
            Text("Shot ${match.shotCount + 1}", color = Palette.TextSoft, fontSize = 10.sp, maxLines = 1)
        }
        if (mode != GameMode.PRACTICE) {
            PlayerCard(match, mode, Player.TWO, if (ai != null) "Computer" else "Player 2", listOf(Color(0xFFE0568A), Color(0xFF8A1B52)), Modifier.weight(1f), isAi = ai != null, subtitle = ai?.title)
        }
    }
}

@Composable
private fun PlayerCard(
    match: CarromMatch, mode: GameMode, p: Player, name: String, colors: List<Color>, modifier: Modifier, isAi: Boolean, subtitle: String? = null,
) {
    val active = match.current == p && match.phase != Phase.GAME_OVER && mode != GameMode.PRACTICE
    val pulse = rememberInfiniteTransition(label = "turn")
    val glow by pulse.animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "glow")
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.height(66.dp)
            .background(Brush.horizontalGradient(listOf(Color(0xCC3A1A78), Color(0xCC1B0A3D))), shape)
            .border(if (active) 2.5.dp else 1.dp, if (active) Palette.Gold.copy(alpha = glow) else Color(0x55FFFFFF), shape)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(46.dp).background(Brush.linearGradient(colors), CircleShape).border(2.dp, if (active) Palette.GoldLight else Color(0x88FFFFFF), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(if (isAi) "AI" else name.take(1).uppercase(), fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color.White) }
        Column(Modifier.weight(1f)) {
            Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                CoinDot(p, mode)
                Text("${match.score(p)}", color = Palette.GoldLight, fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
            val sub = when {
                active -> if (isAi) "Thinking..." else "YOUR TURN"
                mode == GameMode.CLASSIC -> "${match.coinsLeft(p)} left"
                else -> subtitle ?: ""
            }
            Text(sub, color = if (active) Palette.Teal else Palette.TextSoft, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun CoinDot(p: Player, mode: GameMode) {
    if (mode != GameMode.CLASSIC) return
    Box(Modifier.size(14.dp).background(if (p == Player.ONE) Color(0xFFF7F2E8) else Color(0xFF1B1917), CircleShape).border(1.dp, Color(0x88FFFFFF), CircleShape))
}

/** The pill at the bottom: drag the striker along it to choose where it sits on your baseline. */
@Composable
private fun StrikerSlider(match: CarromMatch, striker: com.aditya.carromlegends.catalog.StrikerDef, @Suppress("UNUSED_PARAMETER") tick: Long, humanTurn: Boolean, onPlace: (Double) -> Unit) {
    val enabled = match.phase == Phase.AIMING && humanTurn
    val range = match.config.baselineHalfLength
    BoxWithConstraints(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 20.dp)) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val pad = with(density) { 26.dp.toPx() }
        fun toX(px: Float): Double = (((px - pad) / (widthPx - 2 * pad)).coerceIn(0f, 1f) * 2 - 1) * range
        Canvas(
            Modifier.fillMaxSize().pointerInput(enabled, widthPx) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { o -> onPlace(toX(o.x)) },
                    onDrag = { change, _ -> onPlace(toX(change.position.x)); change.consume() },
                )
            },
        ) {
            val h = size.height
            val track = h * 0.62f
            val top = (h - track) / 2f
            drawRoundRect(Color(0xFF2A1450), Offset(0f, top - 3f), Size(size.width, track + 6f), CornerRadius(track))
            drawRoundRect(
                Brush.verticalGradient(listOf(Palette.Wood, Palette.WoodDark)), Offset(3f, top), Size(size.width - 6f, track),
                CornerRadius(track),
            )
            drawRoundRect(Palette.goldBrush, Offset(0f, top - 3f), Size(size.width, track + 6f), CornerRadius(track), style = Stroke(3f))
            val frac = ((match.strikerX / range + 1) / 2).toFloat().coerceIn(0f, 1f)
            val cx = pad + frac * (size.width - 2 * pad)
            val r = h * 0.46f
            val blocked = enabled && match.strikerBlocked()
            drawStrikerArt(striker, Offset(cx, top + track / 2), r, 0.0)
            if (blocked) drawCircle(Color(0xFFFF5A5A), r * 1.05f, Offset(cx, top + track / 2), style = Stroke(5f))
            if (!enabled) drawRoundRect(Color(0x66200A40), Offset(0f, top - 3f), Size(size.width, track + 6f), CornerRadius(track))
        }
    }
}

@Composable
private fun DialogShell(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xCC12052A)).clickable(enabled = true, onClick = {}), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(32.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF3A1A78), Color(0xFF241050))), RoundedCornerShape(22.dp))
                .border(2.dp, Palette.goldBrush, RoundedCornerShape(22.dp))
                .padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { content() }
    }
}

@Composable
fun GoldButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val audio = LocalAudio.current
    Box(
        modifier
            .background(if (enabled) Palette.goldBrush else Brush.verticalGradient(listOf(Color(0xFF6E6486), Color(0xFF53496B))), RoundedCornerShape(26.dp))
            .clickable(enabled = enabled, onClick = { audio?.play(Sfx.CLICK); onClick() })
            .padding(horizontal = 28.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (enabled) Color(0xFF3A1B00) else Color(0xFFB9B0CC), fontWeight = FontWeight.Bold, fontSize = 16.sp) }
}

@Composable
private fun ResultDialog(match: CarromMatch, mode: GameMode, ai: AiLevel?, reward: MatchReward, cup: Boolean, onAgain: () -> Unit, onExit: () -> Unit) {
    DialogShell {
        val title = when {
            mode == GameMode.PRACTICE -> "Board cleared!"
            match.winner != null && ai == null -> "${match.winner!!.label} wins!"
            match.winner == Player.ONE -> "You win!"
            match.winner == Player.TWO -> "Computer wins"
            else -> "It's a draw"
        }
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Palette.GoldLight)
        if (mode != GameMode.PRACTICE) Text("Score  ${match.score(Player.ONE)} : ${match.score(Player.TWO)}", fontSize = 18.sp, color = Color.White)
        else Text("Points ${match.score(Player.ONE)} in ${match.shotCount} shots", fontSize = 18.sp, color = Color.White)
        if (reward.coins > 0 || reward.xp > 0) {
            Text("+${reward.coins} coins   +${reward.xp} XP", fontSize = 16.sp, color = Palette.Gold, fontWeight = FontWeight.Bold)
            reward.chest?.let { c ->
                Text("${c.tier.label} chest: +${c.coins} coins" + (if (c.gems > 0) "  +${c.gems} gems" else "") + (c.puckId?.let { "  +${Catalog.puck(it).name} coins set!" } ?: ""), fontSize = 14.sp, color = Palette.GoldLight, fontWeight = FontWeight.Bold)
            }
            if (reward.levelsGained.isNotEmpty()) Text("Level ${reward.levelsGained.last()}!  +${reward.levelUpCoins} coins", fontSize = 15.sp, color = Palette.Teal, fontWeight = FontWeight.Bold)
            for (u in reward.unlocked) Text("Unlocked: $u", fontSize = 13.sp, color = Palette.TextSoft)
        }
        if (!cup) GoldButton("Play again", Modifier.fillMaxWidth(), onClick = onAgain)
        GoldButton(if (cup) "Continue" else "Main menu", Modifier.fillMaxWidth(), onClick = onExit)
    }
}

@Composable
private fun PauseDialog(onResume: () -> Unit, onRestart: () -> Unit, onQuit: () -> Unit) {
    DialogShell {
        Text("Paused", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Palette.GoldLight)
        GoldButton("Resume", Modifier.fillMaxWidth(), onClick = onResume)
        GoldButton("Restart", Modifier.fillMaxWidth(), onClick = onRestart)
        GoldButton("Quit to menu", Modifier.fillMaxWidth(), onClick = onQuit)
        Spacer(Modifier.height(2.dp))
    }
}
