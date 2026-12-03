package com.futbolito.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Motor de audio táctil estilo ASMR metálico-acrílico para Futbolito.
 * Sintetiza en memoria el "clink" de un balín de acero contra postes y paredes de acrílico,
 * más sonidos de estrella de bono, falta y festejo de gol.
 */
class FutbolitoSoundEngine {

    private val sampleRate = 44100
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile
    private var lastImpactMs = 0L

    /**
     * "Clink" metálico-acrílico proporcional a la fuerza del golpe [strength] (0f..1f).
     */
    fun playImpact(strength: Float) {
        val now = System.currentTimeMillis()
        if (now - lastImpactMs < 42L) return
        lastImpactMs = now

        val vol = (0.22f + strength.coerceIn(0f, 1f) * 0.68f)
        executor.execute {
            try {
                val durationMs = 55
                val samples = (sampleRate * durationMs) / 1000
                val pitch = 0.94 + Random.nextDouble() * 0.12
                val acrylicBody = 920.0 * pitch
                val steelPing = 2480.0 * pitch
                val warmLow = 340.0 * pitch

                val pcm = ShortArray(samples) { i ->
                    val t = i.toDouble() / sampleRate
                    val attack = (t / 0.0012).coerceAtMost(1.0)
                    val s = (
                        sin(2.0 * PI * warmLow * t) * exp(-t * 85.0) * 0.45 +
                            sin(2.0 * PI * acrylicBody * t) * exp(-t * 110.0) * 0.42 +
                            sin(2.0 * PI * steelPing * t) * exp(-t * 165.0) * 0.25
                        ) * attack * vol
                    (s.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
                playPcm(pcm)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Sonido brillante y suave al recoger la estrella dorada de bono.
     */
    fun playStarBonus() {
        executor.execute {
            try {
                val notes = doubleArrayOf(880.0, 1318.51)
                val pcm = buildArpeggio(notes, noteOffsetSec = 0.06, noteDurSec = 0.22, gain = 0.34)
                playPcm(pcm)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Golpe sordo suave al caer en una zona de falta en nivel Experto.
     */
    fun playFoulTrap() {
        executor.execute {
            try {
                val samples = (sampleRate * 0.16).toInt()
                val pcm = ShortArray(samples) { i ->
                    val t = i.toDouble() / sampleRate
                    val freq = 180.0 - t * 420.0
                    val s = sin(2.0 * PI * freq.coerceAtLeast(75.0) * t) * exp(-t * 24.0) * 0.55
                    (s.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
                playPcm(pcm)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Festejo alegre al meter ¡GOOOL! (acorde cálido ascendente).
     */
    fun playGoal() {
        executor.execute {
            try {
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
                val pcm = buildArpeggio(notes, noteOffsetSec = 0.075, noteDurSec = 0.36, gain = 0.32)
                playPcm(pcm)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Silbatazo doble corto al finalizar el partido (Contrarreloj o 1 vs 1).
     */
    fun playMatchEnd() {
        executor.execute {
            try {
                val totalSamples = (sampleRate * 0.45).toInt()
                val pcm = ShortArray(totalSamples) { i ->
                    val t = i.toDouble() / sampleRate
                    val env = when {
                        t < 0.14 -> sin(PI * (t / 0.14))
                        t in 0.20..0.44 -> sin(PI * ((t - 0.20) / 0.24))
                        else -> 0.0
                    }
                    // Trino suave de silbato de árbitro (~2650 Hz modulado a 32 Hz)
                    val trill = 0.85 + 0.15 * sin(2.0 * PI * 32.0 * t)
                    val s = sin(2.0 * PI * 2650.0 * t) * trill * env * 0.30
                    (s.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                }
                playPcm(pcm)
            } catch (_: Exception) {
            }
        }
    }

    private fun buildArpeggio(
        notes: DoubleArray,
        noteOffsetSec: Double,
        noteDurSec: Double,
        gain: Double
    ): ShortArray {
        val offsetSamples = (sampleRate * noteOffsetSec).toInt()
        val durSamples = (sampleRate * noteDurSec).toInt()
        val total = offsetSamples * (notes.size - 1) + durSamples
        val mix = DoubleArray(total)

        notes.forEachIndexed { idx, freq ->
            val start = idx * offsetSamples
            for (i in 0 until durSamples) {
                val t = i.toDouble() / sampleRate
                val attack = (t / 0.005).coerceAtMost(1.0)
                val decay = exp(-t * 11.0)
                val body = sin(2.0 * PI * freq * t) + 0.2 * sin(2.0 * PI * freq * 2.0 * t) * exp(-t * 20.0)
                mix[start + i] += body * attack * decay * gain
            }
        }

        return ShortArray(total) { i ->
            (mix[i].coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun playPcm(pcm: ShortArray) {
        val byteSize = pcm.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferSize = maxOf(byteSize, minBuf)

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
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(bufferSize)
            .build()

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((pcm.size * 1000L) / sampleRate + 20L)
        } finally {
            try {
                track.stop()
            } catch (_: Exception) {
            }
            track.release()
        }
    }

    fun release() {
        executor.shutdownNow()
    }
}

