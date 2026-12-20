package com.aditya.carromlegends.audio

import androidx.compose.runtime.staticCompositionLocalOf

/** The audio engine for the current screen tree. Null in previews and tests, where nothing is played. */
val LocalAudio = staticCompositionLocalOf<AudioEngine?> { null }
