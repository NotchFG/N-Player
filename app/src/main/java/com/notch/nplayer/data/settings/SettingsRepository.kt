package com.notch.nplayer.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "nplayer_settings")

/** Estado persistido del ecualizador. */
data class EqSettings(
    val enabled: Boolean = false,
    /** Niveles en dB por banda (10 valores). */
    val bandLevels: List<Float> = List(10) { 0f },
    val presetName: String = "Normal",
    val bassStrength: Int = 0,
    val virtualizerStrength: Int = 0,
)

/** Preferencias de la app: tema, imagen de fondo y ecualizador. */
@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val store get() = context.settingsStore

    // ── Tema: system | dark | light ──
    val themeMode: Flow<String> = store.data.map { it[KEY_THEME] ?: "system" }

    suspend fun setThemeMode(mode: String) {
        store.edit { it[KEY_THEME] = mode }
    }

    // ── Imagen de fondo personalizada (URI copiada al almacenamiento interno) ──
    val backgroundImage: Flow<String?> = store.data.map { it[KEY_BG_IMAGE] }

    suspend fun setBackgroundImage(uri: String?) {
        store.edit { prefs ->
            if (uri == null) prefs.remove(KEY_BG_IMAGE) else prefs[KEY_BG_IMAGE] = uri
        }
    }

    // ── Opacidad del scrim sobre la imagen de fondo (0..1; -1 = automático) ──
    val backgroundScrim: Flow<Float> = store.data.map { it[KEY_BG_SCRIM] ?: -1f }

    suspend fun setBackgroundScrim(value: Float) {
        // -1f = automático por tema.
        store.edit { it[KEY_BG_SCRIM] = value.coerceIn(-1f, 1f) }
    }

    // ── Velocidad de reproducción (0.5..2.0) ──
    val playbackSpeed: Flow<Float> = store.data.map { it[KEY_PLAYBACK_SPEED] ?: 1f }

    suspend fun setPlaybackSpeed(value: Float) {
        store.edit { it[KEY_PLAYBACK_SPEED] = value.coerceIn(0.5f, 2f) }
    }

    // ── Temporizador de sueño: minutos (0 = apagado) ──
    val sleepTimerMinutes: Flow<Int> = store.data.map { it[KEY_SLEEP_TIMER] ?: 0 }

    suspend fun setSleepTimerMinutes(value: Int) {
        store.edit { it[KEY_SLEEP_TIMER] = value.coerceAtLeast(0) }
    }

    // ── Ecualizador ──
    suspend fun readEqSettings(): EqSettings {
        val prefs = store.data.first()
        val csv = prefs[KEY_EQ_BANDS]
        val bands = csv?.split(",")?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 10 } ?: List(10) { 0f }
        return EqSettings(
            enabled = prefs[KEY_EQ_ENABLED] ?: false,
            bandLevels = bands,
            presetName = prefs[KEY_EQ_PRESET] ?: "Normal",
            bassStrength = prefs[KEY_EQ_BASS] ?: 0,
            virtualizerStrength = prefs[KEY_EQ_VIRT] ?: 0,
        )
    }

    suspend fun saveEqSettings(state: EqSettings) {
        store.edit { prefs ->
            prefs[KEY_EQ_ENABLED] = state.enabled
            prefs[KEY_EQ_BANDS] = state.bandLevels.joinToString(",")
            prefs[KEY_EQ_PRESET] = state.presetName
            prefs[KEY_EQ_BASS] = state.bassStrength
            prefs[KEY_EQ_VIRT] = state.virtualizerStrength
        }
    }

    companion object {
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_BG_IMAGE = stringPreferencesKey("background_image")
        private val KEY_BG_SCRIM = floatPreferencesKey("background_scrim")
        private val KEY_EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        private val KEY_EQ_BANDS = stringPreferencesKey("eq_band_levels")
        private val KEY_EQ_PRESET = stringPreferencesKey("eq_preset")
        private val KEY_EQ_BASS = intPreferencesKey("eq_bass_strength")
        private val KEY_EQ_VIRT = intPreferencesKey("eq_virtualizer_strength")
        private val KEY_PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        private val KEY_SLEEP_TIMER = intPreferencesKey("sleep_timer_minutes")
    }
}
