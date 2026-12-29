package com.hahuboard.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** The short sounds the app makes besides the letter recordings. */
enum class Sfx {
    /** A tap on a chart letter, a button or a choice. */
    TAP,

    /** The game starts. */
    START,

    /** A correct answer. */
    CORRECT,

    /** A wrong answer. */
    WRONG,

    /** A letter lands on the pile. */
    LAND,

    /** A new level. */
    LEVEL_UP,

    /** The pile reached the line. */
    GAME_OVER,

    /** Pause or resume. */
    PAUSE,
}

/**
 * Sound effects, synthesised once at start-up so the app needs no extra audio files.
 * Playback volume follows the master volume / mute setting through [volume].
 */
class SoundEffects(private val volume: () -> Float) {

    private val tracks = HashMap<Sfx, AudioTrack>()

    init {
        for (sfx in Sfx.entries) {
            val samples = synthesise(sfx)
            runCatching {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * 2)
                    .build()
                track.write(samples, 0, samples.size)
                tracks[sfx] = track
            }
        }
    }

    fun play(sfx: Sfx) {
        val v = volume().coerceIn(0f, 1f)
        if (v <= 0f) return
        val track = tracks[sfx] ?: return
        runCatching {
            track.stop()
            track.reloadStaticData()
            track.setVolume(v)
            track.play()
        }
    }

    fun release() {
        tracks.values.forEach { runCatching { it.release() } }
        tracks.clear()
    }

    private companion object {
        const val SAMPLE_RATE = 22050

        /** A note: frequency (Hz) or a glide to [endHz], length in seconds, loudness 0..1. */
        data class Note(val hz: Double, val seconds: Double, val gain: Double = 0.6, val endHz: Double = hz, val square: Boolean = false)

        fun synthesise(sfx: Sfx): ShortArray = when (sfx) {
            Sfx.TAP -> render(Note(1200.0, 0.045, 0.35, 900.0))
            Sfx.START -> render(Note(392.0, 0.09), Note(523.25, 0.09), Note(784.0, 0.18))
            Sfx.CORRECT -> render(Note(659.25, 0.07), Note(987.77, 0.16))
            Sfx.WRONG -> render(Note(180.0, 0.22, 0.45, 120.0, square = true))
            Sfx.LAND -> render(Note(150.0, 0.12, 0.7, 55.0))
            Sfx.LEVEL_UP -> render(Note(523.25, 0.08), Note(659.25, 0.08), Note(783.99, 0.08), Note(1046.5, 0.25))
            Sfx.GAME_OVER -> render(Note(392.0, 0.18), Note(329.63, 0.18), Note(261.63, 0.18), Note(196.0, 0.5, 0.6))
            Sfx.PAUSE -> render(Note(600.0, 0.06, 0.4), Note(450.0, 0.08, 0.4))
        }

        fun render(vararg notes: Note): ShortArray {
            val total = notes.sumOf { (it.seconds * SAMPLE_RATE).toInt() }
            val out = ShortArray(total)
            var offset = 0
            for (n in notes) {
                val count = (n.seconds * SAMPLE_RATE).toInt()
                var phase = 0.0
                for (i in 0 until count) {
                    val t = i.toDouble() / count
                    val hz = n.hz + (n.endHz - n.hz) * t
                    phase += 2 * PI * hz / SAMPLE_RATE
                    var s = sin(phase)
                    if (n.square) s = if (s >= 0) 0.7 else -0.7
                    // Short attack, exponential decay: avoids clicks and sounds like a plucked tone.
                    val attack = minOf(1.0, i / (SAMPLE_RATE * 0.004))
                    val envelope = attack * exp(-3.2 * t)
                    out[offset + i] = (s * envelope * n.gain * Short.MAX_VALUE).toInt().toShort()
                }
                offset += count
            }
            return out
        }
    }
}
