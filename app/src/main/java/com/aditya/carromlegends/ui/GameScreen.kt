package com.aditya.carromlegends.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aditya.carromlegends.game.CarromMatch
import com.aditya.carromlegends.game.Phase
import com.aditya.carromlegends.game.Player
import kotlin.math.atan2
import kotlin.math.hypot

/** How far (in board cm) the player must drag back for full power. */
private const val FULL_POWER_DRAG_CM = 14.0

@Composable
fun GameScreen() {
    val match = remember { CarromMatch() }
    // Changing this number makes the canvas and HUD redraw. The physics objects are plain mutable data.
    var frame by remember { mutableStateOf(0L) }
    var aim by remember { mutableStateOf<AimState?>(null) }
    var message by remember { mutableStateOf("Player 1: slide the striker, then pull back and release to shoot.") }

    LaunchedEffect(match) {
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (last != 0L) {
                    match.update((now - last) / 1_000_000_000.0)
                    match.lastResult?.let { r -> if (r.message != message && match.phase != Phase.SIMULATING) message = r.message }
                }
                last = now
                frame = now
            }
        }
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // read `frame` so the HUD follows the game
        val tick = frame
        Hud(match, tick) { match.restart(); aim = null; message = "New match. Player 1 starts." }

        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val density = LocalDensity.current
            val boardPx = with(density) { minOf(maxWidth, maxHeight).toPx() }
            val cfg = match.config
            val framePx = boardPx * 0.06f
            val scale = (boardPx - 2 * framePx) / cfg.boardSize.toFloat()
            val originX = with(density) { (maxWidth.toPx() - boardPx) / 2f } + framePx
            val originY = with(density) { (maxHeight.toPx() - boardPx) / 2f } + framePx
            val tf = BoardTransform(originX, originY, scale, cfg.half.toFloat())

            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(match, originX, originY, scale) {
                        var startX = 0.0
                        var startY = 0.0
                        detectDragGestures(
                            onDragStart = { o ->
                                startX = tf.boardX(o.x); startY = tf.boardY(o.y)
                            },
                            onDragCancel = { aim = null },
                            onDragEnd = {
                                val a = aim
                                aim = null
                                if (a != null && match.phase == Phase.AIMING) {
                                    if (!match.shoot(a.angle, a.power)) message = "Move the striker to a free spot, and pull back further to shoot."
                                }
                            },
                            onDrag = { change, _ ->
                                if (match.phase != Phase.AIMING) {
                                    aim = null
                                } else {
                                    val cx = tf.boardX(change.position.x)
                                    val cy = tf.boardY(change.position.y)
                                    val dx = startX - cx
                                    val dy = startY - cy
                                    val dist = hypot(dx, dy)
                                    aim = if (dist < 0.5) null else AimState(atan2(dy, dx), (dist / FULL_POWER_DRAG_CM).coerceIn(0.0, 1.0))
                                }
                                change.consume()
                            },
                        )
                    },
            ) {
                @Suppress("UNUSED_VARIABLE") val redraw = frame
                drawCarrom(match, tf, aim)
            }
        }

        // striker slider along the baseline
        val cfg = match.config
        val x = match.strikerX.toFloat()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Striker", fontSize = 13.sp, color = Color(0xFFCBB89A))
            Slider(
                value = x,
                onValueChange = { v -> match.placeStriker(v.toDouble()); frame++ },
                valueRange = -cfg.baselineHalfLength.toFloat()..cfg.baselineHalfLength.toFloat(),
                enabled = match.phase == Phase.AIMING,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
        }
        Text(message, fontSize = 14.sp, color = Color(0xFFE8DCC8), modifier = Modifier.fillMaxWidth().height(40.dp))
    }

    if (match.phase == Phase.GAME_OVER) {
        Box(Modifier.fillMaxSize().background(Color(0xAA000000)), contentAlignment = Alignment.Center) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2018)), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${match.winner?.label ?: ""} wins!", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("Score  ${match.score(Player.ONE)} : ${match.score(Player.TWO)}", fontSize = 18.sp, color = Color.White)
                    Button(onClick = { match.restart(); aim = null; message = "New match. Player 1 starts."; frame++ }) { Text("Play again") }
                }
            }
        }
    }
}

@Composable
private fun Hud(match: CarromMatch, @Suppress("UNUSED_PARAMETER") tick: Long, onRestart: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        for (p in Player.values()) {
            val active = match.current == p && match.phase != Phase.GAME_OVER
            Card(
                Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = if (active) Color(0xFF4A3516) else Color(0xFF211A13)),
                shape = RoundedCornerShape(12.dp),
            ) {
                Column(Modifier.padding(10.dp)) {
                    Text(
                        "${p.label} (${if (p == Player.ONE) "white" else "black"})",
                        fontSize = 12.sp, color = if (active) Color(0xFFE0A526) else Color(0xFFA89880),
                    )
                    Text("${match.score(p)} pts   ${match.coinsLeft(p)} left", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
        Button(onClick = onRestart) { Text("Restart") }
    }
    Spacer(Modifier.height(0.dp))
}
