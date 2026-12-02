package com.notch.nplayer.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notch.nplayer.data.local.SongEntity
import com.notch.nplayer.data.online.OnlineRepository
import com.notch.nplayer.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Estado de la pestaña «En línea»: búsqueda, radio y descargas. */
data class OnlineUiState(
    val query: String = "",
    val results: List<SongEntity> = emptyList(),
    val isLoading: Boolean = false,
    val radioLoading: Boolean = false,
    val downloading: Set<Long> = emptySet(),
    val error: String? = null,
    val message: String? = null,
    val jamendoConfigured: Boolean = false,
)

/**
 * Busca música en línea (Audius y Jamendo) y arma la radio de pistas parecidas
 * a la canción en reproducción.
 */
@HiltViewModel
class OnlineViewModel @Inject constructor(
    private val repository: OnlineRepository,
    private val player: PlayerController,
) : ViewModel() {

    private val _state = MutableStateFlow(
        OnlineUiState(jamendoConfigured = repository.jamendoConfigured),
    )
    val state: StateFlow<OnlineUiState> = _state.asStateFlow()

    private var searchJob: Job? = null

    /** Escribe en el campo de búsqueda y lanza la consulta con un pequeño retardo. */
    fun onQueryChange(text: String) {
        _state.update { it.copy(query = text) }
        searchJob?.cancel()
        if (text.trim().length < 2) {
            _state.update { it.copy(results = emptyList(), isLoading = false, error = null) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(450)
            runSearch(text)
        }
    }

    /** Búsqueda inmediata (tecla del teclado, atajos o apertura con consulta). */
    fun submitSearch(query: String = _state.value.query) {
        searchJob?.cancel()
        _state.update { it.copy(query = query) }
        viewModelScope.launch { runSearch(query) }
    }

    private suspend fun runSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        _state.update { it.copy(isLoading = true, error = null) }
        try {
            val results = repository.search(trimmed)
            _state.update {
                it.copy(
                    results = results,
                    isLoading = false,
                    error = if (results.isEmpty()) {
                        "Sin resultados para «$trimmed» en las fuentes de en línea."
                    } else {
                        null
                    },
                )
            }
        } catch (e: Exception) {
            _state.update {
                it.copy(isLoading = false, error = e.message ?: "No se pudo conectar")
            }
        }
    }

    /** Reproduce un resultado con el resto de la lista como cola. */
    fun play(song: SongEntity) {
        val list = _state.value.results
        val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        if (list.isEmpty()) player.playSongs(listOf(song)) else player.playSongs(list, index)
    }

    /**
     * Modo radio: la cola pasa a ser una selección de pistas parecidas a la
     * canción en reproducción (o a la primera del resultado actual).
     */
    fun startRadio(seed: SongEntity? = player.uiState.value.currentSong) {
        val target = seed ?: _state.value.results.firstOrNull() ?: return
        viewModelScope.launch {
            _state.update { it.copy(radioLoading = true, message = null) }
            try {
                val tracks = repository.radio(target)
                if (tracks.isEmpty()) {
                    _state.update {
                        it.copy(
                            radioLoading = false,
                            message = "No encontramos pistas parecidas a «${target.title}».",
                        )
                    }
                } else {
                    player.playSongs(tracks, 0)
                    _state.update {
                        it.copy(
                            radioLoading = false,
                            message = "Radio de «${target.title}»: ${tracks.size} pistas.",
                        )
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(radioLoading = false, message = e.message ?: "Radio no disponible")
                }
            }
        }
    }

    /** Descarga una pista para escucharla sin conexión y la añade a la biblioteca. */
    fun download(song: SongEntity) {
        if (song.id in _state.value.downloading) return
        viewModelScope.launch {
            _state.update { it.copy(downloading = it.downloading + song.id) }
            val saved = runCatching { repository.download(song) }.getOrNull()
            _state.update { current ->
                current.copy(
                    downloading = current.downloading - song.id,
                    message = if (saved != null) {
                        "«${song.title}» se añadió a tu biblioteca."
                    } else {
                        "No se pudo descargar «${song.title}»."
                    },
                )
            }
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null) }
}
