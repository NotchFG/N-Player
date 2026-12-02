package com.notch.nplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.notch.nplayer.data.repository.SongRepository
import com.notch.nplayer.ui.components.SongRow
import com.notch.nplayer.ui.theme.GradientHeader
import com.notch.nplayer.ui.theme.Vino400
import com.notch.nplayer.ui.theme.Vino700
import com.notch.nplayer.ui.util.rememberDominantColor
import com.notch.nplayer.ui.viewmodel.LibraryViewModel
import com.notch.nplayer.ui.viewmodel.PlayerViewModel

/**
 * Detalle de playlist — cabecera con degradado dinámico de la primera carátula
 * que se funde hacia una zona sólida, para que la lista de canciones se lea
 * siempre bien aunque el usuario tenga una imagen de fondo.
 */
@Composable
fun PlaylistDetailScreen(
    playlistId: Long,
    darkTheme: Boolean,
    onBack: () -> Unit,
) {
    val library: LibraryViewModel = hiltViewModel()
    val player: PlayerViewModel = hiltViewModel()

    val playlists by library.playlists.collectAsState()
    val playlist = playlists.firstOrNull { it.id == playlistId }
    val isFavorites = playlist?.name?.equals(
        SongRepository.FAVORITES_PLAYLIST,
        ignoreCase = true,
    ) == true

    val playlistFlow = remember(playlistId) { library.songsForPlaylist(playlistId) }
    val playlistSongs by playlistFlow.collectAsState(initial = emptyList())

    val artUri = playlistSongs.firstOrNull()
        ?.let { "content://media/external/audio/albumart/${it.albumId}" }
    val dominant by rememberDominantColor(artUri)
    val topColor = dominant ?: Vino700

    val backgroundColor = MaterialTheme.colorScheme.background
    val bottomPadding = PaddingValues(bottom = 32.dp)

    Box(modifier = Modifier.fillMaxSize()) {
        // Zona sólida bajo la cabecera: tapa la imagen de fondo para que
        // títulos y filas tengan contraste suficiente.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.24f to backgroundColor.copy(alpha = 0.92f),
                        0.38f to backgroundColor,
                    ),
                ),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = bottomPadding,
        ) {
            item {
                GradientHeader(
                    topColor = topColor,
                    darkTheme = darkTheme,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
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
                                .size(200.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(listOf(Vino400, Vino700))),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isFavorites) {
                                Icon(
                                    Icons.Filled.Favorite,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(88.dp),
                                )
                            } else {
                                Text(
                                    text = playlist?.name?.take(1) ?: "♪",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = Color.White,
                                )
                            }
                        }

                        Text(
                            text = playlist?.name ?: "Lista",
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
                            text = "${playlist?.songCount ?: 0} canciones",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.padding(top = 4.dp),
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                if (playlistSongs.isNotEmpty()) {
                                    player.playSongs(playlistSongs.shuffled(), 0)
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
                                    if (playlistSongs.isNotEmpty()) {
                                        player.playSongs(playlistSongs, 0)
                                    }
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

            if (playlistSongs.isEmpty()) {
                item {
                    Text(
                        text = if (isFavorites) {
                            "Marca una canción con ❤ y aparecerá aquí automáticamente."
                        } else {
                            "Esta lista está vacía. Añade canciones desde tu biblioteca."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp, start = 32.dp, end = 32.dp),
                    )
                }
            }

            items(playlistSongs.size) { index ->
                val song = playlistSongs[index]
                SongRow(
                    song = song,
                    onClick = { player.playSongListFrom(playlistSongs, song) },
                    onToggleFavorite = { library.toggleFavorite(song.id) },
                )
            }
        }
    }
}
