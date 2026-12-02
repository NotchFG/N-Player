package com.notch.nplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.notch.nplayer.ui.components.SongRow
import com.notch.nplayer.ui.theme.GradientHeader
import com.notch.nplayer.ui.theme.Vino400
import com.notch.nplayer.ui.theme.Vino700
import com.notch.nplayer.ui.util.rememberDominantColor
import com.notch.nplayer.ui.viewmodel.LibraryViewModel
import com.notch.nplayer.ui.viewmodel.PlayerViewModel

/** Detalle de artista — cabecera dinámica + canciones más reproducidas + todas. */
@Composable
fun ArtistDetailScreen(
    artistName: String,
    darkTheme: Boolean,
    onBack: () -> Unit,
) {
    val library: LibraryViewModel = hiltViewModel()
    val player: PlayerViewModel = hiltViewModel()

    val songs by library.songs.collectAsState()
    val artistSongs = remember(songs, artistName) {
        songs.filter { it.artist == artistName }
    }
    val popular = remember(artistSongs) {
        artistSongs.filter { it.playCount > 0 }
            .sortedByDescending { it.playCount }
            .ifEmpty { artistSongs }
    }
    val sample = artistSongs.firstOrNull()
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
                            .size(180.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Vino400, Vino700))),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sample != null) {
                            AsyncImage(
                                model = artUri,
                                contentDescription = artistName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(180.dp),
                            )
                        } else {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(72.dp),
                            )
                        }
                    }

                    Text(
                        text = artistName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                    )
                    Text(
                        text = "${artistSongs.size} canciones",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 4.dp),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.foundation.layout.Spacer(
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            if (artistSongs.isNotEmpty()) {
                                player.playSongs(artistSongs.shuffled(), 0)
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
                                if (popular.isNotEmpty()) player.playSongs(popular, 0)
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(56.dp),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Reproducir")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Populares",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
            )
        }
        items(popular.take(5).size) { index ->
            val song = popular[index]
            SongRow(
                song = song,
                onClick = { player.playSongListFrom(popular, song) },
                onToggleFavorite = { library.toggleFavorite(song.id) },
            )
        }

        if (artistSongs.size > 5) {
            item {
                Text(
                    text = "Todas las canciones",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp),
                )
            }
            items(artistSongs.size) { index ->
                val song = artistSongs[index]
                SongRow(
                    song = song,
                    onClick = { player.playSongListFrom(artistSongs, song) },
                    onToggleFavorite = { library.toggleFavorite(song.id) },
                )
            }
        }
    }
}
