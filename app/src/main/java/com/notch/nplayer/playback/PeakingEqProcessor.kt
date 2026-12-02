package com.notch.nplayer.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Ecualizador gráfico de **10 bandas** (31 Hz – 16 kHz) implementado como
 * procesador de audio de Media3 (biquads peaking EQ, receta RBJ).
 *
 * A diferencia del `Equalizer` del sistema (solo 5 bandas en la mayoría de
 * dispositivos), este DSP ofrece el patrón de Lark Player: 10 deslizadores
 * verticales 31/62/125/250/500/1K/2K/4K/8K/16K con ganancia ±15 dB.
 *
 * Se inserta en la cadena de `DefaultAudioSink` vía `setAudioProcessors()`,
 * por lo que procesa todo el audio PCM (16 bits o float) antes de salir al
 * AudioTrack, sin afectar a la velocidad (SonicAudioProcessor se mantiene
 * después en la cadena por defecto).
 *
 * Hilos: `queueInput` se llama en el hilo de reproducción; `setGain` desde la
 * UI. Los coeficientes se recalculan en un array nuevo y se publican con
 * volatile para no necesitar bloqueos en el audio thread.
 */
@Singleton
class PeakingEqProcessor @Inject constructor() : BaseAudioProcessor() {

    companion object {
        /** Frecuencias centrales de las 10 bandas (patrón Lark: 31 Hz–16 kHz). */
        val BAND_FREQUENCIES = intArrayOf(
            31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000,
        )
        const val BAND_COUNT = 10
        const val MIN_GAIN_DB = -15f
        const val MAX_GAIN_DB = 15f

        /** Q de los filtros peaking (bandwidth ≈ 1 octava, solapamiento suave). */
        private const val Q = 1.4f
    }

    /** Etiquetas legibles de cada banda ("31", "62", …, "16K"). */
    val bandLabels: List<String> = BAND_FREQUENCIES.map { hz ->
        if (hz >= 1000) "${hz / 1000}K" else "$hz"
    }

    /** Activa/desactiva el EQ (si está inactivo el audio pasa sin procesar). */
    @Volatile
    var enabled: Boolean = false

    /** Ganancias actuales en dB (solo las escribe el hilo UI). */
    private val gainsDb = FloatArray(BAND_COUNT)

    /** Coeficientes normalizados (b0,b1,b2,a1,a2) × 10 bandas — publicación volatile. */
    @Volatile
    private var coefficients: FloatArray = FloatArray(BAND_COUNT * 5)

    /** Estado de filtros por canal y banda: [ch][band] → z1,z2 (Forma II transpuesta). */
    private var filterState: FloatArray = FloatArray(0)

    private var channelCount: Int = 0
    private var sampleRate: Int = 44100
    private var encoding: Int = C.ENCODING_PCM_16BIT

    /**
     * Fija la ganancia de una banda en dB (se recorta a [MIN_GAIN_DB], [MAX_GAIN_DB]).
     * Llamar desde la UI; es seguro durante la reproducción.
     */
    fun setGain(band: Int, gainDb: Float) {
        if (band !in 0 until BAND_COUNT) return
        gainsDb[band] = gainDb.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        recomputeCoefficients()
    }

    /** Aplica las 10 ganancias de una vez (presets). */
    fun setGains(newGains: FloatArray) {
        for (i in 0 until BAND_COUNT) {
            gainsDb[i] = newGains.getOrElse(i) { 0f }.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        }
        recomputeCoefficients()
    }

    /** Ganancias actuales en dB (copia). */
    fun currentGains(): FloatArray = gainsDb.copyOf()

    /** Llama cuando cambia enabled para limpiar el estado de filtros. */
    fun onEnabledChanged() {
        resetStates()
    }

    // ─────────────────────── AudioProcessor ───────────────────────

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat,
    ): AudioProcessor.AudioFormat {
        // Solo PCM manejable; si no, inactivo → la cadena lo salta (passthrough seguro)
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        if (inputAudioFormat.sampleRate <= 0 || inputAudioFormat.channelCount <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }

        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding
        filterState = FloatArray(channelCount * BAND_COUNT * 2)
        recomputeCoefficients()
        // Salida idéntica a la entrada (no cambiamos formato)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val output = replaceOutputBuffer(size)

        if (!enabled) {
            // Passthrough: copia tal cual (consume el input igual que el procesado)
            output.put(inputBuffer)
            output.flip()
            return
        }

        val gains = coefficients // referencia estable para este buffer
        val state = filterState
        val channels = channelCount
        val frameSize = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frameCount = size / (frameSize * channels)

        // ByteBuffer de entrada en orden nativo (lo garantiza DefaultAudioSink)
        val src = inputBuffer.duplicate().order(ByteOrder.nativeOrder())

        if (encoding == C.ENCODING_PCM_FLOAT) {
            for (frame in 0 until frameCount) {
                for (ch in 0 until channels) {
                    var x = src.float
                    x = processSample(x, ch, gains, state)
                    output.putFloat(x)
                }
            }
        } else {
            for (frame in 0 until frameCount) {
                for (ch in 0 until channels) {
                    var x = src.short.toFloat() / 32768f
                    x = processSample(x, ch, gains, state)
                    val out = (x * 32767f).roundToInt().coerceIn(-32768, 32767)
                    output.putShort(out.toShort())
                }
            }
        }

        // Consumir cualquier resto (bytes sueltos no alineados a frame)
        if (src.hasRemaining()) {
            output.put(src)
        }
        inputBuffer.position(inputBuffer.limit())
        output.flip()
    }

    /** Biquad peaking en Forma II transpuesta para una muestra de un canal. */
    private fun processSample(
        input: Float,
        channel: Int,
        gains: FloatArray,
        state: FloatArray,
    ): Float {
        var x = input
        var base = (channel * BAND_COUNT) * 2
        for (band in 0 until BAND_COUNT) {
            val c = band * 5
            val b0 = gains[c]
            val b1 = gains[c + 1]
            val b2 = gains[c + 2]
            val a1 = gains[c + 3]
            val a2 = gains[c + 4]

            val z1 = state[base]
            val z2 = state[base + 1]
            val y = b0 * x + z1
            state[base] = b1 * x - a1 * y + z2
            state[base + 1] = b2 * x - a2 * y
            x = y
            base += 2
        }
        // Limitador suave de picos (evita clipping con ganancias altas)
        return if (x > 1f) 1f else if (x < -1f) -1f else x
    }

    override fun onFlush() {
        resetStates()
    }

    override fun onReset() {
        resetStates()
        channelCount = 0
    }

    // ─────────────────────── Internos ───────────────────────

    private fun resetStates() {
        val state = filterState
        java.util.Arrays.fill(state, 0f)
    }

    /** Recalcula los coeficientes RBJ peakingEQ de las 10 bandas y los publica. */
    private fun recomputeCoefficients() {
        val sr = sampleRate.toDouble()
        val newCoeffs = FloatArray(BAND_COUNT * 5)
        for (band in 0 until BAND_COUNT) {
            val gainDb = gainsDb[band]
            val a = Math.pow(10.0, gainDb / 40.0)          // amplitud lineal
            val w0 = 2.0 * Math.PI * BAND_FREQUENCIES[band] / sr
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * Q)

            val b0 = 1.0 + alpha * a
            val b1 = -2.0 * cosW0
            val b2 = 1.0 - alpha * a
            val a0 = 1.0 + alpha / a
            val a1 = -2.0 * cosW0
            val a2 = 1.0 - alpha / a

            val c = band * 5
            newCoeffs[c] = (b0 / a0).toFloat()
            newCoeffs[c + 1] = (b1 / a0).toFloat()
            newCoeffs[c + 2] = (b2 / a0).toFloat()
            newCoeffs[c + 3] = (a1 / a0).toFloat()
            newCoeffs[c + 4] = (a2 / a0).toFloat()
        }
        coefficients = newCoeffs
    }
}
