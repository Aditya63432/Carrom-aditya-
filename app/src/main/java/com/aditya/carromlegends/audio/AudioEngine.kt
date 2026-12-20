package com.aditya.carromlegends.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import java.io.File

enum class MusicTrack { NONE, LOBBY, GAME }

/**
 * Plays the synthesized sounds. One SoundPool for short effects and one AudioTrack for the single background loop,
 * so two music tracks can never overlap. Effects and music can be switched off independently.
 * Nothing here can crash the game: audio problems are swallowed and the game stays silent.
 */
class AudioEngine(private val context: Context) {
    private var pool: SoundPool? = null
    private val ids = HashMap<Sfx, Int>()
    private val loaded = HashSet<Int>()
    private val lastPlayed = HashMap<Sfx, Long>()
    private var track: AudioTrack? = null
    private var current = MusicTrack.NONE
    private val musicData = HashMap<MusicTrack, ShortArray>()

    var sfxOn = true
    var musicOn = true
        set(v) { if (v == field) return; field = v; if (!v) stopMusicInternal() else if (wanted != MusicTrack.NONE && !paused) startMusic(wanted) }
    private var wanted = MusicTrack.NONE
    private var paused = false

    fun load() {
        try {
            val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            val sp = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(attrs).build()
            sp.setOnLoadCompleteListener { _, id, status -> if (status == 0) synchronized(loaded) { loaded.add(id) } }
            pool = sp
            val dir = File(context.cacheDir, "sfx").also { it.mkdirs() }
            for (s in Sfx.values()) {
                val f = File(dir, "${s.name.lowercase()}_v1.wav")
                if (!f.exists() || f.length() < 100) f.writeBytes(Synth.toWav(Synth.render(s)))
                ids[s] = sp.load(f.absolutePath, 1)
            }
        } catch (e: Exception) {
            pool = null
        }
    }

    /** [volume] 0..1. The same effect is not replayed within a few milliseconds, so a pile-up of collisions is not a wall of noise. */
    fun play(s: Sfx, volume: Float = 1f) {
        if (!sfxOn) return
        val p = pool ?: return
        val id = ids[s] ?: return
        val ok = synchronized(loaded) { id in loaded }
        if (!ok) return
        val now = System.currentTimeMillis()
        val gap = if (s == Sfx.PLACE) 150L else if (s == Sfx.COIN_HIT || s == Sfx.WALL_HIT) 45L else 35L
        if (now - (lastPlayed[s] ?: 0L) < gap) return
        lastPlayed[s] = now
        try { p.play(id, volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f), 1, 0, 1f) } catch (e: Exception) { }
    }

    fun setMusic(t: MusicTrack) {
        wanted = t
        if (t == MusicTrack.NONE) { stopMusicInternal(); return }
        if (!musicOn || paused) return
        if (t == current && track != null) return
        startMusic(t)
    }

    private fun startMusic(t: MusicTrack) {
        stopMusicInternal()
        try {
            val data = musicData.getOrPut(t) { Synth.music(t == MusicTrack.LOBBY) }
            val tr = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(Synth.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(data.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            tr.write(data, 0, data.size)
            tr.setLoopPoints(0, data.size, -1)
            tr.setVolume(0.55f)
            tr.play()
            track = tr
            current = t
        } catch (e: Exception) {
            track = null
            current = MusicTrack.NONE
        }
    }

    private fun stopMusicInternal() {
        try { track?.stop() } catch (e: Exception) { }
        try { track?.release() } catch (e: Exception) { }
        track = null
        current = MusicTrack.NONE
    }

    /** Call from the activity's onPause / onResume so music never plays in the background. */
    fun onPause() { paused = true; stopMusicInternal() }
    fun onResume() { paused = false; if (musicOn && wanted != MusicTrack.NONE) startMusic(wanted) }

    fun release() {
        stopMusicInternal()
        try { pool?.release() } catch (e: Exception) { }
        pool = null
    }
}
