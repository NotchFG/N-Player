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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.notch.nplayer.ui.components.SongRow
import com.notch.nplayer.ui.theme.GradientHeader
import com.notch.nplayer.ui.theme.Vino400
import com.notch.nplayer.ui.theme.Vino700
import com.notch.nplayer.ui.viewmodel.LibraryViewModel
import com.notch.nplayer.ui.viewmodel.PlayerViewModel

/**
 * Detalle de carpeta: incluye tanto música como audios de WhatsApp, notas de
 * voz y grabaciones. Permite reproducir todo o aleatorio y ocultar la carpeta.
 */
@Composable
fun FolderDetailScreen(
    folderPath: String,
    darkTheme: Boolean,
    onBack: () -> Unit,
) {
    val library: LibraryViewModel = hiltViewModel()
    val player: PlayerViewModel = hiltViewModel()

    val allSongs by library.allSongs.collectAsState()
    val folderSongs = remember(allSongs, folderPath) {
        allSongs.filter { it.folderPath == folderPath }
            .sortedBy { it.title.lowercase() }
    }
    val folderName = remember(folderSongs, folderPath) {
        folderSongs.firstOrNull()?.folder?.takeIf { it.isNotBlank() }
            ?: folderPath.substringAfterLast('/').ifBlank { "Carpeta" }
    }
    val voiceCount = folderSongs.count { it.isVoiceNote }
    var confirmHide by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            GradientHeader(
                topColor = Vino700,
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
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                                tint = Color.White,
                            )
                        }
                        IconButton(onClick = { confirmHide = true }) {
                            Icon(
                                Icons.Rounded.VisibilityOff,
                                contentDescription = "Ocultar carpeta",
                                tint = Color.White,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .size(160.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.linearGradient(listOf(Vino400, Vino700))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(64.dp),
                        )
                    }

                    Text(
                        text = folderName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                    )
                    Text(
                        text = buildString {
                            append("${folderSongs.size} pista(s)")
                            if (voiceCount > 0) append(" • $voiceCount de voz/WhatsApp")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            if (folderSongs.isNotEmpty()) {
                                player.playSongs(folderSongs.shuffled(), 0)
                            }
                        }) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = "Aleatorio",
                                tint = Color.White,
                            )
                        }
                        IconButton(onClick = {
                            if (folderSongs.isNotEmpty()) player.playSongs(folderSongs, 0)
                        }) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = "Reproducir",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }
                }
            }
        }

        items(folderSongs.size) { index ->
            val song = folderSongs[index]
            SongRow(
                song = song,
                onClick = { player.playSongListFrom(folderSongs, song) },
                onToggleFavorite = { library.toggleFavorite(song.id) },
            )
        }
    }

    if (confirmHide) {
        AlertDialog(
            onDismissRequest = { confirmHide = false },
            title = { Text("Ocultar carpeta") },
            text = {
                Text(
                    "«$folderName» dejará de aparecer en la biblioteca, el buscador y la " +
                        "cola de reproducción. Podrás recuperarla desde Biblioteca → Ocultos.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    library.hideFolder(folderPath, folderName)
                    confirmHide = false
                    onBack()
                }) { Text("Ocultar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmHide = false }) { Text("Cancelar") }
            },
        )
    }
}
