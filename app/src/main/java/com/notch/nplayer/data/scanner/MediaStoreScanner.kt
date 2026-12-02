package com.notch.nplayer.data.scanner

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.notch.nplayer.data.local.SongEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Escaneo de la biblioteca de audio local vía MediaStore.
 *
 * Incluye **todo** el audio del dispositivo (música, audios de WhatsApp, notas
 * de voz y grabaciones) para que el usuario pueda verlo dentro de su carpeta.
 * Las pistas se clasifican con [SongEntity.isMusic] / [SongEntity.isVoiceNote]
 * y la UI decide qué mostrar en cada sección.
 */
@Singleton
class MediaStoreScanner @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    fun query(): List<SongEntity> {
        val songs = mutableListOf<SongEntity>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.IS_MUSIC,
            MediaStore.Audio.Media.IS_RINGTONE,
            MediaStore.Audio.Media.IS_ALARM,
            MediaStore.Audio.Media.IS_NOTIFICATION,
        )

        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.Audio.Media.DURATION} > 0 " +
                "AND ${MediaStore.Audio.Media.IS_RINGTONE} = 0 " +
                "AND ${MediaStore.Audio.Media.IS_ALARM} = 0 " +
                "AND ${MediaStore.Audio.Media.IS_NOTIFICATION} = 0",
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val isMusicCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_MUSIC)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val path = cursor.getString(pathCol) ?: ""
                val folderFile = if (path.isNotBlank()) File(path).parentFile else null
                val folderName = folderFile?.name ?: ""
                val folderPath = folderFile?.absolutePath ?: ""
                val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                    ?: File(path).nameWithoutExtension.takeIf { it.isNotBlank() }
                    ?: "Título desconocido"
                val durationMs = cursor.getLong(durationCol)
                val voiceNote = isVoiceNote(path, folderName, title)
                val clip = isClip(path, title, durationMs)
                val isMusic = cursor.getInt(isMusicCol) != 0 && !voiceNote && !clip

                val trackRaw = cursor.getInt(trackCol)
                // MediaStore.TRACK a veces viene como "3" o "3/10"
                val track = trackRaw % 1000
                val trackTotal = if (trackRaw >= 1000) trackRaw / 1000 else null
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id,
                )

                songs.add(
                    SongEntity(
                        id = id,
                        title = title,
                        artist = cursor.getString(artistCol)?.takeIf {
                            it.isNotBlank() && it != "<unknown>"
                        } ?: "Artista desconocido",
                        album = cursor.getString(albumCol)?.takeIf {
                            it.isNotBlank() && it != "<unknown>"
                        } ?: "Álbum desconocido",
                        albumId = cursor.getLong(albumIdCol),
                        uri = contentUri.toString(),
                        path = path,
                        durationMs = durationMs,
                        mimeType = cursor.getString(mimeCol) ?: "audio/*",
                        track = if (track > 0) track else null,
                        trackTotal = trackTotal,
                        dateAdded = cursor.getLong(dateCol) * 1000L,
                        sizeBytes = cursor.getLong(sizeCol),
                        folder = folderName,
                        folderPath = folderPath,
                        isMusic = isMusic,
                        isVoiceNote = voiceNote,
                    ),
                )
            }
        }
        return songs
    }

    /**
     * Detecta notas de voz / audios de WhatsApp y grabaciones por ruta y
     * patrón de nombre (PTT-…, AUD-…), independientemente de IS_MUSIC.
     */
    private fun isVoiceNote(path: String, folderName: String, title: String): Boolean {
        val p = path.lowercase()
        val f = folderName.lowercase()
        val t = title.lowercase()
        return p.contains("whatsapp") ||
            p.contains("/voice notes") ||
            p.contains("/voicenotes") ||
            p.contains("/recordings") ||
            p.contains("/grabaciones") ||
            p.contains("soundrecorder") ||
            p.contains("/recorder") ||
            f.contains("whatsapp") ||
            f.contains("voice") ||
            f.contains("grabacion") ||
            f.contains("recording") ||
            f.contains("recorder") ||
            t.startsWith("ptt-") ||
            t.startsWith("aud-") ||
            t.startsWith("audio-") ||
            VOICE_TIMESTAMP.matches(t)
    }

    /**
     * Clips cortos o de descarga social (TikTok, reels, ringtones, memes…).
     * MediaStore marca estos archivos con IS_MUSIC = 1 cuando viven en carpetas
     * de descargas; duran pocos segundos y no deben mezclarse con la música.
     */
    private fun isClip(path: String, title: String, durationMs: Long): Boolean {
        if (durationMs in 1 until MIN_SONG_MS) return true
        val p = path.lowercase()
        val t = title.lowercase()
        val markers = listOf(
            "tiktok", "reels", "#fyp", "fyp#", "voiceacting", "meme",
            "ringtone", "notification", "notificación", "audiosgraciosos",
        )
        return t.contains('#') || markers.any { t.contains(it) || p.contains(it) }
    }

    private companion object {
        /** Un audio de menos de un minuto se trata como clip/nota, no como canción. */
        const val MIN_SONG_MS = 60_000L
        val VOICE_TIMESTAMP = Regex("^\\d{8}[_-]\\d{6}.*")
    }

    /** URI de la carátula de un álbum. */
    fun albumArtUri(albumId: Long): String =
        ContentUris.withAppendedId(
            Uri.parse("content://media/external/audio/albumart"), albumId,
        ).toString()
}
