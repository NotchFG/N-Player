package com.notch.nplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.notch.nplayer.data.local.SongEntity
import com.notch.nplayer.data.online.artworkUri
import com.notch.nplayer.data.online.hasRemoteArtwork
import com.notch.nplayer.data.metadata.Id3Parser
import com.notch.nplayer.data.metadata.LyricLine
import com.notch.nplayer.ui.components.SongActionsSheet
import com.notch.nplayer.ui.components.SongCover
import com.notch.nplayer.ui.theme.Vino400
import com.notch.nplayer.ui.theme.Vino700
import com.notch.nplayer.ui.theme.dynamicGradient
import com.notch.nplayer.ui.util.rememberDominantColor
import com.notch.nplayer.ui.viewmodel.KaraokeViewModel
import com.notch.nplayer.ui.viewmodel.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class NpPanel { NONE, LYRICS, QUEUE, STEMS }

/**
 * Reproduciendo ahora — patrón Spotify/Lark: fondo dinámico con el color de la
 * carátula (Palette) fundiéndose a negro, arte grande, progreso, controles y
 * paneles de letras sincronizadas + cola.
 */
@Composable
fun NowPlayingScreen(
    darkTheme: Boolean,
    onBack: () -> Unit,
    onOpenEqualizer: () -> Unit = {},
) {
    val player: PlayerViewModel = hiltViewModel()
    val library: com.notch.nplayer.ui.viewmodel.LibraryViewModel = hiltViewModel()
    val state by player.state.collectAsState()
    val playbackSpeed by player.playbackSpeed.collectAsState()
    val karaokeVm: KaraokeViewModel = hiltViewModel()
    val karaokeMode by karaokeVm.mode.collectAsState()
    val librarySongs by library.songs.collectAsState()
    // Refleja cambios de favorito en vivo (la BD es la fuente de verdad)
    val song = state.currentSong?.let { current ->
        librarySongs.firstOrNull { it.id == current.id } ?: current
    }

    var panel by remember { mutableStateOf(NpPanel.NONE) }
    var showActions by remember { mutableStateOf(false) }

    val artUri = song?.artworkUri()
    val dominant by rememberDominantColor(artUri)
    val topColor = dominant ?: Vino700

    // ── Letras (se leen del archivo bajo demanda) ──
    var syncedLyrics by remember(song?.id) { mutableStateOf<List<LyricLine>>(emptyList()) }
    var unsyncedLyrics by remember(song?.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(song?.id, song?.path) {
        val current = song
        if (current != null && current.path.isNotBlank()) {
            val tags = withContext(Dispatchers.IO) {
                try {
                    Id3Parser.parse(current.path)
                } catch (_: Exception) {
                    null
                }
            }
            syncedLyrics = tags?.lyricSynced ?: emptyList()
            unsyncedLyrics = tags?.lyricUnsynced
        } else {
            syncedLyrics = emptyList()
            unsyncedLyrics = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(dynamicGradient(topColor, darkTheme)),
    ) {
        if (song == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    "Nada en reproducción",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.8f),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Elige una canción de tu biblioteca",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.6f),
                )
            }
            BackButton(onBack, Modifier.align(Alignment.TopStart))
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            // ── Barra superior ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BackButton(onBack)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "REPRODUCIENDO AHORA",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                    Text(
                        text = song.album,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = {
                    panel = if (panel == NpPanel.STEMS) NpPanel.NONE else NpPanel.STEMS
                }) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = "Separar pistas",
                        tint = Color.White,
                    )
                }
                IconButton(onClick = { showActions = true }) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = "Más opciones",
                        tint = Color.White,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // ── Arte / panel de letras / cola ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                when (panel) {
                    NpPanel.LYRICS -> LyricsPanel(
                        synced = syncedLyrics,
                        unsynced = unsyncedLyrics,
                        positionMs = state.positionMs,
                        darkTheme = darkTheme,
                    )

                    NpPanel.QUEUE -> QueuePanel(
                        queue = state.queue,
                        currentIndex = state.currentIndex,
                        darkTheme = darkTheme,
                        onSeek = player.controller::seekToQueueIndex,
                    )

                    NpPanel.STEMS -> StemsPanel(
                        songTitle = song.title,
                        darkTheme = darkTheme,
                        karaokeVm = karaokeVm,
                    )

                    NpPanel.NONE -> Artwork(song)
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── Título + artista + favorito ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { library.toggleFavorite(song.id) }) {
                    Icon(
                        imageVector = if (song.isFavorite) Icons.Filled.Favorite
                        else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorito",
                        tint = if (song.isFavorite) MaterialTheme.colorScheme.primary
                        else Color.White,
                    )
                }
            }

            // ── Progreso ──
            ProgressSlider(
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                onSeek = player::seekTo,
            )

            // ── Controles principales ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = {
                    player.setShuffle(!state.isShuffle)
                }) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "Aleatorio",
                        tint = if (state.isShuffle) MaterialTheme.colorScheme.primary
                        else Color.White.copy(alpha = 0.7f),
                    )
                }
                IconButton(onClick = player::previous) {
                    Icon(
                        Icons.Rounded.SkipPrevious,
                        contentDescription = "Anterior",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .shadow(8.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = player::togglePlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause
                        else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pausar" else "Reproducir",
                        tint = Color(0xFF121212),
                        modifier = Modifier.size(36.dp),
                    )
                }
                IconButton(onClick = player::next) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        contentDescription = "Siguiente",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }
                IconButton(onClick = player::cycleRepeatMode) {
                    Icon(
                        imageVector = if (state.repeatMode == 2) Icons.Rounded.RepeatOne
                        else Icons.Rounded.Repeat,
                        contentDescription = "Repetir",
                        tint = if (state.repeatMode != 0) MaterialTheme.colorScheme.primary
                        else Color.White.copy(alpha = 0.7f),
                    )
                }
            }

            // ── Fila inferior: EQ · Letras · Cola (patrón Lark) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                BottomAction(
                    icon = { Icon(Icons.Rounded.GraphicEq, null, tint = Color.White.copy(alpha = 0.8f)) },
                    label = "Ecualizador",
                    onClick = onOpenEqualizer,
                )
                BottomAction(
                    icon = {
                        Text(
                            text = "${playbackSpeed}x",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    label = "Velocidad",
                    onClick = {
                        val next = when {
                            playbackSpeed < 0.625f -> 0.75f
                            playbackSpeed < 0.875f -> 1.0f
                            playbackSpeed < 1.125f -> 1.25f
                            playbackSpeed < 1.375f -> 1.5f
                            playbackSpeed < 1.75f -> 2.0f
                            else -> 0.5f
                        }
                        player.setPlaybackSpeed(next)
                    },
                )
                BottomAction(
                    icon = {
                        Icon(
                            Icons.Rounded.Lyrics,
                            null,
                            tint = if (panel == NpPanel.LYRICS) MaterialTheme.colorScheme.primary
                            else Color.White.copy(alpha = 0.8f),
                        )
                    },
                    label = "Letras",
                    onClick = {
                        panel = if (panel == NpPanel.LYRICS) NpPanel.NONE else NpPanel.LYRICS
                    },
                )
                BottomAction(
                    icon = {
                        Icon(
                            Icons.Rounded.QueueMusic,
                            null,
                            tint = if (panel == NpPanel.QUEUE) MaterialTheme.colorScheme.primary
                            else Color.White.copy(alpha = 0.8f),
                        )
                    },
                    label = "Cola",
                    onClick = {
                        panel = if (panel == NpPanel.QUEUE) NpPanel.NONE else NpPanel.QUEUE
                    },
                )
            }
        }
        if (showActions && song != null) {
            SongActionsSheet(
                song = song,
                onDismiss = { showActions = false },
            )
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onBack, modifier = modifier) {
        Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Volver",
            tint = Color.White,
        )
    }
}

@Composable
private fun Artwork(song: SongEntity) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .aspectRatio(1f)
            .shadow(16.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(Vino400, Vino700))),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = if (song.hasRemoteArtwork()) song.artworkUrl
            else com.notch.nplayer.data.artwork.SongArtwork(song.id),
            contentDescription = song.album,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ProgressSlider(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val fraction = if (dragging) dragFraction
    else if (durationMs > 0) positionMs.toFloat() / durationMs else 0f

    Slider(
        value = fraction.coerceIn(0f, 1f),
        onValueChange = {
            dragging = true
            dragFraction = it
        },
        onValueChangeFinished = {
            onSeek((dragFraction * durationMs).toLong())
            dragging = false
        },
        colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = Color.White,
            inactiveTrackColor = Color.White.copy(alpha = 0.3f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = formatTime(positionMs),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.7f),
        )
        Text(
            text = if (durationMs > 0) "-${formatTime(durationMs - positionMs)}" else "0:00",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun LyricsPanel(
    synced: List<LyricLine>,
    unsynced: String?,
    positionMs: Long,
    darkTheme: Boolean,
) {
    val lyricColor = if (darkTheme) Color.White else Color(0xFF1A1A1A)
    when {
        synced.isNotEmpty() -> {
            val currentLine = synced.indexOfLast { it.timeMs <= positionMs }
                .coerceAtLeast(0)
            val listState: LazyListState = rememberLazyListState()

            LaunchedEffect(currentLine) {
                if (currentLine in synced.indices) {
                    listState.animateScrollToItem(
                        (currentLine - 2).coerceAtLeast(0),
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    vertical = 24.dp,
                ),
            ) {
                itemsIndexed(synced) { index, line ->
                    val isCurrent = index == currentLine
                    Text(
                        text = line.text,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = if (isCurrent) FontWeight.ExtraBold
                            else FontWeight.Normal,
                        ),
                        color = if (isCurrent) lyricColor
                        else lyricColor.copy(alpha = 0.45f),
                        textAlign = TextAlign.Start,
                    )
                }
            }
        }

        !unsynced.isNullOrBlank() -> {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                item {
                    Text(
                        text = unsynced,
                        style = MaterialTheme.typography.titleMedium,
                        color = lyricColor.copy(alpha = 0.85f),
                        lineHeight = MaterialTheme.typography.titleLarge.lineHeight,
                    )
                }
            }
        }

        else -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    Icons.Rounded.Lyrics,
                    contentDescription = null,
                    tint = lyricColor.copy(alpha = 0.5f),
                    modifier = Modifier.size(48.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Sin letras para esta canción",
                    style = MaterialTheme.typography.titleSmall,
                    color = lyricColor.copy(alpha = 0.7f),
                )
                Text(
                    text = "Las letras embebidas (ID3 USLT/SYLT) aparecerán aquí",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun QueuePanel(
    queue: List<SongEntity>,
    currentIndex: Int,
    darkTheme: Boolean,
    onSeek: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Cola de reproducción",
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        if (queue.isEmpty()) {
            Text(
                text = "La cola está vacía",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.6f),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(queue) { index, item ->
                    val isCurrent = index == currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isCurrent) Color.White.copy(alpha = 0.12f)
                                else Color.Transparent,
                            )
                            .clickable { onSeek(index) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SongCover(song = item, size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary
                                else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomAction(
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        icon()
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.75f),
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun StemsPanel(
    songTitle: String,
    darkTheme: Boolean,
    karaokeVm: KaraokeViewModel,
) {
    val vocalGain by karaokeVm.vocalGain.collectAsState()
    val drumsGain by karaokeVm.drumsGain.collectAsState()
    val bassGain by karaokeVm.bassGain.collectAsState()
    val guitarGain by karaokeVm.guitarGain.collectAsState()
    val othersGain by karaokeVm.othersGain.collectAsState()

    val items = listOf(
        "Vocales" to (vocalGain to karaokeVm::setVocalGain),
        "Batería" to (drumsGain to karaokeVm::setDrumsGain),
        "Bajo" to (bassGain to karaokeVm::setBassGain),
        "Guitarra" to (guitarGain to karaokeVm::setGuitarGain),
        "Otros" to (othersGain to karaokeVm::setOthersGain),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 12.dp),
    ) {
        Text(
            text = "Separar pistas",
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Text(
            text = songTitle,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Text(
            text = "Ajusta el volumen o silencia cada pista. Los cambios se aplican en tiempo real.",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.6f),
            modifier = Modifier.padding(bottom = 12.dp),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items.size) { index ->
                val (name, pair) = items[index]
                val (gain, setter) = pair
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (gain == 0f) "Silenciado" else "Activo",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (gain == 0f) Color.White.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.primary,
                        )
                        Switch(
                            checked = gain > 0f,
                            onCheckedChange = { checked -> setter(if (checked) 1f else 0f) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }
                    Slider(
                        value = gain,
                        onValueChange = { setter(it) },
                        valueRange = 0f..2f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                        ),
                    )
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
