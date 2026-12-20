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
import com.aditya.carromlegends.ai.AiLevel
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.save.FileSaveRepository
import com.aditya.carromlegends.save.SaveManager
import com.aditya.carromlegends.ui.CollectionScreen
import com.aditya.carromlegends.ui.RewardsScreen
import com.aditya.carromlegends.ui.GameScreen
import com.aditya.carromlegends.ui.MenuScreen
import com.aditya.carromlegends.ui.Palette
import com.aditya.carromlegends.ui.ProfileScreen

class MainActivity : ComponentActivity() {
    private lateinit var save: SaveManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        save = SaveManager(FileSaveRepository(filesDir))
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(primary = Palette.Gold, background = Palette.BgTop, surface = Palette.BgMid),
            ) {
                Surface(Modifier.fillMaxSize().systemBarsPadding(), color = Palette.BgTop) {
                    // Which screen is showing. Saved so recreating the activity returns to the same screen.
                    var screen by rememberSaveable { mutableStateOf("menu") }
                    var modeName by rememberSaveable { mutableStateOf(GameMode.CLASSIC.name) }
                    var aiName by rememberSaveable { mutableStateOf("") }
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
                        else -> MenuScreen(
                            save = save,
                            onProfile = { screen = "profile" },
                            onRewards = { screen = "rewards" },
                            onCollection = { screen = "collection" },
                            onPlay = { m, ai ->
                                modeName = m.name
                                aiName = ai?.name ?: ""
                                screen = "game"
                            },
                        )
                    }
                }
            }
        }
    }
}
