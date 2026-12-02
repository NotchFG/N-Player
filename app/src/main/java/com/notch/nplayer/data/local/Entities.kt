package com.notch.nplayer.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Una pista local indexada desde MediaStore + metadatos avanzados del archivo. */
@Entity(tableName = "songs")
data class SongEntity(
    /**
     * ID de MediaStore para pistas locales (positivo) o identificador estable
     * derivado de la pista remota para las de en línea (negativo).
     */
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    /** URI de contenido para reproducción (content://media/...). */
    val uri: String,
    /** Ruta real del archivo (para lectura directa de tags ID3). */
    val path: String,
    val durationMs: Long,
    val mimeType: String,
    val track: Int? = null,
    val trackTotal: Int? = null,
    val disc: Int? = null,
    val year: String? = null,
    val genre: String? = null,
    val composer: String? = null,
    val bitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val dateAdded: Long,
    val sizeBytes: Long,
    val hasLyrics: Boolean = false,
    // ── Clasificación de archivos ──
    /** Carpeta contenedora (nombre visible). */
    val folder: String = "",
    /** Ruta completa de la carpeta contenedora (clave única para ocultar). */
    val folderPath: String = "",
    /** true si MediaStore lo considera música (no nota de voz/audio de WhatsApp). */
    val isMusic: Boolean = true,
    /** true para notas de voz, audios de WhatsApp y grabaciones. */
    val isVoiceNote: Boolean = false,
    // ── Estado del usuario (se preserva entre escaneos) ──
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    /** true cuando el usuario ocultó esta pista manualmente. */
    val isHidden: Boolean = false,
    /** true cuando el usuario incluye manualmente un audio omitido (clip/nota). */
    val userIncluded: Boolean = false,
    /** true cuando los tags avanzados (ID3/APE) ya se leyeron del archivo. */
    val enriched: Boolean = false,
    // ── Origen de la pista ──
    /** "local" | "audius" | "jamendo". */
    val source: String = "local",
    /** ID de la pista dentro de su servicio de origen (null si es local). */
    val remoteId: String? = null,
    /** URL de la carátula en el servicio de origen (null si es local). */
    val artworkUrl: String? = null,
    /** true cuando la pista de en línea ya se descargó al dispositivo. */
    val isDownloaded: Boolean = false,
) {
    /** Pista local del dispositivo (reproducible sin conexión). */
    val isLocal: Boolean
        get() = source == "local" || isDownloaded

    /** Pista que solo existe en el servicio de en línea. */
    val isStreamOnly: Boolean
        get() = source != "local" && !isDownloaded
}

/** Lista de reproducción creada por el usuario. */
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val coverPath: String? = null,
)

/** Relación N:N entre playlist y canción con posición. */
@Entity(tableName = "playlist_songs", primaryKeys = ["playlistId", "songId"])
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: Long,
    val position: Int,
)

/** Carpeta excluida por el usuario (no aparece en listas ni en la cola). */
@Entity(tableName = "hidden_folders")
data class HiddenFolderEntity(
    /** Ruta completa de la carpeta. */
    @PrimaryKey val folderPath: String,
    val folderName: String,
    val hiddenAt: Long = System.currentTimeMillis(),
)

/** Playlist + número de canciones (vista para la lista de playlists). */
data class PlaylistWithCount(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val coverPath: String?,
    val songCount: Int,
)

/** Carpeta de audio + número de pistas. */
data class FolderWithCount(
    val folderPath: String,
    val folder: String,
    val songCount: Int,
    val musicCount: Int,
)
