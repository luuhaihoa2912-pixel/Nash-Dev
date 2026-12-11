package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes crisp cyber-tactical PCM sound effects using AudioTrack
 * without needing external audio asset files.
 */
object SoundFxEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private const val SAMPLE_RATE = 44100

    fun playIntroSweep(enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            playGeneratedBuffer(durationMs = 520) { t, progress ->
                val freq = 210.0 + (780.0 * progress * progress)
                val harmonic = sin(2.0 * PI * freq * t) * 0.55 +
                    sin(2.0 * PI * (freq * 1.5) * t) * 0.25
                val lockClick = if (progress > 0.78) {
                    sin(2.0 * PI * 1420.0 * t) * exp(-(progress - 0.78) * 35.0) * 0.45
                } else 0.0
                val envelope = when {
                    progress < 0.08 -> progress / 0.08
                    progress > 0.85 -> (1.0 - progress) / 0.15
                    else -> 1.0
                }
                (harmonic + lockClick) * envelope * 0.28
            }
        }
    }

    fun playBoostEngage(enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            playGeneratedBuffer(durationMs = 340) { t, progress ->
                val freq = 320.0 + 960.0 * progress
                val wave = sin(2.0 * PI * freq * t) * 0.6 +
                    sin(2.0 * PI * (freq * 2.0) * t) * 0.25
                val envelope = sin(PI * progress)
                wave * envelope * 0.30
            }
        }
    }

    fun playTacticalClick(enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            playGeneratedBuffer(durationMs = 45) { t, progress ->
                val freq = 1150.0 - 450.0 * progress
                val envelope = exp(-progress * 6.5)
                sin(2.0 * PI * freq * t) * envelope * 0.22
            }
        }
    }

    private fun playGeneratedBuffer(
        durationMs: Int,
        sampleFn: (timeSec: Double, progress: Double) -> Double
    ) {
        runCatching {
            val totalSamples = (SAMPLE_RATE * durationMs) / 1000
            val pcm = ShortArray(totalSamples)
            for (i in 0 until totalSamples) {
                val t = i.toDouble() / SAMPLE_RATE
                val progress = i.toDouble() / totalSamples
                val sample = sampleFn(t, progress).coerceIn(-1.0, 1.0)
                pcm[i] = (sample * Short.MAX_VALUE).toInt().toShort()
            }

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 40L)
            track.stop()
            track.release()
        }
    }
}
