package com.notch.nplayer.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notch.nplayer.data.local.FolderWithCount
import com.notch.nplayer.data.local.HiddenFolderEntity
import com.notch.nplayer.data.local.PlaylistDao
import com.notch.nplayer.data.local.PlaylistEntity
import com.notch.nplayer.data.local.PlaylistWithCount
import com.notch.nplayer.data.local.SongEntity
import com.notch.nplayer.data.repository.ScanState
import com.notch.nplayer.data.repository.SongRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: SongRepository,
    private val playlistDao: PlaylistDao,
) : ViewModel() {

    /** Solo música (Inicio, álbumes, artistas, favoritos). */
    val songs: StateFlow<List<SongEntity>> = repository.musicSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Todo el audio visible, incluidos notas de voz y audios de WhatsApp. */
    val allSongs: StateFlow<List<SongEntity>> = repository.allSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAdded: StateFlow<List<SongEntity>> = repository.recentlyAdded
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mostPlayed: StateFlow<List<SongEntity>> = repository.mostPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<SongEntity>> = repository.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hiddenSongs: StateFlow<List<SongEntity>> = repository.hiddenSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Audios omitidos por defecto, con opción de mostrarlos. */
    val omittedSongs: StateFlow<List<SongEntity>> = repository.omittedSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderWithCount>> = repository.folders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hiddenFolders: StateFlow<List<HiddenFolderEntity>> = repository.hiddenFolders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistWithCount>> = playlistDao.observePlaylistsWithCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scanState: StateFlow<ScanState> = repository.scanState

    // ── Búsqueda local ──
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    val searchResults: StateFlow<List<SongEntity>> = _query
        .flatMapLatest { q ->
            if (q.isBlank()) flowOf(emptyList()) else repository.search(q.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun songsForPlaylist(playlistId: Long): Flow<List<SongEntity>> =
        repository.songsForPlaylist(playlistId)

    // ── Acciones ──
    fun refresh() {
        viewModelScope.launch { repository.refresh() }
    }

    fun toggleFavorite(id: Long) {
        viewModelScope.launch { repository.toggleFavorite(id) }
    }

    fun setSongHidden(id: Long, hidden: Boolean) {
        viewModelScope.launch { repository.setSongHidden(id, hidden) }
    }

    fun setSongIncluded(id: Long, included: Boolean) {
        viewModelScope.launch { repository.setSongIncluded(id, included) }
    }

    fun hideFolder(folderPath: String, folderName: String) {
        viewModelScope.launch { repository.hideFolder(folderPath, folderName) }
    }

    fun unhideFolder(folderPath: String) {
        viewModelScope.launch { repository.unhideFolder(folderPath) }
    }

    fun deleteSong(song: SongEntity, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch { onResult(repository.deleteSong(song)) }
    }

    fun createPlaylist(name: String, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = playlistDao.createPlaylist(PlaylistEntity(name = name))
            onCreated(id)
        }
    }

    fun addToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            val current = playlistDao.getSongIds(playlistId)
            if (songId !in current) {
                playlistDao.addSong(
                    com.notch.nplayer.data.local.PlaylistSongCrossRef(
                        playlistId, songId, current.size,
                    ),
                )
            }
        }
    }

    fun removeFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch { playlistDao.removeSong(playlistId, songId) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { playlistDao.deletePlaylist(id) }
    }
}
