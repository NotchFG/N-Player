package com.notch.nplayer.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.notch.nplayer.data.local.SongEntity
import com.notch.nplayer.data.online.artworkUri
import com.notch.nplayer.data.repository.SongRepository
import com.notch.nplayer.data.settings.SettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.first
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** Estado de la UI de reproducción (mini player + pantalla Reproduciendo ahora). */
data class PlaybackUiState(
    val currentSong: SongEntity? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val isShuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val isReady: Boolean = false,
    /** Cola completa (todas las canciones cargadas en el reproductor). */
    val queue: List<SongEntity> = emptyList(),
    /** Índice actual dentro de la cola. */
    val currentIndex: Int = 0,
)

/**
 * Puente entre la UI Compose y el [PlaybackService] (Media3 MediaController).
 * Singleton: una sola conexión al servicio de reproducción.
 */
@Singleton
class PlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val songRepository: SongRepository,
    private val settings: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _controller = MutableStateFlow<MediaController?>(null)
    val controller: StateFlow<MediaController?> = _controller

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState

    private var tickerStarted = false

    // ── Velocidad de reproducción ──
    private val _playbackSpeed = MutableStateFlow(1f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed

    // ── Temporizador de sueño ──
    private val _sleepTimerMinutes = MutableStateFlow(0)
    val sleepTimerMinutes: StateFlow<Int> = _sleepTimerMinutes
    private val _sleepTimerRemainingMs = MutableStateFlow(0L)
    val sleepTimerRemainingMs: StateFlow<Long> = _sleepTimerRemainingMs
    private var sleepJob: Job? = null

    init {
        scope.launch {
            _playbackSpeed.value = settings.playbackSpeed.first()
            _sleepTimerMinutes.value = settings.sleepTimerMinutes.first()
        }
        connect()
    }

    private fun connect() {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            try {
                val mc = future.get()
                _controller.value = mc
                mc.addListener(playerListener)
                mc.setPlaybackSpeed(_playbackSpeed.value)
                startTicker()
                syncFromPlayer(mc)
            } catch (_: Exception) {
                // Servicio aún no disponible: se reintentará al primer uso
            }
        }, context.mainExecutor)
    }

    /** Reconecta si la conexión se perdió (p. ej. tras matar el proceso del servicio). */
    fun ensureConnected() {
        if (_controller.value == null) connect()
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncCurrentSong()
        }

        override fun onEvents(player: Player, events: Player.Events) {
            syncFromPlayer(player)
        }
    }

    private fun syncFromPlayer(player: Player) {
        val mediaId = player.currentMediaItem?.mediaId
        _uiState.update { state ->
            val index = if (mediaId != null) {
                state.queue.indexOfFirst { it.id.toString() == mediaId }
            } else -1
            state.copy(
                isPlaying = player.isPlaying,
                durationMs = player.duration.coerceAtLeast(0L),
                hasPrevious = player.hasPreviousMediaItem(),
                hasNext = player.hasNextMediaItem(),
                isShuffle = player.shuffleModeEnabled,
                repeatMode = player.repeatMode,
                isReady = _controller.value != null,
                currentIndex = index.coerceAtLeast(0),
            )
        }
        syncCurrentSong()
    }

    /** Salta a una posición de la cola. */
    fun seekToQueueIndex(index: Int) {
        val mc = _controller.value ?: return
        if (index in 0 until _uiState.value.queue.size) {
            mc.seekToDefaultPosition(index)
            mc.play()
        }
    }

    private fun syncCurrentSong() {
        val mc = _controller.value ?: return
        val mediaId = mc.currentMediaItem?.mediaId ?: return
        val id = mediaId.toLongOrNull() ?: return
        scope.launch {
            val song = songRepository.getById(id)
            _uiState.update { it.copy(currentSong = song) }
        }
    }

    /** Actualiza posición/duración periódicamente mientras hay reproducción. */
    private fun startTicker() {
        if (tickerStarted) return
        tickerStarted = true
        scope.launch {
            while (true) {
                val mc = _controller.value
                if (mc != null) {
                    _uiState.update {
                        it.copy(
                            positionMs = mc.currentPosition.coerceAtLeast(0L),
                            durationMs = mc.duration.coerceAtLeast(0L),
                            isPlaying = mc.isPlaying,
                        )
                    }
                }
                delay(250)
            }
        }
    }

    // ── Controles públicos ────────────────────────────────────────────

    /** Reproduce una lista de canciones desde el índice indicado. */
    fun playSongs(songs: List<SongEntity>, startIndex: Int = 0) {
        val mc = _controller.value ?: run { ensureConnected(); return }
        if (songs.isEmpty()) return
        val items = songs.map { toMediaItem(it) }
        _uiState.update { it.copy(queue = songs) }
        mc.setMediaItems(items, startIndex.coerceIn(0, songs.size - 1), 0L)
        mc.prepare()
        mc.play()
        syncCurrentSong()
        syncFromPlayer(mc)
    }

    fun togglePlayPause() {
        val mc = _controller.value ?: return
        if (mc.isPlaying) mc.pause() else mc.play()
    }

    fun next() { _controller.value?.seekToNextMediaItem() }
    fun previous() {
        val mc = _controller.value ?: return
        if (mc.currentPosition > 3000) mc.seekTo(0) else mc.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) {
        _controller.value?.seekTo(positionMs)
        _uiState.update { it.copy(positionMs = positionMs) }
    }

    fun setShuffle(enabled: Boolean) { _controller.value?.shuffleModeEnabled = enabled }

    /** Alterna entre off → all → one. */
    fun cycleRepeatMode() {
        val mc = _controller.value ?: return
        mc.repeatMode = when (mc.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        syncFromPlayer(mc)
    }

    fun playPauseSong(song: SongEntity) {
        val mc = _controller.value ?: return
        if (_uiState.value.currentSong?.id == song.id) {
            togglePlayPause()
        } else {
            playSongs(listOf(song), 0)
        }
    }

    fun playSongListFrom(songs: List<SongEntity>, song: SongEntity) {
        val index = songs.indexOfFirst { it.id == song.id }
        playSongs(songs, if (index >= 0) index else 0)
    }

    // ── Velocidad de reproducción ──
    fun setPlaybackSpeed(speed: Float) {
        val v = speed.coerceIn(0.5f, 2f)
        _playbackSpeed.value = v
        _controller.value?.setPlaybackSpeed(v)
        scope.launch { settings.setPlaybackSpeed(v) }
    }

    // ── Temporizador de sueño ──
    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        val m = minutes.coerceAtLeast(0)
        _sleepTimerMinutes.value = m
        scope.launch { settings.setSleepTimerMinutes(m) }
        if (m <= 0) {
            _sleepTimerRemainingMs.value = 0L
            return
        }
        val totalMs = m * 60_000L
        _sleepTimerRemainingMs.value = totalMs
        sleepJob = scope.launch {
            val start = System.currentTimeMillis()
            while (isActive) {
                val remaining = (totalMs - (System.currentTimeMillis() - start)).coerceAtLeast(0L)
                _sleepTimerRemainingMs.value = remaining
                if (remaining <= 0L) break
                delay(1000)
            }
            if (_sleepTimerRemainingMs.value <= 0L) {
                _controller.value?.pause()
                _sleepTimerMinutes.value = 0
                _sleepTimerRemainingMs.value = 0L
                scope.launch { settings.setSleepTimerMinutes(0) }
            }
        }
    }

    private fun toMediaItem(song: SongEntity): MediaItem {
        // Carátula del servicio para pistas en línea; la del archivo para las locales.
        val artwork = Uri.parse(song.artworkUri())
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setArtworkUri(artwork)
            .build()
        return MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.uri)
            .setMediaMetadata(metadata)
            .build()
    }
}
