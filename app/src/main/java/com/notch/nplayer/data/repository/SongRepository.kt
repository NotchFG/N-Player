package com.notch.nplayer.data.repository

import android.content.Context
import android.net.Uri
import com.notch.nplayer.data.local.FolderDao
import com.notch.nplayer.data.local.FolderWithCount
import com.notch.nplayer.data.local.HiddenFolderEntity
import com.notch.nplayer.data.local.PlaylistDao
import com.notch.nplayer.data.local.PlaylistEntity
import com.notch.nplayer.data.local.PlaylistSongCrossRef
import com.notch.nplayer.data.local.SongDao
import com.notch.nplayer.data.local.SongEntity
import com.notch.nplayer.data.metadata.Id3Parser
import com.notch.nplayer.data.scanner.MediaStoreScanner
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Estado del escaneo de biblioteca. */
sealed interface ScanState {
    data object Idle : ScanState
    data class Scanning(val progress: Float) : ScanState
    data class Done(val songCount: Int) : ScanState
    data class Error(val message: String) : ScanState
}

/**
 * Repositorio central de canciones:
 * 1. Escanea MediaStore (rápido) y lo fusiona con Room preservando favoritos/historial/ocultos.
 * 2. Enriquece en segundo plano con tags avanzados (ID3v1/v2.3/v2.4 + APE + letras).
 * 3. Expone la biblioteca visible, los ocultos y las carpetas.
 */
@Singleton
class SongRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanner: MediaStoreScanner,
    private val songDao: SongDao,
    private val folderDao: FolderDao,
    private val playlistDao: PlaylistDao,
) {
    companion object {
        /** Lista especial donde caen automáticamente las canciones marcadas con ❤. */
        const val FAVORITES_PLAYLIST = "Me gusta"
    }

    private val _scanState = MutableStateFlow<ScanState>(ScanState.Idle)
    val scanState: StateFlow<ScanState> = _scanState

    /** Todo lo visible (música + audios) — usado por búsqueda y carpetas. */
    val allSongs: Flow<List<SongEntity>> = songDao.observeAll()

    /** Solo música — listas principales de Inicio/Biblioteca. */
    val musicSongs: Flow<List<SongEntity>> = songDao.observeMusic()
    val recentlyAdded: Flow<List<SongEntity>> = songDao.observeRecentlyAdded()
    val mostPlayed: Flow<List<SongEntity>> = songDao.observeMostPlayed()
    val favorites: Flow<List<SongEntity>> = songDao.observeFavorites()
    val songCount: Flow<Int> = songDao.observeCount()
    val hiddenSongs: Flow<List<SongEntity>> = songDao.observeHidden()

    /** Audios omitidos de la biblioteca (clips cortos, notas, descargas). */
    val omittedSongs: Flow<List<SongEntity>> = songDao.observeOmitted()
    val folders: Flow<List<FolderWithCount>> = songDao.observeFolders()
    val hiddenFolders: Flow<List<HiddenFolderEntity>> = folderDao.observeHiddenFolders()

    fun search(query: String): Flow<List<SongEntity>> = songDao.search(query)

    fun songsForPlaylist(playlistId: Long): Flow<List<SongEntity>> =
        songDao.observeSongsForPlaylist(playlistId)

    suspend fun getById(id: Long): SongEntity? = songDao.getById(id)

    suspend fun getMany(ids: List<Long>): List<SongEntity> =
        if (ids.isEmpty()) emptyList() else songDao.getByIds(ids)

    /**
     * Marca/desmarca favorito y mantiene sincronizada la lista «Me gusta»:
     * al dar ❤ la canción entra en la lista, al quitarlo sale de ella.
     */
    suspend fun toggleFavorite(id: Long) {
        val song = songDao.getById(id) ?: return
        val favorite = !song.isFavorite
        songDao.setFavorite(id, favorite)

        val playlist = ensureFavoritesPlaylist()
        if (favorite) {
            playlistDao.addSongIfAbsent(
                playlistId = playlist.id,
                songId = id,
                position = playlistDao.lastPosition(playlist.id) + 1,
            )
        } else {
            playlistDao.removeSong(playlist.id, id)
        }
    }

    /** Devuelve la lista «Me gusta», creándola la primera vez. */
    private suspend fun ensureFavoritesPlaylist(): PlaylistEntity =
        playlistDao.findByName(FAVORITES_PLAYLIST) ?: run {
            val id = playlistDao.createPlaylist(PlaylistEntity(name = FAVORITES_PLAYLIST))
            PlaylistEntity(id = id, name = FAVORITES_PLAYLIST)
        }

    suspend fun recordPlay(id: Long) = songDao.recordPlay(id)

    // ── Ocultar / mostrar ────────────────────────────────────────────
    suspend fun setSongHidden(id: Long, hidden: Boolean) = songDao.setHidden(id, hidden)

    /** Incluye o vuelve a omitir un audio en la biblioteca principal. */
    suspend fun setSongIncluded(id: Long, included: Boolean) =
        songDao.setUserIncluded(id, included)

    suspend fun hideFolder(folderPath: String, folderName: String) =
        folderDao.hide(HiddenFolderEntity(folderPath = folderPath, folderName = folderName))

    suspend fun unhideFolder(folderPath: String) = folderDao.unhide(folderPath)

    // ── Borrado del archivo ──────────────────────────────────────────
    /**
     * Borra el archivo real de MediaStore y luego su fila en Room.
     * Puede lanzar [SecurityException] en Android 11+ si el sistema exige
     * confirmación del usuario (se gestiona con MediaStore.createDeleteRequest en la UI).
     */
    suspend fun deleteSong(song: SongEntity): Boolean = withContext(Dispatchers.IO) {
        if (song.isDownloaded && song.path.isNotBlank()) {
            // Descarga de en línea: el archivo vive en el almacenamiento de la app.
            runCatching { File(song.path).delete() }
        } else {
            try {
                context.contentResolver.delete(Uri.parse(song.uri), null, null)
            } catch (_: Exception) {
                // Puede fallar si el sistema ya borró el archivo tras confirmar el usuario.
            }
        }
        songDao.deleteById(song.id)
        true
    }

    /** Escaneo completo de la biblioteca (seguro de llamar varias veces). */
    suspend fun refresh() = withContext(Dispatchers.IO) {
        if (_scanState.value is ScanState.Scanning) return@withContext
        _scanState.value = ScanState.Scanning(0f)
        try {
            val scanned = scanner.query()

            // Preservar estado del usuario (favoritos, contadores, ocultos, enriquecimiento)
            val existing = songDao.getAllOnce().associateBy { it.id }
            val merged = scanned.map { song ->
                existing[song.id]?.let { prev ->
                    song.copy(
                        isFavorite = prev.isFavorite,
                        playCount = prev.playCount,
                        lastPlayedAt = prev.lastPlayedAt,
                        isHidden = prev.isHidden,
                        userIncluded = prev.userIncluded,
                        enriched = prev.enriched,
                        track = prev.track ?: song.track,
                        trackTotal = prev.trackTotal ?: song.trackTotal,
                        disc = prev.disc,
                        year = prev.year,
                        genre = prev.genre,
                        composer = prev.composer,
                        bitrateKbps = prev.bitrateKbps,
                        sampleRateHz = prev.sampleRateHz,
                        hasLyrics = prev.hasLyrics,
                    )
                } ?: song
            }
            songDao.upsertAll(merged)
            songDao.deleteStale(merged.map { it.id })
            syncFavoritesPlaylist(merged)

            _scanState.value = ScanState.Scanning(0.15f)
            enrichPending(merged)

            _scanState.value = ScanState.Done(merged.size)
        } catch (e: Exception) {
            _scanState.value = ScanState.Error(e.message ?: "Error desconocido")
        }
    }

    /** Vuelca en «Me gusta» los favoritos que ya existían antes de la lista automática. */
    private suspend fun syncFavoritesPlaylist(songs: List<SongEntity>) {
        val favorites = songs.filter { it.isFavorite }
        if (favorites.isEmpty()) return
        val playlist = ensureFavoritesPlaylist()
        val inPlaylist = playlistDao.getSongIds(playlist.id).toSet()
        var position = playlistDao.lastPosition(playlist.id)
        favorites.filter { it.id !in inPlaylist }.forEach { song ->
            playlistDao.addSongIfAbsent(playlist.id, song.id, ++position)
        }
    }

    /** Lee tags avanzados (ID3/APE) de los archivos aún no procesados. */
    private suspend fun enrichPending(songs: List<SongEntity>) {
        val pending = songs.filter { !it.enriched }
        if (pending.isEmpty()) return

        pending.forEachIndexed { index, song ->
            try {
                if (song.path.isNotBlank() && File(song.path).exists()) {
                    val tags = Id3Parser.parse(song.path)
                    songDao.applyEnrichment(
                        id = song.id,
                        track = tags.track ?: song.track,
                        trackTotal = tags.trackTotal ?: song.trackTotal,
                        disc = tags.disc,
                        year = tags.year,
                        genre = tags.genre,
                        composer = tags.composer,
                        bitrateKbps = tags.bitrateKbps,
                        sampleRateHz = tags.sampleRateHz,
                        hasLyrics = tags.hasLyrics,
                    )
                } else {
                    // Sin acceso al archivo: marcar como procesado para no reintentar
                    songDao.applyEnrichment(
                        id = song.id,
                        track = null, trackTotal = null, disc = null,
                        year = null, genre = null, composer = null,
                        bitrateKbps = null, sampleRateHz = null, hasLyrics = false,
                    )
                }
            } catch (_: Exception) {
                // ignora archivos corruptos
            }
            val progress = 0.15f + 0.85f * (index + 1) / pending.size
            _scanState.value = ScanState.Scanning(progress)
        }
    }

    /** URI de carátula para una canción (content:// sin necesidad de permiso extra). */
    fun albumArtUri(song: SongEntity): String =
        "content://media/external/audio/media/${song.id}/albumart"
}
