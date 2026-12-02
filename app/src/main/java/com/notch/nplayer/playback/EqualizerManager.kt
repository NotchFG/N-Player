package com.notch.nplayer.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Virtualizer
import com.notch.nplayer.data.settings.EqSettings
import com.notch.nplayer.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Estado observable de la pantalla de ecualizador. */
data class EqualizerUiState(
    /** Ecualizador DSP propio de 10 bandas — siempre disponible. */
    val available: Boolean = true,
    val enabled: Boolean = false,
    /** Ganancias actuales en dB (10 bandas, −15..+15). */
    val levelsDb: List<Float> = List(PeakingEqProcessor.BAND_COUNT) { 0f },
    val presetName: String = "Normal",
    val bassStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    /** BassBoost/Virtualizer del sistema (pueden faltar en algunos equipos). */
    val bassSupported: Boolean = false,
    val virtualizerSupported: Boolean = false,
) {
    val bandLabels: List<String> get() = PeakingEqProcessor.BAND_FREQUENCIES.map { hz ->
        if (hz >= 1000) "${hz / 1000}K" else "$hz"
    }
}

/**
 * Presets de ecualizador (patrón Lark Player: Personalizado + géneros).
 * Valores en dB sobre las 10 bandas 31 Hz … 16 kHz.
 */
enum class EqPreset(val label: String, val gains: FloatArray) {
    NORMAL("Normal", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    POP("Pop", floatArrayOf(-1.5f, -0.5f, 0f, 2f, 4f, 4f, 2f, 0f, -1f, -1.5f)),
    HIP_HOP("Hip-Hop", floatArrayOf(5f, 4f, 1f, 2f, -1f, -1f, 1f, 2f, 4f, 4.5f)),
    ROCK("Rock", floatArrayOf(4f, 3f, -1f, -3f, -1f, 2f, 4f, 5f, 5f, 5f)),
    VOZ("Voz", floatArrayOf(-4f, -4f, -2f, 2f, 5f, 5f, 4f, 2f, 0f, -2f)),
    GRAVES("Graves", floatArrayOf(8f, 7f, 5f, 2f, 0f, 0f, 0f, 0f, 0f, 0f)),
    AGUDOS("Agudos", floatArrayOf(0f, 0f, 0f, 0f, 0f, 1f, 3f, 5f, 7f, 8f)),
    JAZZ("Jazz", floatArrayOf(4f, 3f, 1f, 2f, -1f, -1f, 0f, 2f, 3f, 4f)),
    CLASICA("Clásica", floatArrayOf(5f, 4f, 3f, 2f, -1f, -1f, 0f, 2f, 4f, 5f)),
    ELECTRONICA("Electrónica", floatArrayOf(6f, 5f, 1f, 0f, -2f, 2f, 0f, 1f, 5f, 6f)),
}

/**
 * Gestor del ecualizador: combina el DSP propio de 10 bandas
 * ([PeakingEqProcessor], inyectado en el AudioSink de ExoPlayer) con los
 * efectos de sistema BassBoost/Virtualizer anclados al audioSessionId.
 *
 * Patrón Lark Player: 10 deslizadores verticales 31 Hz – 16 kHz ±15 dB,
 * presets por género, graves y virtualizador. Persiste todo en
 * [SettingsRepository] para que sobreviva a reinicios.
 */
@Singleton
class EqualizerManager @Inject constructor(
    private val settings: SettingsRepository,
    /** DSP de 10 bandas compartido con el RenderersFactory del servicio. */
    val processor: PeakingEqProcessor,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var attachedSessionId: Int? = null

    private val _uiState = MutableStateFlow(EqualizerUiState())
    val uiState: StateFlow<EqualizerUiState> = _uiState

    init {
        scope.launch {
            val saved = settings.readEqSettings()
            applyToProcessor(saved)
            _uiState.update {
                it.copy(
                    enabled = saved.enabled,
                    levelsDb = saved.bandLevels.take(PeakingEqProcessor.BAND_COUNT) +
                        List((PeakingEqProcessor.BAND_COUNT - saved.bandLevels.size).coerceAtLeast(0)) { 0f },
                    presetName = saved.presetName,
                    bassStrength = saved.bassStrength,
                    virtualizerStrength = saved.virtualizerStrength,
                )
            }
        }
    }

    private fun applyToProcessor(saved: EqSettings) {
        processor.setGains(
            FloatArray(PeakingEqProcessor.BAND_COUNT) { i -> saved.bandLevels.getOrElse(i) { 0f } },
        )
        processor.enabled = saved.enabled
        processor.onEnabledChanged()
    }

    /**
     * Adjunta BassBoost/Virtualizer al audioSessionId de ExoPlayer.
     * El EQ DSP ya está en la cadena de audio; aquí solo los efectos de sistema.
     */
    @Synchronized
    fun attach(audioSessionId: Int) {
        if (audioSessionId == attachedSessionId) return
        releaseEffects()
        attachedSessionId = audioSessionId
        val saved = _uiState.value

        val bass = try {
            BassBoost(0, audioSessionId).also {
                it.enabled = saved.bassStrength > 0
                if (it.strengthSupported) it.setStrength(saved.bassStrength.toShort())
            }
        } catch (_: Exception) {
            null
        }
        bassBoost = bass

        val virt = try {
            Virtualizer(0, audioSessionId).also {
                it.enabled = saved.virtualizerStrength > 0
                if (it.strengthSupported) it.setStrength(saved.virtualizerStrength.toShort())
            }
        } catch (_: Exception) {
            null
        }
        virtualizer = virt

        _uiState.update {
            it.copy(
                available = true,
                bassSupported = bass?.strengthSupported == true,
                virtualizerSupported = virt?.strengthSupported == true,
            )
        }
    }

    /** Activa/desactiva el ecualizador. */
    fun setEnabled(enabled: Boolean) {
        _uiState.update { it.copy(enabled = enabled) }
        processor.enabled = enabled
        processor.onEnabledChanged()
        persist()
    }

    /** Fija la ganancia de una banda (dB). Marca el preset como Personalizado. */
    fun setBandLevel(index: Int, levelDb: Float) {
        val state = _uiState.value
        if (index !in state.levelsDb.indices) return
        val newLevels = state.levelsDb.toMutableList()
        newLevels[index] = levelDb.coerceIn(PeakingEqProcessor.MIN_GAIN_DB, PeakingEqProcessor.MAX_GAIN_DB)
        _uiState.update { it.copy(levelsDb = newLevels, presetName = "Personalizado", enabled = true) }
        processor.setGain(index, newLevels[index])
        processor.enabled = true
        persist()
    }

    /** Aplica un preset completo. */
    fun applyPreset(preset: EqPreset) {
        val gains = preset.gains
        _uiState.update {
            it.copy(
                levelsDb = gains.toList(),
                presetName = preset.label,
                enabled = true,
            )
        }
        processor.setGains(gains)
        processor.enabled = true
        processor.onEnabledChanged()
        persist()
    }

    /** Fuerza de graves (0–1000, rango del sistema BassBoost). */
    fun setBassStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _uiState.update { it.copy(bassStrength = clamped) }
        bassBoost?.let {
            try {
                if (it.strengthSupported) it.setStrength(clamped.toShort())
                it.enabled = clamped > 0
            } catch (_: Exception) {
            }
        }
        persist()
    }

    /** Fuerza del virtualizador (0–1000). */
    fun setVirtualizerStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _uiState.update { it.copy(virtualizerStrength = clamped) }
        virtualizer?.let {
            try {
                if (it.strengthSupported) it.setStrength(clamped.toShort())
                it.enabled = clamped > 0
            } catch (_: Exception) {
            }
        }
        persist()
    }

    /** Restablece todas las bandas a 0 dB (preset Normal). */
    fun reset() {
        applyPreset(EqPreset.NORMAL)
    }

    private fun persist() {
        val s = _uiState.value
        scope.launch {
            settings.saveEqSettings(
                EqSettings(
                    enabled = s.enabled,
                    bandLevels = s.levelsDb,
                    presetName = s.presetName,
                    bassStrength = s.bassStrength,
                    virtualizerStrength = s.virtualizerStrength,
                ),
            )
        }
    }

    @Synchronized
    private fun releaseEffects() {
        try {
            bassBoost?.release()
        } catch (_: Exception) {
        }
        try {
            virtualizer?.release()
        } catch (_: Exception) {
        }
        bassBoost = null
        virtualizer = null
        attachedSessionId = null
    }

    @Synchronized
    fun release() {
        releaseEffects()
    }
}
