package com.notch.nplayer.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notch.nplayer.data.local.SongEntity
import com.notch.nplayer.data.repository.LyricsRepository
import com.notch.nplayer.playback.KaraokeManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class KaraokeViewModel @Inject constructor(
    val manager: KaraokeManager,
    private val lyricsRepo: LyricsRepository,
) : ViewModel() {
    val mode: StateFlow<Int> = manager.mode
    fun setMode(mode: Int) = manager.setMode(mode)

    val vocalGain: StateFlow<Float> = manager.vocalFlow
    val drumsGain: StateFlow<Float> = manager.drumsFlow
    val bassGain: StateFlow<Float> = manager.bassFlow
    val guitarGain: StateFlow<Float> = manager.guitarFlow
    val othersGain: StateFlow<Float> = manager.othersFlow
    val instrumentalGain: StateFlow<Float> = manager.instrumentalFlow

    fun setVocalGain(v: Float) { manager.vocalGain = v }
    fun setDrumsGain(v: Float) { manager.drumsGain = v }
    fun setBassGain(v: Float) { manager.bassGain = v }
    fun setGuitarGain(v: Float) { manager.guitarGain = v }
    fun setOthersGain(v: Float) { manager.othersGain = v }
    fun setInstrumentalGain(v: Float) { manager.instrumentalGain = v }

    private val _lyrics = kotlinx.coroutines.flow.MutableStateFlow<Pair<String?, String?>>(null to null)
    val lyrics: StateFlow<Pair<String?, String?>> = _lyrics

    private val _fetchingAll = kotlinx.coroutines.flow.MutableStateFlow(false)
    val fetchingAll: StateFlow<Boolean> = _fetchingAll
    private val _fetchAllProgress = kotlinx.coroutines.flow.MutableStateFlow(0f)
    val fetchAllProgress: StateFlow<Float> = _fetchAllProgress
    private val _fetchAllCount = kotlinx.coroutines.flow.MutableStateFlow(0)
    val fetchAllCount: StateFlow<Int> = _fetchAllCount

    fun loadLyrics(song: SongEntity) {
        viewModelScope.launch {
            val cachedSynced = lyricsRepo.cachedSynced(song.id)
            val cachedPlain = lyricsRepo.cachedPlain(song.id)
            if (cachedSynced != null || cachedPlain != null) {
                _lyrics.value = cachedSynced to cachedPlain
            } else {
                _lyrics.value = lyricsRepo.fetch(song)
            }
        }
    }

    fun fetchAll(songs: List<SongEntity>) {
        viewModelScope.launch {
            _fetchingAll.value = true
            _fetchAllProgress.value = 0f
            val count = lyricsRepo.fetchAll(songs) { p, _ ->
                _fetchAllProgress.value = p
            }
            _fetchAllCount.value = count
            _fetchingAll.value = false
        }
    }
}