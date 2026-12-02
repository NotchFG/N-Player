package com.notch.nplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.notch.nplayer.ui.components.SongRow
import com.notch.nplayer.ui.theme.GradientHeader
import com.notch.nplayer.ui.theme.brandFadeColor
import com.notch.nplayer.ui.util.rememberDominantColor
import com.notch.nplayer.ui.viewmodel.LibraryViewModel
import com.notch.nplayer.ui.viewmodel.PlayerViewModel
import com.notch.nplayer.ui.theme.Vino400
import com.notch.nplayer.ui.theme.Vino700

/**
 * Detalle de álbum — patrón Spotify: cabecera con degradado dinámico
 * extraído de la carátula → fundido al fondo, cover grande, metadatos y lista.
 */
@Composable
fun AlbumDetailScreen(
    albumName: String,
    darkTheme: Boolean,
    onBack: () -> Unit,
) {
    val library: LibraryViewModel = hiltViewModel()
    val player: PlayerViewModel = hiltViewModel()

    val songs by library.songs.collectAsState()
    val albumSongs = remember(songs, albumName) {
        songs.filter { it.album == albumName }
            .sortedBy { it.track ?: Int.MAX_VALUE }
    }
    val sample = albumSongs.firstOrNull()

    val artUri = sample?.let { "content://media/external/audio/albumart/${it.albumId}" }
    val dominant by rememberDominantColor(artUri)
    val topColor = dominant ?: Vino700

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            GradientHeader(
                topColor = topColor,
                darkTheme = darkTheme,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                                tint = Color.White,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .size(220.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.linearGradient(listOf(Vino400, Vino700))),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sample != null) {
                            AsyncImage(
                                model = artUri,
                                contentDescription = albumName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(220.dp),
                            )
                        } else {
                            Icon(
                                Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(72.dp),
                            )
                        }
                    }

                    Text(
                        text = albumName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp),
                    )
                    Text(
                        text = buildString {
                            sample?.artist?.let { append(it) }
                            sample?.year?.takeIf { it.isNotBlank() }?.let {
                                append(" • "); append(it)
                            }
                            append(" • ${albumSongs.size} canciones")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )

                    // Fila de acciones
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = albumSongs.firstOrNull()?.bitrateKbps?.let { "$it kbps" } ?: "",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                        androidx.compose.foundation.layout.Spacer(
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            if (albumSongs.isNotEmpty()) {
                                player.playSongs(albumSongs.shuffled(), 0)
                            }
                        }) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = "Aleatorio",
                                tint = Color.White,
                            )
                        }
                        FloatingActionButton(
                            onClick = {
                                if (albumSongs.isNotEmpty()) player.playSongs(albumSongs, 0)
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(56.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Reproducir")
                        }
                    }
                }
            }
        }

        items(albumSongs.size) { index ->
            val song = albumSongs[index]
            SongRow(
                song = song,
                onClick = { player.playSongListFrom(albumSongs, song) },
                onToggleFavorite = { library.toggleFavorite(song.id) },
                trailing = {
                    Text(
                        text = (song.track ?: index + 1).toString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                },
            )
        }

        // Metadatos avanzados del álbum
        if (sample != null) {
            item {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Detalles",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    DetailLine("Álbum", sample.album)
                    DetailLine("Artista", sample.artist)
                    sample.year?.takeIf { it.isNotBlank() }?.let { DetailLine("Año", it) }
                    sample.genre?.takeIf { it.isNotBlank() }?.let { DetailLine("Género", it) }
                    sample.composer?.takeIf { it.isNotBlank() }?.let { DetailLine("Compositor", it) }
                    sample.bitrateKbps?.let { DetailLine("Bitrate", "$it kbps") }
                    sample.sampleRateHz?.let { DetailLine("Frecuencia", "${it / 1000} kHz") }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
