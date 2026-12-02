package com.notch.nplayer.ui.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow
import com.notch.nplayer.data.local.SongEntity
import com.notch.nplayer.playback.PlaybackUiState
import com.notch.nplayer.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Expone el estado y controles de reproducción a la UI. */
@HiltViewModel
class PlayerViewModel @Inject constructor(
    val controller: PlayerController,
) : ViewModel() {

    val state: StateFlow<PlaybackUiState> = controller.uiState

    val playbackSpeed: StateFlow<Float> = controller.playbackSpeed

    fun setPlaybackSpeed(speed: Float) = controller.setPlaybackSpeed(speed)

    fun playSongs(songs: List<SongEntity>, startIndex: Int = 0) =
        controller.playSongs(songs, startIndex)

    fun playSongListFrom(songs: List<SongEntity>, song: SongEntity) =
        controller.playSongListFrom(songs, song)

    fun playPauseSong(song: SongEntity) = controller.playPauseSong(song)

    fun togglePlayPause() = controller.togglePlayPause()
    fun next() = controller.next()
    fun previous() = controller.previous()
    fun seekTo(positionMs: Long) = controller.seekTo(positionMs)
    fun setShuffle(enabled: Boolean) = controller.setShuffle(enabled)
    fun cycleRepeatMode() = controller.cycleRepeatMode()
}
