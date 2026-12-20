package com.aditya.carromlegends

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.aditya.carromlegends.ui.FxOverlay
import com.aditya.carromlegends.ui.FxState
import com.aditya.carromlegends.ui.LocalFx
import androidx.compose.runtime.LaunchedEffect
import com.aditya.carromlegends.ai.AiLevel
import com.aditya.carromlegends.audio.AudioEngine
import com.aditya.carromlegends.audio.LocalAudio
import com.aditya.carromlegends.audio.MusicTrack
import com.aditya.carromlegends.audio.Sfx
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.save.FileSaveRepository
import com.aditya.carromlegends.save.SaveManager
import com.aditya.carromlegends.tournament.RoundOutcome
import com.aditya.carromlegends.ui.TournamentScreen
import com.aditya.carromlegends.ui.CollectionScreen
import com.aditya.carromlegends.ui.MissionsScreen
import com.aditya.carromlegends.ui.EventsScreen
import com.aditya.carromlegends.ui.LeaderboardScreen
import com.aditya.carromlegends.ui.OnlineFeatureScreen
import com.aditya.carromlegends.ui.RewardsScreen
import com.aditya.carromlegends.ui.GameScreen
import com.aditya.carromlegends.ui.MenuScreen
import com.aditya.carromlegends.ui.Palette
import com.aditya.carromlegends.ui.ProfileScreen

class MainActivity : ComponentActivity() {
    private lateinit var save: SaveManager
    private lateinit var audio: AudioEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        save = SaveManager(FileSaveRepository(filesDir))
        audio = AudioEngine(applicationContext)
        Thread { audio.load() }.start()
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(primary = Palette.Gold, background = Palette.BgTop, surface = Palette.BgMid),
            ) {
                val fx = remember { FxState() }
                CompositionLocalProvider(LocalAudio provides audio, LocalFx provides fx) {
                Box(Modifier.fillMaxSize()) {
                Surface(Modifier.fillMaxSize().systemBarsPadding(), color = Palette.BgTop) {
                    // Which screen is showing. Saved so recreating the activity returns to the same screen.
                    var screen by rememberSaveable { mutableStateOf("menu") }
                    var modeName by rememberSaveable { mutableStateOf(GameMode.CLASSIC.name) }
                    var aiName by rememberSaveable { mutableStateOf("") }
                    var cupMessage by rememberSaveable { mutableStateOf("") }
                    audio.sfxOn = save.data.settings.sound
                    audio.musicOn = save.data.settings.music
                    LaunchedEffect(screen) {
                        audio.setMusic(if (screen == "game" || screen == "cupgame") MusicTrack.GAME else MusicTrack.LOBBY)
                        if (screen != "game") audio.play(Sfx.TRANSITION, 0.5f)
                    }
                    when (screen) {
                        "game" -> GameScreen(
                            mode = GameMode.valueOf(modeName),
                            ai = if (aiName.isEmpty()) null else AiLevel.valueOf(aiName),
                            save = save,
                            onExit = { screen = "menu" },
                        )
                        "profile" -> ProfileScreen(save) { screen = "menu" }
                        "rewards" -> RewardsScreen(save) { screen = "menu" }
                        "collection" -> CollectionScreen(save) { screen = "menu" }
                        "events" -> EventsScreen(save) { screen = "menu" }
                        "missions" -> MissionsScreen(save) { screen = "menu" }
                        "shop" -> CollectionScreen(save, shopMode = true) { screen = "menu" }
                        "feature:leaderboards" -> LeaderboardScreen(save) { screen = "menu" }
                        "feature:friends" -> OnlineFeatureScreen("friends") { screen = "menu" }
                        "feature:online" -> OnlineFeatureScreen("online") { screen = "menu" }
                        "feature:tournaments" -> TournamentScreen(save, cupMessage, onPlayRound = { lvl -> cupMessage = ""; aiName = lvl.name; modeName = GameMode.CLASSIC.name; screen = "cupgame" }, onBack = { cupMessage = ""; screen = "menu" })
                        "cupgame" -> GameScreen(
                            mode = GameMode.CLASSIC,
                            ai = AiLevel.valueOf(aiName),
                            save = save,
                            onExit = { screen = "feature:tournaments" },
                            onFinished = { won ->
                                cupMessage = when (val r = save.reportCupResult(won)) {
                                    is RoundOutcome.NextRound -> "Round won! On to the next match."
                                    is RoundOutcome.Won -> "You won the cup! +${r.prize} coins."
                                    is RoundOutcome.Eliminated -> "You are out of the cup. Better luck next time."
                                    is RoundOutcome.Replay -> "Draw: play this round again."
                                    RoundOutcome.NoActiveRun -> ""
                                }
                            },
                        )
                        else -> MenuScreen(
                            save = save,
                            onNavigate = { screen = it },
                            onPlay = { m, ai ->
                                modeName = m.name
                                aiName = ai?.name ?: ""
                                screen = "game"
                            },
                        )
                    }
                }
                FxOverlay(fx, audio)
                }
                }
            }
        }
    }

    override fun onPause() { super.onPause(); audio.onPause() }
    override fun onResume() { super.onResume(); audio.onResume() }
    override fun onDestroy() { super.onDestroy(); if (isFinishing) audio.release() }
}
