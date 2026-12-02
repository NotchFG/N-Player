package com.notch.nplayer.data.repository

import android.content.Context
import com.notch.nplayer.data.local.SongEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Descarga letras (sincronizadas y planas) desde LRCLIB (servicio gratuito)
 * y las cachea en el almacenamiento interno de la app.
 */
@Singleton
class LyricsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val cacheDir: File by lazy {
        File(context.filesDir, "lyrics").apply { mkdirs() }
    }

    fun cachedSynced(songId: Long): String? =
        File(cacheDir, "$songId.lrc").takeIf { it.exists() }?.readText()

    fun cachedPlain(songId: Long): String? =
        File(cacheDir, "$songId.txt").takeIf { it.exists() }?.readText()

    suspend fun fetch(song: SongEntity): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            val artist = URLEncoder.encode(song.artist, "UTF-8")
            val title = URLEncoder.encode(song.title, "UTF-8")
            val album = URLEncoder.encode(song.album, "UTF-8")
            val dur = (song.durationMs / 1000).toInt()
            val url = "https://lrclib.net/api/get?artist_name=$artist&track_name=$title&album_name=$album&duration=$dur"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 15000
                setRequestProperty("User-Agent", "NPlayer/1.3")
            }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return@withContext null to null
            }
            val body = conn.inputStream.bufferedReader().readText()
            conn.disconnect()
            val json = JSONObject(body)
            val synced = json.optString("syncedLyrics", "").ifBlank { null }
            val plain = json.optString("plainLyrics", "").ifBlank { null }
            if (synced != null) File(cacheDir, "${song.id}.lrc").writeText(synced)
            if (plain != null) File(cacheDir, "${song.id}.txt").writeText(plain)
            synced to plain
        } catch (_: Exception) {
            null to null
        }
    }

    /** Descarga letras para toda la biblioteca; reporta progreso 0..1. */
    suspend fun fetchAll(songs: List<SongEntity>, onProgress: (Float, SongEntity) -> Unit): Int {
        var count = 0
        songs.forEachIndexed { index, song ->
            val (s, p) = fetch(song)
            if (s != null || p != null) count++
            onProgress((index + 1).toFloat() / songs.size, song)
        }
        return count
    }
}