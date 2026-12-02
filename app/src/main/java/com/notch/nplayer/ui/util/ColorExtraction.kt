package com.notch.nplayer.ui.util

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extrae el color dominante de una carátula con [Palette] — patrón dinámico
 * de Spotify (detalle de playlist) / YouTube Music (Reproduciendo ahora).
 *
 * @param artUri URI de la carátula (content://media/external/audio/albumart/{albumId}
 *               o content://media/external/audio/media/{songId}/albumart).
 * @return color dominante, o null si no hay carátula (la UI usará el color de marca).
 */
@Composable
fun rememberDominantColor(artUri: String?): State<Color?> {
    val context = LocalContext.current
    val color = remember(artUri) { mutableStateOf<Color?>(null) }

    LaunchedEffect(artUri) {
        if (artUri.isNullOrBlank()) {
            color.value = null
            return@LaunchedEffect
        }
        val bitmap = withContext(Dispatchers.IO) {
            try {
                // Se decodifica a ~256 px: basta para Palette y evita cargar
                // carátulas de varios MB (jank al abrir el detalle).
                val uri = Uri.parse(artUri)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                openArtStream(context, uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, bounds)
                }
                var sample = 1
                val largest = maxOf(bounds.outWidth, bounds.outHeight)
                while (largest / sample > 256) sample *= 2

                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                openArtStream(context, uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, options)
                }
            } catch (_: Exception) {
                null
            }
        }
        if (bitmap != null) {
            val palette = withContext(Dispatchers.Default) {
                Palette.from(bitmap).generate()
            }
            val swatch = palette.dominantSwatch
                ?: palette.vibrantSwatch
                ?: palette.darkVibrantSwatch
                ?: palette.mutedSwatch
            color.value = swatch?.let { Color(it.rgb) }
            bitmap.recycle()
        }
    }

    return color
}

/** Abre la carátula desde content:// o desde una URL http(s) (pistas de en línea). */
private fun openArtStream(context: android.content.Context, uri: Uri): java.io.InputStream? =
    when (uri.scheme) {
        "http", "https" -> runCatching { java.net.URL(uri.toString()).openStream() }.getOrNull()
        else -> runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
    }

