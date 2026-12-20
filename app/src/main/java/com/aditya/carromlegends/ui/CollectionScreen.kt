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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aditya.carromlegends.audio.LocalAudio
import com.aditya.carromlegends.audio.Sfx
import com.aditya.carromlegends.catalog.BoardDef
import com.aditya.carromlegends.catalog.Catalog
import com.aditya.carromlegends.catalog.StrikerDef
import com.aditya.carromlegends.economy.GameProgress
import com.aditya.carromlegends.economy.ShopResult
import com.aditya.carromlegends.save.SaveManager

/** Strikers and boards: preview, buy with coins once the level is reached, and equip. */
@Composable
fun CollectionScreen(save: SaveManager, shopMode: Boolean = false, onBack: () -> Unit) {
    val fx = LocalFx.current
    BackHandler(onBack = onBack)
    val audio = LocalAudio.current
    var tab by remember { mutableStateOf(0) }
    var message by remember { mutableStateOf("") }
    var time by remember { mutableStateOf(0.0) }
    LaunchedEffect(Unit) {
        while (true) { androidx.compose.runtime.withFrameNanos { time = it / 1e9 } }
    }
    val d = save.data
    val level = GameProgress.level(d)

    fun say(r: ShopResult, ok: String) {
        message = when (r) {
            is ShopResult.Ok -> { if (ok.startsWith("Bought")) fx?.unlock(ok.removePrefix("Bought ").removeSuffix("!")); ok }
            is ShopResult.LevelTooLow -> "Reach level ${r.needed} to unlock this."
            ShopResult.NotEnoughCoins -> "Not enough coins or gems yet. Win matches, open chests and claim rewards."
            ShopResult.AlreadyOwned -> "You already own this."
            ShopResult.NotOwned -> "You do not own this yet."
            ShopResult.Unknown -> "Something went wrong."
        }
    }

    Box(Modifier.fillMaxSize().background(Palette.background)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = Palette.GoldLight, fontSize = 34.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 12.dp))
                Text(if (shopMode) "Shop" else "Collection", color = Palette.GoldLight, fontSize = 26.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                Text("Lv $level   ${d.coins} coins   ${d.gems} gems", color = Palette.Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((i, t) in listOf("Strikers", "Boards", "Coins").withIndex()) {
                    Box(
                        Modifier.weight(1f).height(38.dp)
                            .background(if (tab == i) Palette.Gold else Color(0x33FFFFFF), RoundedCornerShape(19.dp))
                            .clickable { tab = i; message = "" },
                        contentAlignment = Alignment.Center,
                    ) { Text(t, color = if (tab == i) Color(0xFF2B0C5E) else Color.White, fontWeight = FontWeight.Bold) }
                }
            }
            if (message.isNotEmpty()) Text(message, color = Palette.Teal, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (shopMode) Text("Items you do not own yet. Coins are earned by playing; nothing here costs real money.", color = Palette.TextSoft, fontSize = 12.sp)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (tab == 0) {
                    for (def in Catalog.strikers.filter { !shopMode || it.id !in d.ownedStrikers }) StrikerRow(def, d.ownedStrikers, d.equippedStriker, level, time,
                        onBuy = { say(save.buyStriker(def.id), "Bought ${def.name}!") },
                        onEquip = { say(save.equipStriker(def.id), "${def.name} equipped.") })
                } else if (tab == 2) {
                    for (def in Catalog.pucks.filter { !shopMode || "puck:${it.id}" !in d.ownedCosmetics }) PuckRow(def, d.ownedCosmetics, d.equippedPuck.ifEmpty { "classic" }, level,
                        onBuy = { say(save.buyPuck(def.id), "Bought ${def.name} coins!") },
                        onEquip = { say(save.equipPuck(def.id), "${def.name} coins equipped.") })
                } else {
                    for (def in Catalog.boards.filter { !shopMode || it.id !in d.ownedBoards }) BoardRow(def, d.ownedBoards, d.equippedBoard, level,
                        onBuy = { say(save.buyBoard(def.id), "Bought ${def.name}!") },
                        onEquip = { say(save.equipBoard(def.id), "${def.name} equipped.") })
                }
            }
        }
    }
}

@Composable
private fun RowShell(rarityColor: Color, equipped: Boolean, preview: @Composable () -> Unit, body: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(Palette.Panel, RoundedCornerShape(14.dp))
            .border(if (equipped) 2.dp else 1.dp, if (equipped) Palette.Gold else rarityColor.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        preview()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) { body() }
    }
}

@Composable
private fun ActionButton(owned: Boolean, equipped: Boolean, level: Int, needLevel: Int, price: Long, onBuy: () -> Unit, onEquip: () -> Unit) {
    when {
        equipped -> Text("Equipped", color = Palette.Teal, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        owned -> GoldButton("Equip", Modifier.size(width = 96.dp, height = 40.dp), onClick = onEquip)
        level < needLevel -> Text("Unlocks at level $needLevel", color = Color(0xFFFFB4A8), fontSize = 12.sp)
        else -> GoldButton("Buy $price", Modifier.size(width = 120.dp, height = 40.dp), onClick = onBuy)
    }
}

@Composable
private fun StrikerRow(def: StrikerDef, owned: Set<String>, equipped: String, level: Int, time: Double, onBuy: () -> Unit, onEquip: () -> Unit) {
    val rc = Color(def.rarity.argb)
    RowShell(rc, equipped == def.id, preview = {
        Canvas(Modifier.size(76.dp)) { drawStrikerArt(def, Offset(size.width / 2, size.height / 2), size.minDimension * 0.34f, time) }
    }) {
        Text(def.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(def.rarity.label, color = rc, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text("Speed ${def.speed}  Power ${def.power}  Control ${def.control}  Precision ${def.precision}", color = Palette.TextSoft, fontSize = 11.sp)
        ActionButton(def.id in owned, equipped == def.id, level, def.unlockLevel, def.price, onBuy, onEquip)
    }
}

@Composable
private fun BoardRow(def: BoardDef, owned: Set<String>, equipped: String, level: Int, onBuy: () -> Unit, onEquip: () -> Unit) {
    val rc = Color(def.rarity.argb)
    RowShell(rc, equipped == def.id, preview = {
        Canvas(Modifier.size(76.dp)) {
            val s = size.minDimension
            drawRoundRect(Color(def.frame), Offset.Zero, Size(s, s), CornerRadius(s * 0.1f))
            drawRoundRect(Brush.verticalGradient(listOf(Color(def.trim1), Color(def.trim2))), Offset.Zero, Size(s, s), CornerRadius(s * 0.1f), style = Stroke(s * 0.03f))
            val m = s * 0.11f
            drawRect(Brush.radialGradient(listOf(Color(def.surfaceA), Color(def.surfaceB)), Offset(s / 2, s / 2), s * 0.7f), Offset(m, m), Size(s - 2 * m, s - 2 * m))
            for (p in listOf(Offset(m, m), Offset(s - m, m), Offset(m, s - m), Offset(s - m, s - m))) drawCircle(Color(def.pocketRing), s * 0.06f, p)
            drawCircle(Color(def.lines), s * 0.2f, Offset(s / 2, s / 2), style = Stroke(s * 0.012f))
            drawCircle(Color(def.trim1), s * 0.04f, Offset(s / 2, s / 2))
        }
    }) {
        Text(def.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(def.rarity.label, color = rc, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text("Same physics on every board. Look only.", color = Palette.TextSoft, fontSize = 11.sp)
        ActionButton(def.id in owned, equipped == def.id, level, def.unlockLevel, def.price, onBuy, onEquip)
    }
}

@Composable
private fun PuckRow(def: com.aditya.carromlegends.catalog.PuckDef, owned: Set<String>, equipped: String, level: Int, onBuy: () -> Unit, onEquip: () -> Unit) {
    val rc = Color(def.rarity.argb)
    val isOwned = "puck:${def.id}" in owned
    RowShell(rc, equipped == def.id, preview = {
        Canvas(Modifier.size(76.dp)) {
            val r = size.minDimension * 0.22f
            drawCoinArt(com.aditya.carromlegends.physics.BodyKind.WHITE, Offset(size.width * 0.3f, size.height * 0.5f), r, def)
            drawCoinArt(com.aditya.carromlegends.physics.BodyKind.BLACK, Offset(size.width * 0.7f, size.height * 0.5f), r, def)
        }
    }) {
        Text(def.name + " coins", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(def.rarity.label, color = rc, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text("Look only. Same weight and size as every coin.", color = Palette.TextSoft, fontSize = 11.sp)
        when {
            equipped == def.id -> Text("Equipped", color = Palette.Teal, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            isOwned -> GoldButton("Equip", Modifier.size(width = 96.dp, height = 40.dp), onClick = onEquip)
            level < def.unlockLevel -> Text("Unlocks at level ${def.unlockLevel}", color = Color(0xFFFFB4A8), fontSize = 12.sp)
            def.gemPrice > 0 -> GoldButton("Buy ${def.gemPrice} gems", Modifier.size(width = 150.dp, height = 40.dp), onClick = onBuy)
            else -> GoldButton("Buy ${def.price}", Modifier.size(width = 120.dp, height = 40.dp), onClick = onBuy)
        }
    }
}
