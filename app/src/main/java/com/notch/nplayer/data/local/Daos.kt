package com.notch.nplayer.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Condición SQL común: pista visible (no oculta y sin carpeta oculta). */
private const val VISIBLE = "s.isHidden = 0 AND s.folderPath NOT IN (SELECT folderPath FROM hidden_folders)"

/** Canción: clasificada como música o incluida manualmente por el usuario. */
private const val MUSIC = "(s.isMusic = 1 OR s.userIncluded = 1)"

/**
 * Pistas que forman la biblioteca del dispositivo: las locales y las de en línea
 * que el usuario ya descargó. Las de streaming aparecen solo en playlists/❤.
 */
private const val LIBRARY = "$VISIBLE AND (s.source = 'local' OR s.isDownloaded = 1)"

@Dao
interface SongDao {

    @Query("SELECT s.* FROM songs s WHERE $LIBRARY ORDER BY s.title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SongEntity>>

    /** Canciones: excluye clips cortos, notas de voz y audios omitidos. */
    @Query("SELECT s.* FROM songs s WHERE $LIBRARY AND $MUSIC ORDER BY s.title COLLATE NOCASE ASC")
    fun observeMusic(): Flow<List<SongEntity>>

    @Query("SELECT s.* FROM songs s WHERE $LIBRARY AND $MUSIC ORDER BY s.dateAdded DESC")
    fun observeRecentlyAdded(): Flow<List<SongEntity>>

    @Query(
        "SELECT s.* FROM songs s WHERE $LIBRARY AND $MUSIC AND s.playCount > 0 " +
            "ORDER BY s.playCount DESC, s.lastPlayedAt DESC",
    )
    fun observeMostPlayed(): Flow<List<SongEntity>>

    @Query("SELECT s.* FROM songs s WHERE $VISIBLE AND $MUSIC AND s.isFavorite = 1 ORDER BY s.title COLLATE NOCASE ASC")
    fun observeFavorites(): Flow<List<SongEntity>>

    /** Audios omitidos por defecto (clips < 1 min, notas de voz, descargas). */
    @Query(
        "SELECT s.* FROM songs s WHERE $VISIBLE AND s.isMusic = 0 " +
            "ORDER BY s.folder COLLATE NOCASE ASC, s.title COLLATE NOCASE ASC",
    )
    fun observeOmitted(): Flow<List<SongEntity>>
    @Query(
        """SELECT s.* FROM songs s
           WHERE $LIBRARY AND $MUSIC AND (
              s.title LIKE '%' || :query || '%'
              OR s.artist LIKE '%' || :query || '%'
              OR s.album LIKE '%' || :query || '%'
              OR s.composer LIKE '%' || :query || '%'
              OR s.genre LIKE '%' || :query || '%'
              OR s.folder LIKE '%' || :query || '%')
           ORDER BY s.title COLLATE NOCASE ASC""",
    )
    fun search(query: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SongEntity?

    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<SongEntity>

    @Query("SELECT * FROM songs")
    suspend fun getAllOnce(): List<SongEntity>

    @Query("SELECT COUNT(*) FROM songs s WHERE $LIBRARY AND $MUSIC")
    fun observeCount(): Flow<Int>

    /** Pistas ocultas individualmente o por pertenecer a una carpeta oculta. */
    @Query(
        """SELECT s.* FROM songs s
           WHERE s.isHidden = 1
              OR s.folderPath IN (SELECT folderPath FROM hidden_folders)
           ORDER BY s.folder COLLATE NOCASE ASC, s.title COLLATE NOCASE ASC""",
    )
    fun observeHidden(): Flow<List<SongEntity>>

    /** Carpetas visibles con su conteo de pistas. */
    @Query(
        """SELECT s.folderPath AS folderPath, s.folder AS folder,
                  COUNT(*) AS songCount,
                  SUM(CASE WHEN $MUSIC THEN 1 ELSE 0 END) AS musicCount
           FROM songs s
           WHERE $LIBRARY AND s.folderPath != ''
           GROUP BY s.folderPath
           ORDER BY s.folder COLLATE NOCASE ASC""",
    )
    fun observeFolders(): Flow<List<FolderWithCount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(songs: List<SongEntity>)

    @Update
    suspend fun update(song: SongEntity)

    /** Solo las pistas locales: el escaneo nunca debe borrar las de en línea. */
    @Query("DELETE FROM songs WHERE id > 0 AND id NOT IN (:ids)")
    suspend fun deleteStale(ids: List<Long>)

    @Query("DELETE FROM songs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE songs SET isFavorite = CASE WHEN isFavorite = 1 THEN 0 ELSE 1 END WHERE id = :id")
    suspend fun toggleFavorite(id: Long)

    @Query("UPDATE songs SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE songs SET isHidden = :hidden WHERE id = :id")
    suspend fun setHidden(id: Long, hidden: Boolean)

    @Query("UPDATE songs SET userIncluded = :included WHERE id = :id")
    suspend fun setUserIncluded(id: Long, included: Boolean)

    @Query("UPDATE songs SET playCount = playCount + 1, lastPlayedAt = :now WHERE id = :id")
    suspend fun recordPlay(id: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE songs SET enriched = 1, track = COALESCE(:track, track), trackTotal = COALESCE(:trackTotal, trackTotal), disc = COALESCE(:disc, disc), year = COALESCE(:year, year), genre = COALESCE(:genre, genre), composer = COALESCE(:composer, composer), bitrateKbps = COALESCE(:bitrateKbps, bitrateKbps), sampleRateHz = COALESCE(:sampleRateHz, sampleRateHz), hasLyrics = :hasLyrics WHERE id = :id")
    suspend fun applyEnrichment(
        id: Long,
        track: Int?,
        trackTotal: Int?,
        disc: Int?,
        year: String?,
        genre: String?,
        composer: String?,
        bitrateKbps: Int?,
        sampleRateHz: Int?,
        hasLyrics: Boolean,
    )

    /** Solo identificadores (para escaneo rápido de duplicados). */
    @Query("SELECT id FROM songs")
    suspend fun getAllIds(): List<Long>

    @Query(
        """SELECT s.* FROM songs s
           INNER JOIN playlist_songs ps ON ps.songId = s.id
           WHERE ps.playlistId = :playlistId AND $VISIBLE
           ORDER BY ps.position ASC""",
    )
    fun observeSongsForPlaylist(playlistId: Long): Flow<List<SongEntity>>
}

@Dao
interface FolderDao {

    @Query("SELECT * FROM hidden_folders ORDER BY folderName COLLATE NOCASE ASC")
    fun observeHiddenFolders(): Flow<List<HiddenFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hide(folder: HiddenFolderEntity)

    @Query("DELETE FROM hidden_folders WHERE folderPath = :folderPath")
    suspend fun unhide(folderPath: String)
}

@Dao
interface PlaylistDao {

    @Query(
        """SELECT p.id AS id, p.name AS name, p.createdAt AS createdAt, p.coverPath AS coverPath,
                  COUNT(ps.songId) AS songCount
           FROM playlists p LEFT JOIN playlist_songs ps ON ps.playlistId = p.id
           GROUP BY p.id ORDER BY p.createdAt DESC""",
    )
    fun observePlaylistsWithCount(): Flow<List<PlaylistWithCount>>

    @Insert
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    suspend fun renamePlaylist(id: Long, name: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addSong(crossRef: PlaylistSongCrossRef)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSong(playlistId: Long, songId: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun clearPlaylist(playlistId: Long)

    @Query("SELECT * FROM playlists WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): PlaylistEntity?

    /** Posición libre al final de la lista (-1 si está vacía). */
    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun lastPosition(playlistId: Long): Int

    /** Añade al final solo si la canción aún no está en la lista. */
    @Query(
        "INSERT OR IGNORE INTO playlist_songs (playlistId, songId, position) " +
            "VALUES (:playlistId, :songId, :position)",
    )
    suspend fun addSongIfAbsent(playlistId: Long, songId: Long, position: Int)

    @Query("SELECT songId FROM playlist_songs WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getSongIds(playlistId: Long): List<Long>

    @Query("SELECT * FROM playlist_songs WHERE playlistId = :playlistId ORDER BY position ASC")
    fun observePlaylistSongs(playlistId: Long): Flow<List<PlaylistSongCrossRef>>

    @Transaction
    suspend fun setSongs(playlistId: Long, songIds: List<Long>) {
        clearPlaylist(playlistId)
        songIds.forEachIndexed { index, songId ->
            addSong(PlaylistSongCrossRef(playlistId, songId, index))
        }
    }
}
