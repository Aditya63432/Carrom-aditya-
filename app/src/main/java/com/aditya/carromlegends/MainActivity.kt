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
import com.aditya.carromlegends.game.GameMode
import com.aditya.carromlegends.ui.GameScreen
import com.aditya.carromlegends.ui.MenuScreen
import com.aditya.carromlegends.ui.Palette

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(primary = Palette.Gold, background = Palette.BgTop, surface = Palette.BgMid),
            ) {
                Surface(Modifier.fillMaxSize().systemBarsPadding(), color = Palette.BgTop) {
                    // Which screen is showing. Saved so rotating or recreating the activity returns to the same screen.
                    var modeName by rememberSaveable { mutableStateOf<String?>(null) }
                    val mode = modeName?.let { GameMode.valueOf(it) }
                    if (mode == null) {
                        MenuScreen(onPlay = { modeName = it.name })
                    } else {
                        GameScreen(mode = mode, onExit = { modeName = null })
                    }
                }
            }
        }
    }
}
