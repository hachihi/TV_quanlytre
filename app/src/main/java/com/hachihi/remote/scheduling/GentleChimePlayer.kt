package com.hachihi.remote.scheduling

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Plays a gentle, soothing music-box chime (soft C5-E5-G5-C6 notes) instead of a harsh alarm.
 * Pure synthesized sine tones with warm decay — zero bundled audio files required.
 */
object GentleChimePlayer {
    private const val SAMPLE_RATE = 44100

    fun playSoftChime(isBedtime: Boolean = true) {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val freqs = if (isBedtime) {
                    // Calm descending lullaby chime (G5 -> E5 -> C5)
                    doubleArrayOf(783.99, 659.25, 523.25)
                } else {
                    // Gentle warning sparkle (E5 -> G5)
                    doubleArrayOf(659.25, 783.99)
                }
                val noteDurationSec = if (isBedtime) 0.45 else 0.28
                val gapSec = 0.08
                val noteSamples = (SAMPLE_RATE * noteDurationSec).toInt()
                val gapSamples = (SAMPLE_RATE * gapSec).toInt()
                val totalSamples = freqs.size * noteSamples + (freqs.size - 1) * gapSamples
                val buffer = ShortArray(totalSamples)

                var offset = 0
                for (freq in freqs) {
                    for (i in 0 until noteSamples) {
                        val t = i.toDouble() / SAMPLE_RATE
                        // Soft attack & warm exponential decay
                        val attack = (t / 0.025).coerceAtMost(1.0)
                        val decay = exp(-t * 4.2)
                        val env = attack * decay
                        val sample = (sin(2.0 * PI * freq * t) * 0.72 +
                            sin(2.0 * PI * freq * 2.0 * t) * 0.12) * env * 0.38
                        buffer[offset + i] = (sample * Short.MAX_VALUE).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    offset += noteSamples + gapSamples
                }

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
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
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(buffer, 0, buffer.size)
                track.play()
                val durationMs = (totalSamples * 1000L / SAMPLE_RATE) + 120L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            }
        }
    }
}
