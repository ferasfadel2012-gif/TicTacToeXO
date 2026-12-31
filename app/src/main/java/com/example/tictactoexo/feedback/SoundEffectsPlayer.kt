package com.example.tictactoexo.feedback

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class SoundEffectsPlayer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun playPlayerTap() = playSequence(
        listOf(Tone(frequencyHz = 520.0, durationMs = 55, volume = 0.24f))
    )

    fun playAiTap() = playSequence(
        listOf(Tone(frequencyHz = 380.0, durationMs = 55, volume = 0.20f))
    )

    fun playWin() = playSequence(
        listOf(
            Tone(frequencyHz = 523.25, durationMs = 95, volume = 0.26f),
            Tone(frequencyHz = 659.25, durationMs = 95, volume = 0.28f),
            Tone(frequencyHz = 783.99, durationMs = 190, volume = 0.30f)
        )
    )

    fun playLose() = playSequence(
        listOf(
            Tone(frequencyHz = 392.0, durationMs = 110, volume = 0.24f),
            Tone(frequencyHz = 311.13, durationMs = 200, volume = 0.24f)
        )
    )

    fun playDraw() = playSequence(
        listOf(
            Tone(frequencyHz = 440.0, durationMs = 80, volume = 0.20f),
            Tone(frequencyHz = 440.0, durationMs = 110, volume = 0.16f)
        )
    )

    fun release() {
        scope.cancel()
    }

    private fun playSequence(tones: List<Tone>) {
        scope.launch {
            runCatching {
                val pcm = synthesizePcm(tones)
                val byteCount = pcm.size * 2
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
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
                    .setBufferSizeInBytes(byteCount)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val totalMs = tones.sumOf { it.durationMs + GAP_MS }
                Thread.sleep(totalMs.toLong() + 40L)
                track.stop()
                track.release()
            }
        }
    }

    private fun synthesizePcm(tones: List<Tone>): ShortArray {
        val gapSamples = (SAMPLE_RATE * GAP_MS) / 1000
        val totalSamples = tones.sumOf { (SAMPLE_RATE * it.durationMs) / 1000 + gapSamples }
        val buffer = ShortArray(totalSamples)
        var offset = 0

        for (tone in tones) {
            val count = (SAMPLE_RATE * tone.durationMs) / 1000
            val fadeSamples = minOf(count / 5, (SAMPLE_RATE * 12) / 1000).coerceAtLeast(1)
            for (i in 0 until count) {
                val t = i.toDouble() / SAMPLE_RATE
                val envelope = when {
                    i < fadeSamples -> i.toFloat() / fadeSamples
                    i > count - fadeSamples -> (count - i).toFloat() / fadeSamples
                    else -> 1f
                }
                // Fundamental sine + subtle second harmonic for a warm wooden chime feel
                val wave = 0.82 * sin(2.0 * PI * tone.frequencyHz * t) +
                    0.18 * sin(2.0 * PI * tone.frequencyHz * 2.0 * t)
                val sample = (wave * tone.volume * envelope * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                buffer[offset + i] = sample.toShort()
            }
            offset += count + gapSamples
        }
        return buffer
    }

    private data class Tone(
        val frequencyHz: Double,
        val durationMs: Int,
        val volume: Float
    )

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val GAP_MS = 28
    }
}
