package com.notch.nplayer.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notch.nplayer.data.settings.SettingsRepository
import com.notch.nplayer.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * Ajustes reales: modo de tema (system/dark/light) e imagen de fondo
 * personalizada (se copia al almacenamiento interno para sobrevivir a
 * revocaciones de permisos).
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val player: PlayerController,
) : ViewModel() {

    /** "system" | "dark" | "light" */
    val themeMode: StateFlow<String> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "system")

    /** Ruta absoluta de la imagen de fondo copiada (null = sin imagen). */
    val backgroundImage: StateFlow<String?> = settings.backgroundImage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Opacidad del scrim sobre la imagen (0..1; -1 = automático por tema). */
    val backgroundScrim: StateFlow<Float> = settings.backgroundScrim
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), -1f)

    fun setBackgroundScrim(value: Float) {
        viewModelScope.launch { settings.setBackgroundScrim(value) }
    }

    /** Velocidad de reproducción (0.5..2.0). */
    val playbackSpeed: StateFlow<Float> = player.playbackSpeed

    fun setPlaybackSpeed(value: Float) {
        player.setPlaybackSpeed(value)
    }

    /** Temporizador de sueño: minutos (0 = apagado). */
    val sleepTimerMinutes: StateFlow<Int> = player.sleepTimerMinutes
    val sleepTimerRemainingMs: StateFlow<Long> = player.sleepTimerRemainingMs

    fun setSleepTimer(minutes: Int) {
        player.setSleepTimer(minutes)
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    /** Cicla Sistema → Oscuro → Claro (para la fila de ajustes). */
    fun cycleThemeMode() {
        val next = when (themeMode.value) {
            "system" -> "dark"
            "dark" -> "light"
            else -> "system"
        }
        setThemeMode(next)
    }

    /**
     * Copia la imagen elegida por el usuario a filesDir/background_bg.jpg
     * y guarda la ruta en DataStore.
     */
    fun pickBackgroundImage(uri: Uri) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val file = File(context.filesDir, "background_bg.jpg")
                        file.outputStream().use { output -> input.copyTo(output) }
                        file.absolutePath
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (saved != null) settings.setBackgroundImage(saved)
        }
    }

    /** Quita la imagen de fondo. */
    fun clearBackgroundImage() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                File(context.filesDir, "background_bg.jpg").delete()
            }
            settings.setBackgroundImage(null)
        }
    }
}
