package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Zero-lag synthesized tactical UI sound effects with precomputed PCM buffers.
 */
object SoundFxEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private const val SAMPLE_RATE = 44100

    private val clickPcm: ShortArray by lazy {
        val total = (SAMPLE_RATE * 35) / 1000
        ShortArray(total) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val p = i.toDouble() / total
            val freq = 1150.0 - 420.0 * p
            val sample = sin(2.0 * PI * freq * t) * exp(-p * 6.5) * 0.22
            (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private val boostPcm: ShortArray by lazy {
        val total = (SAMPLE_RATE * 260) / 1000
        ShortArray(total) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val p = i.toDouble() / total
            val freq = 340.0 + 920.0 * p
            val wave = sin(2.0 * PI * freq * t) * 0.6 + sin(2.0 * PI * (freq * 2.0) * t) * 0.25
            val sample = wave * sin(PI * p) * 0.28
            (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    fun playBoostEngage(enabled: Boolean) {
        if (!enabled) return
        playPcmAsync(boostPcm, 280L)
    }

    fun playTacticalClick(enabled: Boolean) {
        if (!enabled) return
        playPcmAsync(clickPcm, 55L)
    }

    private fun playPcmAsync(pcm: ShortArray, durationMs: Long) {
        scope.launch {
            runCatching {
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
                delay(durationMs)
                track.stop()
                track.release()
            }
        }
    }
}
