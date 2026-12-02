package com.notch.nplayer.data.artwork

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Buffer
import java.io.ByteArrayOutputStream

/**
 * Carátula de una canción concreta: primero la imagen incrustada en el archivo
 * (ID3 APIC, MP4 covr, FLAC picture…), después la del álbum de MediaStore.
 */
data class SongArtwork(val songId: Long)

/** Extrae la carátula incrustada del archivo y decodifica la del álbum como respaldo. */
class SongArtworkFetcher private constructor(
    private val context: Context,
    private val songId: Long,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val bytes = withContext(Dispatchers.IO) { load() } ?: return null
        return SourceResult(
            source = ImageSource(Buffer().write(bytes), context),
            mimeType = "image/jpeg",
            dataSource = DataSource.DISK,
        )
    }

    private fun load(): ByteArray? = embeddedPicture() ?: albumArtFromMediaStore()

    /** Carátula incrustada en el propio archivo de audio. */
    private fun embeddedPicture(): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, contentUri())
            retriever.embeddedPicture
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** Respaldo: carátula del álbum según MediaStore. */
    private fun albumArtFromMediaStore(): ByteArray? = try {
        val uri = Uri.parse("content://media/external/audio/media/$songId/albumart")
        context.contentResolver.openInputStream(uri)?.use { input ->
            ByteArrayOutputStream().apply { input.copyTo(this) }.toByteArray()
        }
    } catch (_: Exception) {
        null
    }

    private fun contentUri(): Uri =
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI.buildUpon()
            .appendPath(songId.toString())
            .build()

    class Factory(private val context: Context) : Fetcher.Factory<SongArtwork> {
        override fun create(data: SongArtwork, options: Options, imageLoader: ImageLoader): Fetcher =
            SongArtworkFetcher(context, data.songId)
    }
}
