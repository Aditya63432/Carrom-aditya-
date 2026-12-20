package com.aditya.carromlegends.audio

import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** Every sound the game plays. All of them are made by [Synth] in code, so there are no borrowed audio files. */
enum class Sfx {
    CLICK, MENU_OPEN, TRANSITION, PLACE, PULL, RELEASE, COIN_HIT, WALL_HIT, POCKET, QUEEN, GOOD_SHOT, FOUL,
    TURN, WIN, LOSE, REWARD, COIN_COLLECT, CHEST, LEVEL_UP, UNLOCK, TOURNAMENT_ENTRY, MATCH_START,
}

/**
 * Tiny sound synthesizer: mono 16-bit PCM at [RATE] Hz. Pure Kotlin so it can be unit tested.
 * Sounds are kept short and at moderate volume (peak about 0.6) so nothing is harsh.
 */
object Synth {
    const val RATE = 22050

    private class Rng(var s: Long = 12345L) {
        fun next(): Double { s = (s * 1103515245L + 12345L) and 0x7fffffffL; return s / 1073741823.5 - 1.0 }
    }

    private fun buf(seconds: Double) = DoubleArray((seconds * RATE).toInt())

    /** Adds a decaying sine (optionally sliding in pitch) starting at [start] seconds. */
    private fun tone(b: DoubleArray, start: Double, dur: Double, f0: Double, f1: Double = f0, amp: Double = 0.5, decay: Double = 6.0, attack: Double = 0.004, harm: Double = 0.0) {
        val s0 = (start * RATE).toInt()
        val n = (dur * RATE).toInt()
        var phase = 0.0
        for (i in 0 until n) {
            val idx = s0 + i
            if (idx !in b.indices) break
            val t = i.toDouble() / RATE
            val f = f0 + (f1 - f0) * (i.toDouble() / n)
            phase += 2 * PI * f / RATE
            val env = (if (t < attack) t / attack else 1.0) * exp(-decay * t / dur)
            b[idx] += (sin(phase) + harm * sin(2 * phase)) * amp * env
        }
    }

    private fun noise(b: DoubleArray, start: Double, dur: Double, amp: Double, decay: Double, lowpass: Double = 0.3, seed: Long = 1) {
        val r = Rng(seed)
        var y = 0.0
        val s0 = (start * RATE).toInt()
        val n = (dur * RATE).toInt()
        for (i in 0 until n) {
            val idx = s0 + i
            if (idx !in b.indices) break
            y += lowpass * (r.next() - y)
            b[idx] += y * amp * exp(-decay * i.toDouble() / n)
        }
    }

    private fun finish(b: DoubleArray, peak: Double = 0.6): ShortArray {
        var m = 0.0
        for (v in b) m = maxOf(m, abs(v))
        val g = if (m > 1e-9) peak / m else 1.0
        val out = ShortArray(b.size)
        val fade = (0.004 * RATE).toInt().coerceAtLeast(1)
        for (i in b.indices) {
            var v = b[i] * g
            if (i < fade) v *= i.toDouble() / fade
            if (i > b.size - fade) v *= (b.size - i).toDouble() / fade
            out[i] = (v * 32767).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun note(semi: Int, base: Double = 261.63) = base * 2.0.pow(semi / 12.0)

    fun render(s: Sfx): ShortArray = when (s) {
        Sfx.CLICK -> buf(0.07).also { tone(it, 0.0, 0.07, 1400.0, 900.0, 0.5, 9.0, 0.001); noise(it, 0.0, 0.01, 0.2, 5.0, 0.6) }
        Sfx.MENU_OPEN -> buf(0.22).also { tone(it, 0.0, 0.2, 400.0, 800.0, 0.4, 4.0); tone(it, 0.05, 0.17, 600.0, 1200.0, 0.25, 4.0) }
        Sfx.TRANSITION -> buf(0.25).also { noise(it, 0.0, 0.25, 0.5, 3.0, 0.08, 7); tone(it, 0.0, 0.25, 300.0, 700.0, 0.12, 5.0) }
        Sfx.PLACE -> buf(0.09).also { tone(it, 0.0, 0.09, 520.0, 380.0, 0.5, 8.0, 0.002); noise(it, 0.0, 0.015, 0.25, 4.0, 0.5, 3) }
        Sfx.PULL -> buf(0.18).also { tone(it, 0.0, 0.18, 180.0, 300.0, 0.3, 3.0, 0.02, 0.3) }
        Sfx.RELEASE -> buf(0.2).also { noise(it, 0.0, 0.2, 0.5, 5.0, 0.18, 11); tone(it, 0.0, 0.2, 520.0, 160.0, 0.4, 6.0, 0.002) }
        Sfx.COIN_HIT -> buf(0.12).also { tone(it, 0.0, 0.12, 1750.0, 1500.0, 0.45, 9.0, 0.001, 0.3); tone(it, 0.0, 0.1, 2650.0, 2400.0, 0.2, 10.0, 0.001) }
        Sfx.WALL_HIT -> buf(0.12).also { tone(it, 0.0, 0.12, 240.0, 170.0, 0.6, 8.0, 0.001, 0.2); noise(it, 0.0, 0.03, 0.3, 4.0, 0.3, 5) }
        Sfx.POCKET -> buf(0.34).also { noise(it, 0.0, 0.08, 0.3, 4.0, 0.25, 9); tone(it, 0.02, 0.3, 700.0, 140.0, 0.55, 6.0, 0.002) }
        Sfx.QUEEN -> buf(0.6).also { for ((i, n) in listOf(0, 4, 7, 12).withIndex()) tone(it, i * 0.09, 0.4, note(n, 523.25), note(n, 523.25), 0.3, 5.0, 0.004, 0.2) }
        Sfx.GOOD_SHOT -> buf(0.3).also { tone(it, 0.0, 0.14, note(7, 523.25), note(7, 523.25), 0.4, 6.0); tone(it, 0.1, 0.2, note(12, 523.25), note(12, 523.25), 0.4, 6.0) }
        Sfx.FOUL -> buf(0.35).also { tone(it, 0.0, 0.16, 220.0, 200.0, 0.4, 4.0, 0.004, 0.6); tone(it, 0.15, 0.2, 165.0, 140.0, 0.4, 4.0, 0.004, 0.6) }
        Sfx.TURN -> buf(0.14).also { tone(it, 0.0, 0.13, 880.0, 880.0, 0.35, 8.0, 0.003); tone(it, 0.0, 0.13, 1320.0, 1320.0, 0.12, 8.0, 0.003) }
        Sfx.WIN -> buf(1.3).also { for ((i, n) in listOf(0, 4, 7, 12, 16, 19).withIndex()) tone(it, i * 0.14, 0.6, note(n, 392.0), note(n, 392.0), 0.28, 4.0, 0.005, 0.3) }
        Sfx.LOSE -> buf(1.0).also { for ((i, n) in listOf(7, 3, 0, -5).withIndex()) tone(it, i * 0.22, 0.5, note(n, 392.0), note(n, 392.0), 0.3, 4.5, 0.01, 0.2) }
        Sfx.REWARD -> buf(0.5).also { for ((i, n) in listOf(0, 7, 12).withIndex()) tone(it, i * 0.09, 0.3, note(n, 659.25), note(n, 659.25), 0.3, 6.0) }
        Sfx.COIN_COLLECT -> buf(0.2).also { tone(it, 0.0, 0.07, 1318.5, 1318.5, 0.4, 7.0, 0.001, 0.2); tone(it, 0.06, 0.14, 1975.5, 1975.5, 0.4, 7.0, 0.001, 0.2) }
        Sfx.CHEST -> buf(0.9).also { noise(it, 0.0, 0.25, 0.3, 4.0, 0.06, 13); tone(it, 0.15, 0.2, 200.0, 320.0, 0.4, 3.0); for ((i, n) in listOf(0, 4, 7, 12, 16).withIndex()) tone(it, 0.3 + i * 0.07, 0.4, note(n, 784.0), note(n, 784.0), 0.22, 5.0) }
        Sfx.LEVEL_UP -> buf(1.0).also { for ((i, n) in listOf(0, 4, 7, 12, 7, 12, 16).withIndex()) tone(it, i * 0.1, 0.45, note(n, 523.25), note(n, 523.25), 0.26, 4.5, 0.004, 0.25) }
        Sfx.UNLOCK -> buf(0.7).also { tone(it, 0.0, 0.2, 500.0, 1000.0, 0.3, 3.0); for ((i, n) in listOf(0, 5, 9, 14).withIndex()) tone(it, 0.15 + i * 0.08, 0.35, note(n, 880.0), note(n, 880.0), 0.2, 5.0) }
        Sfx.TOURNAMENT_ENTRY -> buf(0.6).also { tone(it, 0.0, 0.25, 196.0, 196.0, 0.35, 3.0, 0.005, 0.5); tone(it, 0.2, 0.35, 392.0, 392.0, 0.35, 3.0, 0.005, 0.5); noise(it, 0.0, 0.1, 0.2, 5.0, 0.2, 21) }
        Sfx.MATCH_START -> buf(0.5).also { tone(it, 0.0, 0.12, 440.0, 440.0, 0.35, 6.0); tone(it, 0.15, 0.12, 440.0, 440.0, 0.35, 6.0); tone(it, 0.3, 0.2, 880.0, 880.0, 0.4, 5.0) }
    }.let { finish(it) }

    /**
     * A gentle looping background track. [lobby] = true is a slow warm pad with a soft arpeggio;
     * false is a quieter, steadier pulse for gameplay. The loop length is a whole number of bars, so it repeats without a click.
     */
    fun music(lobby: Boolean): ShortArray {
        val bpm = if (lobby) 84.0 else 100.0
        val beat = 60.0 / bpm
        val bars = 4
        val dur = beat * 4 * bars
        val b = buf(dur)
        val roots = if (lobby) listOf(0, -4, -7, -5) else listOf(-12 + 9, -12 + 5, -12, -12 + 7) // A minor-ish / C major
        val minor = if (lobby) listOf(0, 3, 7) else listOf(0, 3, 7)
        for (bar in 0 until bars) {
            val t0 = bar * beat * 4
            val root = roots[bar]
            for (n in minor) tone(b, t0, beat * 4, note(root + n - 12, 261.63), note(root + n - 12, 261.63), if (lobby) 0.16 else 0.1, 0.8, 0.25, 0.1)
            val steps = if (lobby) 8 else 4
            for (k in 0 until steps) {
                val deg = minor[k % 3] + 12 * (k / 3 % 2)
                tone(b, t0 + k * beat * 4 / steps, beat * 0.9, note(root + deg, 261.63), note(root + deg, 261.63), if (lobby) 0.12 else 0.07, 5.0, 0.004)
            }
            if (!lobby) tone(b, t0, 0.1, 90.0, 60.0, 0.15, 8.0, 0.002)
        }
        return finish(b, if (lobby) 0.35 else 0.25)
    }

    fun toWav(pcm: ShortArray): ByteArray {
        val o = ByteArrayOutputStream()
        fun i32(v: Int) { o.write(v and 255); o.write((v shr 8) and 255); o.write((v shr 16) and 255); o.write((v shr 24) and 255) }
        fun i16(v: Int) { o.write(v and 255); o.write((v shr 8) and 255) }
        val dataLen = pcm.size * 2
        o.write("RIFF".toByteArray()); i32(36 + dataLen); o.write("WAVE".toByteArray())
        o.write("fmt ".toByteArray()); i32(16); i16(1); i16(1); i32(RATE); i32(RATE * 2); i16(2); i16(16)
        o.write("data".toByteArray()); i32(dataLen)
        for (s in pcm) i16(s.toInt())
        return o.toByteArray()
    }
}
