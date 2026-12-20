package com.aditya.carromlegends

import com.aditya.carromlegends.audio.Sfx
import com.aditya.carromlegends.audio.Synth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SynthTest {
    @Test fun everySoundIsNonEmptyAudibleAndNotClipping() {
        for (s in Sfx.values()) {
            val pcm = Synth.render(s)
            assertTrue("$s too short", pcm.size > Synth.RATE / 30)
            assertTrue("$s too long", pcm.size < Synth.RATE * 3)
            val peak = pcm.maxOf { Math.abs(it.toInt()) }
            assertTrue("$s silent", peak > 5000)
            assertTrue("$s too loud", peak < 24000)
        }
    }

    @Test fun musicLoopsAreTheRightLengthAndQuieterThanEffects() {
        val lobby = Synth.music(true)
        val game = Synth.music(false)
        assertEquals((16 * 60.0 / 84.0 * Synth.RATE).toInt(), lobby.size)
        assertTrue(game.size > Synth.RATE * 8)
        assertTrue(lobby.maxOf { Math.abs(it.toInt()) } < 14000)
        assertTrue(game.maxOf { Math.abs(it.toInt()) } < 10000)
        // loop seam: last and first samples are both near silence or close, so there is no big click
        assertTrue(Math.abs(lobby.last() - lobby.first()) < 4000)
        assertTrue(Math.abs(game.last() - game.first()) < 4000)
    }

    @Test fun wavHeaderIsValid() {
        val pcm = Synth.render(Sfx.CLICK)
        val wav = Synth.toWav(pcm)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
        assertEquals(44 + pcm.size * 2, wav.size)
    }
}
