package com.notch.nplayer.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.notch.nplayer.data.local.SongEntity
import com.notch.nplayer.data.metadata.LyricLine
import com.notch.nplayer.ui.viewmodel.KaraokeViewModel
import com.notch.nplayer.ui.viewmodel.LibraryViewModel
import com.notch.nplayer.ui.viewmodel.PlayerViewModel

private fun parseLrc(text: String): List<LyricLine> {
    val regex = Regex("""\[(\d+):(\d+)(?:\.(\d+))?\](.*)""")
    val lines = mutableListOf<LyricLine>()
    text.lines().forEach { line ->
        val m = regex.find(line.trim()) ?: return@forEach
        val min = m.groupValues[1].toLongOrNull() ?: 0
        val sec = m.groupValues[2].toLongOrNull() ?: 0
        val fracStr = m.groupValues[3]
        val frac = if (fracStr.length >= 3) fracStr.take(3).toLongOrNull() ?: 0
        else if (fracStr.length == 2) (fracStr.toLongOrNull() ?: 0) * 10
        else if (fracStr.length == 1) (fracStr.toLongOrNull() ?: 0) * 100
        else 0
        val timeMs = min * 60_000 + sec * 1000 + frac
        val txt = m.groupValues[4].trim()
        if (txt.isNotBlank()) lines.add(LyricLine(timeMs, txt))
    }
    return lines.sortedBy { it.timeMs }
}

@Composable
fun KaraokeScreen(
    darkTheme: Boolean,
    onBack: () -> Unit,
) {
    val karaokeVm: KaraokeViewModel = hiltViewModel()
    val libraryVm: LibraryViewModel = hiltViewModel()
    val player: PlayerViewModel = hiltViewModel()

    val songs by libraryVm.songs.collectAsState()
    val playerState by player.state.collectAsState()
    val lyricsPair by karaokeVm.lyrics.collectAsState()
    val fetchingAll by karaokeVm.fetchingAll.collectAsState()
    val fetchProgress by karaokeVm.fetchAllProgress.collectAsState()
    val fetchCount by karaokeVm.fetchAllCount.collectAsState()
    val vocalGain by karaokeVm.vocalGain.collectAsState()
    val instrumentalGain by karaokeVm.instrumentalGain.collectAsState()

    var selectedSong by remember { mutableStateOf<SongEntity?>(null) }
    var songMenuOpen by remember { mutableStateOf(false) }

    val context = LocalContext.current
    // Karaoke vive fuera del shell de la app: pantalla completa inmersiva,
    // horizontal y sin barras del sistema. Al salir se restaura todo.
    DisposableEffect(Unit) {
        val activity = context as? Activity
        val window = activity?.window
        val previousOrientation = activity?.requestedOrientation
        val controller = window?.let {
            WindowCompat.getInsetsController(it, it.decorView)
        }
        val previousBehavior = controller?.systemBarsBehavior
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            previousBehavior?.let { controller.systemBarsBehavior = it }
            activity?.requestedOrientation =
                previousOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Reinicia el estado de separación al entrar para que las 2 barras
    // actúen de inmediato sobre el audio.
    LaunchedEffect(Unit) {
        karaokeVm.setMode(0)
        karaokeVm.setVocalGain(1f)
        karaokeVm.setInstrumentalGain(1f)
        karaokeVm.setBassGain(1f)
        karaokeVm.setGuitarGain(1f)
        karaokeVm.setDrumsGain(1f)
        karaokeVm.setOthersGain(1f)
    }

    LaunchedEffect(selectedSong) {
        selectedSong?.let { karaokeVm.loadLyrics(it) }
    }
    LaunchedEffect(playerState.currentSong) {
        if (selectedSong == null && playerState.currentSong != null) {
            selectedSong = playerState.currentSong
        }
    }

    val syncedLines = remember(lyricsPair.first) {
        lyricsPair.first?.let { parseLrc(it) } ?: emptyList()
    }
    val plainLyrics = lyricsPair.second
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF08060D), Color(0xFF1A0F2E), Color(0xFF08060D)),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Text(
                text = "Karaoke",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { songMenuOpen = true }) {
                Icon(Icons.Rounded.Mic, contentDescription = "Elegir canción", tint = Color.White)
            }
            DropdownMenu(expanded = songMenuOpen, onDismissRequest = { songMenuOpen = false }) {
                songs.take(50).forEach { s ->
                    DropdownMenuItem(
                        text = { Text("${s.title} — ${s.artist}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = {
                            songMenuOpen = false
                            selectedSong = s
                            player.playSongs(listOf(s), 0)
                        },
                    )
                }
            }
            IconButton(onClick = { karaokeVm.fetchAll(songs) }, enabled = !fetchingAll) {
                Icon(Icons.Rounded.Download, contentDescription = "Descargar letras", tint = Color.White)
            }
        }

        if (fetchingAll) {
            LinearProgressIndicator(progress = { fetchProgress }, modifier = Modifier.fillMaxWidth())
        }

        val song = selectedSong
        if (song == null) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("Selecciona una canción", color = Color.White.copy(alpha = 0.6f))
            }
        } else if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Letras con progreso a la izquierda
                LyricsView(
                    syncedLines = syncedLines,
                    plainLyrics = plainLyrics,
                    positionMs = playerState.positionMs,
                    durationMs = playerState.durationMs,
                    modifier = Modifier.weight(1.7f).fillMaxHeight(),
                )
                // Separación + canción a la derecha
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KaraokeMixer(
                        vocalGain = vocalGain,
                        instrumentalGain = instrumentalGain,
                        onVocal = karaokeVm::setVocalGain,
                        onInstrumental = karaokeVm::setInstrumentalGain,
                    )
                    SongHeader(song)
                    if (fetchCount > 0) {
                        Text(
                            "Letras descargadas: $fetchCount",
                            color = Color.White.copy(alpha = 0.5f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LyricsView(
                    syncedLines = syncedLines,
                    plainLyrics = plainLyrics,
                    positionMs = playerState.positionMs,
                    durationMs = playerState.durationMs,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
                KaraokeMixer(
                    vocalGain = vocalGain,
                    instrumentalGain = instrumentalGain,
                    onVocal = karaokeVm::setVocalGain,
                    onInstrumental = karaokeVm::setInstrumentalGain,
                )
                SongHeader(song)
            }
        }
    }
    }
}

@Composable
private fun SongHeader(song: SongEntity) {
    Text(
        text = "${song.title} — ${song.artist}",
        style = MaterialTheme.typography.titleMedium,
        color = Color.White,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun KaraokeMixer(
    vocalGain: Float,
    instrumentalGain: Float,
    onVocal: (Float) -> Unit,
    onInstrumental: (Float) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.10f)),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            MixerRow(label = "Voces", gain = vocalGain, onChange = onVocal)
            MixerRow(label = "Pista", gain = instrumentalGain, onChange = onInstrumental)
        }
    }
}

@Composable
private fun MixerRow(
    label: String,
    gain: Float,
    onChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            modifier = Modifier.width(56.dp),
        )
        IconButton(onClick = { onChange(if (gain > 0f) 0f else 1f) }) {
            Icon(
                if (gain == 0f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                contentDescription = if (gain == 0f) "Activar $label" else "Silenciar $label",
                tint = Color.White,
            )
        }
        Slider(
            value = gain,
            onValueChange = onChange,
            valueRange = 0f..2f,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LyricsView(
    syncedLines: List<LyricLine>,
    plainLyrics: String?,
    positionMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        val progress = if (durationMs > 0) {
            (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
        } else 0f
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = Color.White.copy(alpha = 0.15f),
        )
        Spacer(Modifier.height(8.dp))

        if (syncedLines.isNotEmpty()) {
            val listState = rememberLazyListState()
            val activeIndex = syncedLines.indexOfLast { it.timeMs <= positionMs }.coerceAtLeast(0)
            LaunchedEffect(activeIndex) {
                listState.animateScrollToItem(activeIndex)
            }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(syncedLines) { line ->
                    val active = positionMs in line.timeMs..(line.timeMs + 4000)
                    val lineProgress = if (active) {
                        ((positionMs - line.timeMs).toFloat() / 4000f).coerceIn(0f, 1f)
                    } else 0f
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (active) Color(0xFFFFD700) else Color.White.copy(alpha = 0.6f),
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        )
                        if (active) {
                            Spacer(Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(1.dp)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(lineProgress)
                                        .height(2.dp)
                                        .background(Color(0xFFFFD700), RoundedCornerShape(1.dp)),
                                )
                            }
                        }
                    }
                }
            }
        } else if (!plainLyrics.isNullOrBlank()) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(plainLyrics.lines()) { l ->
                    Text(
                        text = l,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.padding(8.dp),
                    )
                    Text(
                        "Sin letras. Usa el botón de descarga.",
                        color = Color.White.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}