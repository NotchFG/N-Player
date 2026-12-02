package com.notch.nplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.notch.nplayer.data.local.SongEntity
import com.notch.nplayer.data.repository.ScanState
import com.notch.nplayer.ui.components.SectionHeader
import com.notch.nplayer.ui.components.SongCover
import com.notch.nplayer.ui.components.SongRow
import com.notch.nplayer.ui.theme.Vino400
import com.notch.nplayer.ui.theme.Vino700
import com.notch.nplayer.ui.viewmodel.LibraryViewModel
import com.notch.nplayer.ui.viewmodel.PlayerViewModel

/**
 * Inicio — patrón Spotify: encabezado + carruseles de accesos rápidos +
 * lista de canciones. Todo con datos reales de la biblioteca local.
 */
@Composable
fun HomeScreen(
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val library: LibraryViewModel = hiltViewModel()
    val player: PlayerViewModel = hiltViewModel()

    val songs by library.songs.collectAsState()
    val recentlyAdded by library.recentlyAdded.collectAsState()
    val mostPlayed by library.mostPlayed.collectAsState()
    val scanState by library.scanState.collectAsState()

    val albums = songs.groupBy { it.album }.values
        .map { albumSongs -> albumSongs.first() }
        .sortedBy { it.album }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = "Inicio",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (scanState is ScanState.Scanning) {
                    val progress = (scanState as ScanState.Scanning).progress
                    Column(modifier = Modifier.padding(top = 8.dp)) {
                        Text(
                            text = "Escaneando biblioteca… ${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }
            }
        }

        // ── Estado vacío ──
        if (songs.isEmpty() && scanState !is ScanState.Scanning) {
            item {
                EmptyLibrary(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 64.dp),
                    onRescan = { library.refresh() },
                )
            }
        }

        // ── Carrusel: Recién añadidos ──
        if (recentlyAdded.isNotEmpty()) {
            item {
                SectionHeader("Recién añadidos")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(recentlyAdded.take(12), key = { it.id }) { song ->
                        QuickSongCard(
                            song = song,
                            onClick = {
                                player.playSongListFrom(recentlyAdded, song)
                            },
                        )
                    }
                }
            }
        }

        // ── Carrusel: Más reproducidos ──
        if (mostPlayed.isNotEmpty()) {
            item {
                SectionHeader("Más reproducidos")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(mostPlayed.take(12), key = { it.id }) { song ->
                        QuickSongCard(
                            song = song,
                            onClick = {
                                player.playSongListFrom(mostPlayed, song)
                            },
                        )
                    }
                }
            }
        }

        // ── Carrusel: Álbumes ──
        if (albums.isNotEmpty()) {
            item {
                SectionHeader("Álbumes", actionLabel = "Ver todo", onAction = null)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(albums.take(12), key = { it.id }) { album ->
                        AlbumCard(
                            album = album,
                            onClick = { onOpenAlbum(album.album) },
                        )
                    }
                }
            }
        }

        // ── Todas las canciones ──
        if (songs.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 24.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Todas las canciones",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { player.playSongs(songs, 0) }) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = "Reproducir todo",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(onClick = { player.playSongs(songs.shuffled(), 0) }) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = "Aleatorio",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            items(songs, key = { it.id }) { song ->
                SongRow(
                    song = song,
                    onClick = { player.playSongListFrom(songs, song) },
                    onToggleFavorite = { library.toggleFavorite(song.id) },
                )
            }
        }
    }
}

@Composable
private fun QuickSongCard(song: SongEntity, onClick: () -> Unit) {
    Column(modifier = Modifier.width(140.dp).clickable(onClick = onClick)) {
        SongCover(song = song, size = 140.dp, cornerRadius = 8.dp)
        Text(
            text = song.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = song.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AlbumCard(album: SongEntity, onClick: () -> Unit) {
    Column(modifier = Modifier.width(140.dp).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .size(140.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.linearGradient(listOf(Vino400, Vino700))),
            contentAlignment = Alignment.Center,
        ) {
            val painter = rememberAlbumArt(album)
            if (painter != null) {
                AsyncImage(
                    model = painter,
                    contentDescription = album.album,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(140.dp),
                )
            } else {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(48.dp),
                )
            }
        }
        Text(
            text = album.album,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = album.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun rememberAlbumArt(album: SongEntity): String =
    "content://media/external/audio/albumart/${album.albumId}"

@Composable
private fun EmptyLibrary(modifier: Modifier = Modifier, onRescan: () -> Unit) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp),
        )
        Text(
            text = "No encontramos música en tu dispositivo",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Asegúrate de tener archivos de audio descargados y concede el permiso de lectura.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onRescan) {
            Text("Escanear de nuevo", color = MaterialTheme.colorScheme.primary)
        }
    }
}
