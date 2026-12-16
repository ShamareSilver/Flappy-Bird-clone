package com.example.flappybird.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates and plays retro arcade sound effects in memory using [AudioTrack].
 *
 * Synthesizing short 16-bit PCM waveforms avoids external audio asset dependencies
 * while keeping playback low-latency on a dedicated single-thread executor.
 */
class SoundEffects(initialMuted: Boolean = false) {

    @Volatile
    var isMuted: Boolean = initialMuted

    private val executor = Executors.newSingleThreadExecutor()
    private val tracks: Map<Effect, AudioTrack?>

    private enum class Effect {
        FLAP, SCORE, HIT, DIE
    }

    init {
        tracks = mapOf(
            Effect.FLAP to buildTrack(synthesizeFlap()),
            Effect.SCORE to buildTrack(synthesizeScore()),
            Effect.HIT to buildTrack(synthesizeHit()),
            Effect.DIE to buildTrack(synthesizeDie())
        )
    }

    fun playFlap() = play(Effect.FLAP)
    fun playScore() = play(Effect.SCORE)
    fun playHit() = play(Effect.HIT)
    fun playDie() = play(Effect.DIE)

    private fun play(effect: Effect) {
        if (isMuted) return
        val track = tracks[effect] ?: return
        if (executor.isShutdown) return

        executor.execute {
            runCatching {
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.pause()
                    }
                    track.setPlaybackHeadPosition(0)
                    track.play()
                }
            }
        }
    }

    fun release() {
        executor.shutdownNow()
        tracks.values.forEach { track ->
            runCatching {
                track?.stop()
                track?.release()
            }
        }
    }

    private fun buildTrack(samples: ShortArray): AudioTrack? {
        val byteCount = samples.size * 2
        return runCatching {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val format = AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(byteCount)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(samples, 0, samples.size)
            track
        }.getOrNull()
    }

    private fun synthesizeFlap(): ShortArray {
        val durationSec = 0.085f
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 260.0 + 380.0 * t
            val env = sin(PI * t) * 0.45
            phase += 2.0 * PI * freq / SAMPLE_RATE
            samples[i] = (sin(phase) * env * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    private fun synthesizeScore(): ShortArray {
        val durationSec = 0.20f
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            // Classic two-note arcade coin chime (B5 -> E6)
            val freq = if (t < 0.38f) 987.77 else 1318.51
            val env = exp(-t * 6.0) * 0.55
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val wave = if (sin(phase) >= 0.0) 0.7 else -0.7
            samples[i] = (wave * env * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    private fun synthesizeHit(): ShortArray {
        val durationSec = 0.14f
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        val rng = Random(42)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val thud = sin(2.0 * PI * 110.0 * (1.0 - 0.5 * t) * (i.toDouble() / SAMPLE_RATE))
            val noise = (rng.nextFloat() * 2f - 1f) * 0.5
            val env = exp(-t * 14.0) * 0.75
            samples[i] = ((thud * 0.65 + noise * 0.35) * env * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    private fun synthesizeDie(): ShortArray {
        val durationSec = 0.32f
        val count = (SAMPLE_RATE * durationSec).toInt()
        val samples = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = 580.0 - 410.0 * t
            val env = (1.0 - t) * 0.45
            phase += 2.0 * PI * freq / SAMPLE_RATE
            samples[i] = (sin(phase) * env * Short.MAX_VALUE).toInt().toShort()
        }
        return samples
    }

    private companion object {
        const val SAMPLE_RATE = 22050
    }
}
