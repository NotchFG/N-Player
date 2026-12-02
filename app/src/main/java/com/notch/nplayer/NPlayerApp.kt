package com.notch.nplayer

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.key.Keyer
import com.notch.nplayer.data.artwork.SongArtwork
import com.notch.nplayer.data.artwork.SongArtworkFetcher
import dagger.hilt.android.HiltAndroidApp

/**
 * Aplicación de N-Player — punto de entrada de Hilt.
 * Aquí viven los singleton globales: base de datos, repositorios y reproductor.
 */
@HiltAndroidApp
class NPlayerApp : Application(), ImageLoaderFactory {

    /** Coil con soporte para la carátula incrustada de cada canción. */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components {
                add(SongArtworkFetcher.Factory(this@NPlayerApp))
                // Clave estable: sin ella Coil no cachea y re-extrae la carátula
                // incrustada en cada recomposición (causa de tirones al desplazar).
                add(Keyer<SongArtwork> { data, _ -> "song-artwork:${data.songId}" })
            }
            .crossfade(true)
            .build()
}
