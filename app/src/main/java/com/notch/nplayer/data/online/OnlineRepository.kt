package com.notch.nplayer.data.online

import android.content.Context
import android.net.Uri
import com.notch.nplayer.BuildConfig
import com.notch.nplayer.data.local.SongDao
import com.notch.nplayer.data.local.SongEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Música en línea: busca en las fuentes disponibles (Audius y, si hay client_id,
 * Jamendo), guarda el resultado en Room para que favoritos y playlists funcionen
 * igual que con la música local, y descarga pistas para escucharlas sin conexión.
 */
@Singleton
class OnlineRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val songDao: SongDao,
) {
    private val sources: List<OnlineSource> = listOf(
        AudiusSource(),
        JamendoSource(BuildConfig.JAMENDO_CLIENT_ID),
        DeezerSource(),
    )

    val enabledSources: List<OnlineSource> = sources.filter { it.isEnabled }

    /** Jamendo sin client_id: la app avisa al usuario en vez de fallar en silencio. */
    val jamendoConfigured: Boolean = sources.any { it.id == "jamendo" && it.isEnabled }

    /** Busca en todas las fuentes y devuelve pistas listas para reproducir. */
    suspend fun search(query: String): List<SongEntity> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()

        val found = mutableListOf<OnlineTrack>()
        sources.filter { it.isEnabled }.forEach { source ->
            runCatching { source.search(trimmed) }.getOrDefault(emptyList()).let(found::addAll)
        }
        // Quitar remixes/mashups/covers y pistas «type beat» para que salgan las
        // canciones originales. Si al filtrar no queda nada, conservamos todo.
        val filtered = found.filterNot { isRemixOrCover(it.title) }
        val base = if (filtered.isNotEmpty()) filtered else found
        // Fusión estilo Spotify/YouTube: una sola lista ordenada por relevancia,
        // sin agrupar por fuente. Coincidencia exacta de título+artista primero.
        val words = trimmed.lowercase().split(Regex("\\s+"))
        val titleWord = words.firstOrNull().orEmpty()
        val artistWords = words.drop(1)
        val ranked = base.sortedWith(compareBy<OnlineTrack> { track ->
            val titleOk = titleWord.isNotBlank() && track.title.trim().lowercase() == titleWord
            val artistOk = artistWords.isEmpty() ||
                artistWords.all { w -> track.artist.lowercase().contains(w) }
            if (titleOk && artistOk) 0 else 1
        }.thenBy { it.title.lowercase() })
        // Eliminar duplicados entre fuentes (mismo título + artista).
        val deduped = ranked.distinctBy { "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}" }
        persist(deduped)
    }

    /**
     * Radio: pistas parecidas a la semilla (género + artista), priorizando las
     * que ya se parecen por género. Devuelve la lista lista para encolar.
     */
    suspend fun radio(seed: SongEntity, limit: Int = 20): List<SongEntity> =
        withContext(Dispatchers.IO) {
            val genre = seed.genre?.takeIf { it.isNotBlank() }
            val artist = seed.artist.takeIf { it.isNotBlank() && it != "<unknown>" }.orEmpty()

            val found = mutableListOf<OnlineTrack>()
            sources.filter { it.isEnabled }.forEach { source ->
                runCatching { source.radio(genre, artist, limit) }
                    .getOrDefault(emptyList())
                    .let(found::addAll)
            }
            val filtered = found.filterNot { isRemixOrCover(it.title) }
            val base = if (filtered.isNotEmpty()) filtered else found
            val cleaned = base

            val seedRemote = seed.remoteId
            val seedSource = seed.source
            val tracks = interleave(cleaned)
                .filterNot { it.remoteId == seedRemote && it.source == seedSource }
                .distinctBy { "${it.source}:${it.remoteId}" }
                .take(limit)
            persist(tracks)
        }

    /** Guarda las pistas en Room y devuelve sus filas. */
    private suspend fun persist(tracks: List<OnlineTrack>): List<SongEntity> {
        if (tracks.isEmpty()) return emptyList()
        val entities = tracks.map { it.toEntity() }
        // Preservar el estado del usuario (favoritos y descargas) para pistas
        // que ya estaban guardadas, evitando que una nueva búsqueda borre el
        // flag de descarga o la ruta local.
        val existing = songDao.getByIds(entities.map { it.id }).associateBy { it.id }
        val merged = entities.map { entity ->
            existing[entity.id]?.let { prev ->
                if (prev.isDownloaded) {
                    entity.copy(
                        isFavorite = prev.isFavorite,
                        isDownloaded = true,
                        uri = prev.uri,
                        path = prev.path,
                        sizeBytes = prev.sizeBytes,
                        folder = prev.folder,
                        folderPath = prev.folderPath,
                        source = "local",
                    )
                } else {
                    entity.copy(isFavorite = prev.isFavorite)
                }
            } ?: entity
        }
        songDao.upsertAll(merged)
        val stored = songDao.getByIds(merged.map { it.id }).associateBy { it.id }
        return merged.map { stored[it.id] ?: it }
    }

    /**
     * Descarga una pista de en línea al almacenamiento privado de la app.
     * Al terminar queda como pista descargada: aparece en la biblioteca y suena
     * sin conexión. Devuelve la fila actualizada (o null si falló).
     */
    suspend fun download(song: SongEntity): SongEntity? = withContext(Dispatchers.IO) {
        if (song.isDownloaded) return@withContext song
        if (!isRemoteUrl(song.uri)) return@withContext null

        val file = File(downloadsDir(), downloadFileName(song))
        if (file.exists()) file.delete()

        val connection = openStream(song.uri) ?: return@withContext null
        try {
            connection.inputStream.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
        } catch (_: Exception) {
            file.delete()
            return@withContext null
        } finally {
            connection.disconnect()
        }

        if (file.length() < 1024L) {
            file.delete()
            return@withContext null
        }

        val updated = song.copy(
            uri = Uri.fromFile(file).toString(),
            path = file.absolutePath,
            isDownloaded = true,
            sizeBytes = file.length(),
            folder = DOWNLOADS_FOLDER,
            folderPath = file.parentFile?.absolutePath.orEmpty(),
            source = "local",
        )
        songDao.upsertAll(listOf(updated))
        updated
    }

    private fun downloadsDir(): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, DOWNLOADS_FOLDER)
            .apply { mkdirs() }

    /** Alterna las fuentes para que los resultados no salgan agrupados por proveedor. */
    private fun interleave(tracks: List<OnlineTrack>): List<OnlineTrack> {
        if (tracks.isEmpty()) return tracks
        val groups = tracks.groupBy { it.source }
        val ordered = mutableListOf<OnlineTrack>()
        var index = 0
        while (true) {
            var added = false
            groups.values.forEach { list ->
                list.getOrNull(index)?.let {
                    ordered += it
                    added = true
                }
            }
            if (!added) break
            index++
        }
        return ordered
    }

    companion object {
        const val DOWNLOADS_FOLDER = "Descargas"
    }
}

/**
 * Detecta remixes/mashups/covers y pistas «type beat» para filtrarlas y que
 * salgan las canciones originales.
 */
private fun isRemixOrCover(title: String): Boolean {
    val t = title.lowercase()
    return listOf(
        "remix", "mashup", "bootleg", "cover", "tribute", "karaoke",
        "rework", "vip mix", "club mix", "radio edit", "extended mix",
        "edit", "version", "remake", "originally performed", "performed by",
        "demo", "bootleg",
    ).any { t.contains(it) }
}
