package com.notch.nplayer.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Singleton

/**
 * Separador de audio en tiempo real.
 *
 * - Voces: componente central (mid) de la mezcla estéreo.
 * - Instrumental: componente lateral (side), dividida en 4 bandas mediante
 *   crossovers de un polo en cascada (bajo, guitarra, otros, batería).
 *
 * Cada stem tiene su propia ganancia, por lo que todos los deslizadores
 * afectan realmente al audio. Es una aproximación DSP eficiente; no requiere
 * modelos ni aumentar el tamaño de la app.
 */
@UnstableApi
@Singleton
class KaraokeProcessor @javax.inject.Inject constructor() : BaseAudioProcessor() {

    @Volatile var vocalGain: Float = 1f
    @Volatile var drumsGain: Float = 1f
    @Volatile var bassGain: Float = 1f
    @Volatile var guitarGain: Float = 1f
    @Volatile var othersGain: Float = 1f

    /** Ganancia global del instrumental (usada por las 2 barras de karaoke). */
    @Volatile var instrumentalGain: Float = 1f

    /** 0 normal, 1 instrumental (sin voces), 2 voces (sin instrumental). */
    @Volatile var mode: Int = 0

    private var channelCount: Int = 0
    private var encoding: Int = 0
    private var sampleRate: Int = 44100

    // Estados de los crossovers por canal (estéreo).
    private var bassL = 0f; private var bassR = 0f
    private var guitarL = 0f; private var guitarR = 0f
    private var othersL = 0f; private var othersR = 0f

    private var bassAlpha = 0f
    private var guitarAlpha = 0f
    private var othersAlpha = 0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) return AudioProcessor.AudioFormat.NOT_SET
        if (inputAudioFormat.sampleRate <= 0 || inputAudioFormat.channelCount <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channelCount = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding
        sampleRate = inputAudioFormat.sampleRate
        val dt = 1f / sampleRate
        bassAlpha = onePole(150f, dt)
        guitarAlpha = onePole(800f, dt)
        othersAlpha = onePole(4000f, dt)
        resetFilters()
        return inputAudioFormat
    }

    private fun onePole(cutoffHz: Float, dt: Float): Float {
        val w = (2f * Math.PI * cutoffHz * dt).toFloat()
        return w / (1f + w)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val output = replaceOutputBuffer(size)

        val vg = vocalGain
        val dg = drumsGain
        val bg = bassGain
        val gg = guitarGain
        val og = othersGain
        val ig = instrumentalGain
        val m = mode
        val channels = channelCount

        inputBuffer.order(ByteOrder.nativeOrder())
        output.order(ByteOrder.nativeOrder())

        if (channels < 2) {
            output.put(inputBuffer)
            inputBuffer.position(inputBuffer.limit())
            output.flip()
            return
        }

        val frameSize = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frameCount = size / (frameSize * channels)

        // Multiplicadores según modo karaoke.
        val vMul = if (m == 1) 0f else vg
        val iMul = if (m == 2) 0f else ig

        if (encoding == C.ENCODING_PCM_FLOAT) {
            for (i in 0 until frameCount) {
                val l = inputBuffer.float
                val r = inputBuffer.float
                val extras = FloatArray(channels - 2) { inputBuffer.float }

                val mid = (l + r) * 0.5f
                val side = (l - r) * 0.5f

                val (bass, guitar, others, drums) = splitSide(side)

                val midOut = mid * vMul
                val sideOut = (bass * bg + guitar * gg + others * og + drums * dg) * iMul

                output.putFloat(midOut + sideOut)
                output.putFloat(midOut - sideOut)
                for (c in extras) output.putFloat(c)
            }
        } else {
            for (i in 0 until frameCount) {
                val lIn = inputBuffer.short.toFloat() / 32768f
                val rIn = inputBuffer.short.toFloat() / 32768f
                val extras = IntArray(channels - 2) { inputBuffer.short.toInt() }

                val mid = (lIn + rIn) * 0.5f
                val side = (lIn - rIn) * 0.5f

                val (bass, guitar, others, drums) = splitSide(side)

                val midOut = mid * vMul
                val sideOut = (bass * bg + guitar * gg + others * og + drums * dg) * iMul

                val left = (midOut + sideOut).coerceIn(-1f, 1f)
                val right = (midOut - sideOut).coerceIn(-1f, 1f)
                output.putShort((left * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                output.putShort((right * 32767f).toInt().coerceIn(-32768, 32767).toShort())
                for (c in extras) output.putShort(c.toShort())
            }
        }

        inputBuffer.position(inputBuffer.limit())
        output.flip()
    }

    /**
     * Divide el canal lateral en 4 bandas complementarias:
     * bajo (<150 Hz), guitarra (150–800), otros (800–4000) y batería (>4000).
     * La suma de las 4 bandas reconstruye exactamente el side original.
     */
    private fun splitSide(side: Float): Quad {
        bassL += bassAlpha * (side - bassL)
        val bass = bassL

        val rest1 = side - bass
        guitarL += guitarAlpha * (rest1 - guitarL)
        val guitar = guitarL

        val rest2 = rest1 - guitar
        othersL += othersAlpha * (rest2 - othersL)
        val others = othersL

        val drums = rest2 - others
        return Quad(bass, guitar, others, drums)
    }

    private data class Quad(val bass: Float, val guitar: Float, val others: Float, val drums: Float)

    override fun onFlush() {
        resetFilters()
    }

    override fun onReset() {
        resetFilters()
        channelCount = 0
    }

    private fun resetFilters() {
        bassL = 0f; bassR = 0f
        guitarL = 0f; guitarR = 0f
        othersL = 0f; othersR = 0f
    }
}