package com.notch.nplayer.data.online

import com.notch.nplayer.data.local.SongEntity
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/** Una pista encontrada en un servicio de música en línea. */
data class OnlineTrack(
    val source: String,
    val remoteId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val streamUrl: String,
    val artworkUrl: String?,
    val genre: String?,
)

/** Servicio consultable: búsqueda por texto y radio de pistas parecidas. */
interface OnlineSource {
    val id: String

    /** Nombre visible del servicio. */
    val label: String

    /** ¿Está configurado (p. ej. con su API key)? */
    val isEnabled: Boolean

    suspend fun search(query: String, limit: Int = 25): List<OnlineTrack>

    /** Pistas parecidas para el modo radio. */
    suspend fun radio(genre: String?, artist: String, limit: Int = 20): List<OnlineTrack>
}

/** ID estable y negativo para una pista remota (no choca con los IDs de MediaStore). */
fun onlineSongId(source: String, remoteId: String): Long {
    val digest = MessageDigest.getInstance("SHA-1").digest("$source:$remoteId".toByteArray())
    var value = 0L
    for (i in 0 until 8) value = (value shl 8) or (digest[i].toLong() and 0xFF)
    return -((value and Long.MAX_VALUE).coerceAtLeast(1L))
}

/** Convierte la pista remota en una fila de Room (así ✅favoritos y playlists funcionan igual). */
fun OnlineTrack.toEntity(dateAdded: Long = System.currentTimeMillis()): SongEntity = SongEntity(
    id = onlineSongId(source, remoteId),
    title = title,
    artist = artist,
    album = album,
    albumId = 0L,
    uri = streamUrl,
    path = "",
    durationMs = durationMs,
    mimeType = "audio/mpeg",
    genre = genre,
    dateAdded = dateAdded,
    sizeBytes = 0L,
    folder = "",
    folderPath = "",
    isMusic = true,
    isVoiceNote = false,
    enriched = true,
    source = source,
    remoteId = remoteId,
    artworkUrl = artworkUrl,
    isDownloaded = false,
)

// ── HTTP mínimo (sin dependencias nuevas) ─────────────────────────────

private fun readJson(url: String, timeoutMs: Int = 15_000): JSONObject? = try {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = timeoutMs
    connection.readTimeout = timeoutMs
    connection.instanceFollowRedirects = true
    connection.setRequestProperty("User-Agent", "N-Player/1.0 (Android)")
    connection.setRequestProperty("Accept", "application/json")
    try {
        if (connection.responseCode !in 200..299) {
            null
        } else {
            connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        }
    } finally {
        connection.disconnect()
    }
} catch (_: Exception) {
    null
}

private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

private fun JSONArray.objects(): List<JSONObject> =
    (0 until length()).mapNotNull { optJSONObject(it) }

/** Descarga la carátula y el audio de una pista (usado al descargar para uso sin conexión). */
internal fun openStream(url: String): HttpURLConnection? = try {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 15_000
    connection.readTimeout = 30_000
    connection.instanceFollowRedirects = true
    connection.setRequestProperty("User-Agent", "N-Player/1.0 (Android)")
    if (connection.responseCode !in 200..299) {
        connection.disconnect()
        null
    } else {
        connection
    }
} catch (_: Exception) {
    null
}

// ── Audius ───────────────────────────────────────────────────────────

/**
 * Audius (Open Audio Protocol): catálogo independiente con streaming completo,
 * sin API key para lectura. Géneros oficiales para la radio.
 */
class AudiusSource : OnlineSource {

    override val id = "audius"
    override val label = "Audius"
    override val isEnabled = true

    private val base = "https://api.audius.co/v1"

    override suspend fun search(query: String, limit: Int): List<OnlineTrack> {
        val json = readJson("$base/tracks/search?query=${enc(query)}&limit=$limit&app_name=NPlayer")
        return json?.optJSONArray("data").toTracks()
    }

    override suspend fun radio(genre: String?, artist: String, limit: Int): List<OnlineTrack> {
        val audiusGenre = genre?.let(::mapGenre)
        val byGenre = if (audiusGenre != null) {
            readJson(
                "$base/tracks/trending?genre=${enc(audiusGenre)}&limit=$limit&app_name=NPlayer",
            )?.optJSONArray("data").toTracks()
        } else {
            emptyList()
        }
        if (byGenre.size >= limit || artist.isBlank()) return byGenre

        // Relleno: pistas del mismo artista dentro de Audius.
        val byArtist = readJson(
            "$base/tracks/search?query=${enc(artist)}&limit=$limit&app_name=NPlayer",
        )?.optJSONArray("data").toTracks()
        return byGenre + byArtist
    }

    private fun JSONArray?.toTracks(): List<OnlineTrack> = this?.objects()?.mapNotNull { obj ->
        if (!obj.optBoolean("is_streamable", false)) return@mapNotNull null
        val id = obj.optString("id")
        val artwork = obj.optJSONObject("artwork")
        val artist = obj.optJSONObject("user")?.optString("name").orEmpty()
        OnlineTrack(
            source = this@AudiusSource.id,
            remoteId = id,
            title = obj.optString("title").ifBlank { "Sin título" },
            artist = artist.ifBlank { "Audius" },
            album = obj.optString("album").orEmpty(),
            durationMs = obj.optLong("duration", 0L) * 1000L,
            streamUrl = "$base/tracks/$id/stream?app_name=NPlayer",
            artworkUrl = artwork?.optString("480x480")?.takeIf { it.isNotBlank() }
                ?: artwork?.optString("150x150")?.takeIf { it.isNotBlank() },
            genre = obj.optString("genre").takeIf { it.isNotBlank() },
        )
    }.orEmpty() ?: emptyList()

    /** Traduce el género del archivo local a los géneros oficiales de Audius. */
    private fun mapGenre(genre: String): String? {
        val g = genre.lowercase()
        return when {
            "hip" in g || "rap" in g || "trap" in g -> "Hip-Hop/Rap"
            "electro" in g || "edm" in g || "house" in g || "techno" in g ||
                "dance" in g && "hall" !in g || "synth" in g -> "Electronic"
            "lofi" in g || "lo-fi" in g || "chill" in g || "ambient" in g -> "Ambient"
            "jazz" in g -> "Jazz"
            "rock" in g || "metal" in g || "punk" in g -> "Rock"
            "pop" in g -> "Pop"
            "r&b" in g || "soul" in g || "rnb" in g -> "R&B/Soul"
            "reggae" in g || "dancehall" in g || "reggaeton" in g -> "Reggae"
            "latin" in g -> "Latin"
            "clasic" in g || "classical" in g || "orquest" in g -> "Classical"
            "folk" in g || "acust" in g || "acoustic" in g -> "Folk"
            "country" in g -> "Country"
            "soundtrack" in g || "banda" in g || "score" in g -> "Soundtrack"
            else -> null
        }
    }
}

// ── Jamendo ──────────────────────────────────────────────────────────

/**
 * Jamendo: catálogo Creative Commons con streaming completo. Necesita un
 * client_id gratuito (developers.jamendo.com); sin él la fuente queda desactivada.
 */
class JamendoSource(private val clientId: String) : OnlineSource {

    override val id = "jamendo"
    override val label = "Jamendo"
    override val isEnabled = clientId.isNotBlank()

    private val base = "https://api.jamendo.com/v3.0"

    override suspend fun search(query: String, limit: Int): List<OnlineTrack> {
        if (!isEnabled) return emptyList()
        // Jamendo devuelve `results` como un array (no como objeto con `tracks`).
        // Probamos `search` (texto completo) y, si no hay resultados, `namesearch`
        // (búsqueda por título), porque el índice de Jamendo es inconsistente.
        val primary = readJson(
            "$base/tracks/?client_id=$clientId&format=json&limit=$limit" +
                "&search=${enc(query)}&audioformat=mp32&include=musicinfo&imagesize=300",
        )?.optJSONArray("results").toTracks()
        if (primary.isNotEmpty()) return primary
        return readJson(
            "$base/tracks/?client_id=$clientId&format=json&limit=$limit" +
                "&namesearch=${enc(query)}&audioformat=mp32&include=musicinfo&imagesize=300",
        )?.optJSONArray("results").toTracks()
    }

    override suspend fun radio(genre: String?, artist: String, limit: Int): List<OnlineTrack> {
        if (!isEnabled) return emptyList()
        val tags = genre?.trim()?.lowercase()?.replace(" ", "+")
        val url = if (!tags.isNullOrBlank()) {
            "$base/tracks/?client_id=$clientId&format=json&limit=$limit" +
                "&fuzzytags=${enc(tags)}&audioformat=mp32&include=musicinfo&imagesize=300"
        } else {
            "$base/tracks/?client_id=$clientId&format=json&limit=$limit" +
                "&order=popularity_week&audioformat=mp32&include=musicinfo&imagesize=300"
        }
        return readJson(url)?.optJSONArray("results").toTracks()
    }

    private fun JSONArray?.toTracks(): List<OnlineTrack> = this?.objects()?.mapNotNull { obj ->
        val audio = obj.optString("audio")
        if (audio.isBlank()) return@mapNotNull null
        val id = obj.optString("id")
        val art = obj.optString("image").takeIf { it.isNotBlank() }
        OnlineTrack(
            source = this@JamendoSource.id,
            remoteId = id,
            title = obj.optString("name").ifBlank { "Sin título" },
            artist = obj.optString("artist_name").ifBlank { "Jamendo" },
            album = obj.optString("album_name").orEmpty(),
            durationMs = obj.optLong("duration", 0L) * 1000L,
            streamUrl = audio,
            artworkUrl = art,
            genre = obj.optJSONObject("musicinfo")
                ?.optJSONArray("tags")
                ?.let { tags -> if (tags.length() > 0) tags.optString(0) else null }
                ?.takeIf { it.isNotBlank() },
        )
    }.orEmpty() ?: emptyList()
}

// ── Deezer ───────────────────────────────────────────────────────────

/**
 * Deezer: catálogo completo (incluye artistas mainstream) con vistas previas de
 * 30 s. No requiere clave. El stream es una preview; se avisa al usuario.
 */
class DeezerSource : OnlineSource {
    override val id = "deezer"
    override val label = "Deezer"
    override val isEnabled = true

    private val base = "https://api.deezer.com"

    override suspend fun search(query: String, limit: Int): List<OnlineTrack> {
        val json = readJson("$base/search?q=${enc(query)}&limit=$limit") ?: return emptyList()
        val data = json.optJSONArray("data") ?: return emptyList()
        return data.objects().mapNotNull { obj ->
            val preview = obj.optString("preview")
            if (preview.isBlank()) return@mapNotNull null
            val art = obj.optJSONObject("album")?.optString("cover_medium")
                ?.takeIf { it.isNotBlank() }
            OnlineTrack(
                source = id,
                remoteId = obj.optString("id"),
                title = obj.optString("title").ifBlank { "Sin título" },
                artist = obj.optJSONObject("artist")?.optString("name")?.ifBlank { "Deezer" }
                    ?: "Deezer",
                album = obj.optJSONObject("album")?.optString("title").orEmpty(),
                durationMs = obj.optLong("duration", 0L) * 1000L,
                streamUrl = preview,
                artworkUrl = art,
                genre = "Preview 30 s",
            )
        }
    }

    override suspend fun radio(genre: String?, artist: String, limit: Int): List<OnlineTrack> {
        val q = if (artist.isNotBlank()) "artist:\"$artist\"" else genre.orEmpty()
        if (q.isBlank()) return emptyList()
        return search(q, limit)
    }
}

// ── Utilidades compartidas ───────────────────────────────────────────

/** Nombre de archivo seguro para una descarga. */
internal fun downloadFileName(track: SongEntity): String {
    val raw = "${track.artist} - ${track.title}"
    val safe = raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(80)
    return if (safe.isBlank()) "pista_${track.id}.mp3" else "$safe.mp3"
}

/** URI de la carátula: la del servicio si existe, si no la del álbum de MediaStore. */
fun SongEntity.artworkUri(): String =
    artworkUrl?.takeIf { it.isNotBlank() }
        ?: "content://media/external/audio/media/$id/albumart"

/** Modelo de Coil adecuado para la carátula (URL remota o imagen incrustada). */
fun SongEntity.hasRemoteArtwork(): Boolean = !artworkUrl.isNullOrBlank()

/** Valida que una URL sea http(s) antes de reproducirla. */
fun isRemoteUrl(url: String): Boolean = url.startsWith("http://") || url.startsWith("https://")
