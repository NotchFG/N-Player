package com.notch.nplayer.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.notch.nplayer.data.local.FolderWithCount
import com.notch.nplayer.data.repository.SongRepository
import com.notch.nplayer.data.local.SongEntity
import com.notch.nplayer.ui.components.SongCover
import com.notch.nplayer.ui.components.SongRow
import com.notch.nplayer.ui.theme.Vino400
import com.notch.nplayer.ui.theme.Vino700
import com.notch.nplayer.ui.viewmodel.LibraryViewModel
import com.notch.nplayer.ui.viewmodel.PlayerViewModel

private val tabs = listOf(
    "Canciones", "Playlists", "Álbumes", "Artistas", "Carpetas", "Omitidos", "Ocultos",
)

/**
 * Tu biblioteca — patrón Spotify: chips de filtro + vistas por tipo.
 * Incluye carpetas (con audios de WhatsApp/notas de voz) y el apartado de ocultos.
 */
@Composable
fun LibraryScreen(
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenFolder: (String) -> Unit = {},
    onSearchOnline: (String) -> Unit = {},
) {
    val library: LibraryViewModel = hiltViewModel()
    val player: PlayerViewModel = hiltViewModel()

    val songs by library.songs.collectAsState()
    val playlists by library.playlists.collectAsState()
    val favorites by library.favorites.collectAsState()
    val folders by library.folders.collectAsState()
    val hiddenSongs by library.hiddenSongs.collectAsState()
    val hiddenFolders by library.hiddenFolders.collectAsState()
    val omittedSongs by library.omittedSongs.collectAsState()

    var selectedTab by remember { mutableStateOf(tabs.first()) }
    var folderToHide by remember { mutableStateOf<FolderWithCount?>(null) }

    val albums = remember(songs) {
        songs.groupBy { it.album }.map { (album, list) -> album to list.first() }
            .sortedBy { it.first }
    }
    val artists = remember(songs) {
        songs.groupBy { it.artist }.map { (artist, list) -> artist to list.size }
            .sortedBy { it.first }
    }
    val songOnlyHidden = remember(hiddenSongs) { hiddenSongs.filter { it.isHidden } }

    // Buscador local: vive aquí (la pestaña Buscar pasó a ser «En línea»).
    var searching by remember { mutableStateOf(false) }
    val query by library.query.collectAsState()
    val searchResults by library.searchResults.collectAsState()
    val trimmedQuery = query.trim()
    val matchedAlbums = remember(albums, trimmedQuery) {
        albums.filter { it.first.contains(trimmedQuery, ignoreCase = true) }
    }
    val matchedArtists = remember(artists, trimmedQuery) {
        artists.filter { it.first.contains(trimmedQuery, ignoreCase = true) }
    }
    val matchedFolders = remember(folders, trimmedQuery) {
        folders.filter { it.folder.contains(trimmedQuery, ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Tu biblioteca",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 12.dp),
                        )
                        IconButton(onClick = {
                            searching = !searching
                            if (!searching) library.onQueryChange("")
                        }) {
                            Icon(
                                imageVector = if (searching) Icons.Filled.Close
                                else Icons.Filled.Search,
                                contentDescription = if (searching) "Cerrar búsqueda"
                                else "Buscar en tu biblioteca",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (searching) {
                        TextField(
                            value = query,
                            onValueChange = library::onQueryChange,
                            placeholder = {
                                Text(
                                    "Buscar en tu biblioteca",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                                unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(tabs.size) { index ->
                                val tab = tabs[index]
                                FilterChip(
                                    selected = tab == selectedTab,
                                    onClick = { selectedTab = tab },
                                    label = { Text(tab) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        labelColor = MaterialTheme.colorScheme.onSurface,
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            if (searching && trimmedQuery.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSearchOnline(trimmedQuery) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Buscar «$trimmedQuery» en línea",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                if (searchResults.isEmpty() && matchedAlbums.isEmpty() &&
                    matchedArtists.isEmpty() && matchedFolders.isEmpty()
                ) {
                    item { EmptyTab("Sin resultados para «$trimmedQuery»") }
                }

                if (searchResults.isNotEmpty()) {
                    item { SectionLabel("Canciones") }
                    items(searchResults.size) { index ->
                        val song = searchResults[index]
                        SongRow(
                            song = song,
                            onClick = { player.playSongListFrom(searchResults, song) },
                            onToggleFavorite = { library.toggleFavorite(song.id) },
                        )
                    }
                }

                if (matchedAlbums.isNotEmpty()) {
                    item { SectionLabel("Álbumes") }
                    items(matchedAlbums.size) { index ->
                        val (album, sample) = matchedAlbums[index]
                        AlbumArtistRow(
                            title = album,
                            subtitle = "${songs.count { it.album == album }} canciones",
                            icon = Icons.Rounded.Album,
                            artSong = sample,
                            onClick = { onOpenAlbum(album) },
                        )
                    }
                }

                if (matchedArtists.isNotEmpty()) {
                    item { SectionLabel("Artistas") }
                    items(matchedArtists.size) { index ->
                        val (artist, count) = matchedArtists[index]
                        AlbumArtistRow(
                            title = artist,
                            subtitle = "$count canciones",
                            icon = Icons.Rounded.Person,
                            artSong = songs.firstOrNull { it.artist == artist },
                            roundArt = true,
                            onClick = { onOpenArtist(artist) },
                        )
                    }
                }

                if (matchedFolders.isNotEmpty()) {
                    item { SectionLabel("Carpetas") }
                    items(matchedFolders.size) { index ->
                        val folder = matchedFolders[index]
                        FolderRow(
                            folder = folder,
                            onClick = { onOpenFolder(folder.folderPath) },
                            onLongClick = { folderToHide = folder },
                        )
                    }
                }
            } else when (selectedTab) {
                "Canciones" -> {
                    if (songs.isEmpty()) {
                        item { EmptyTab("No hay canciones en tu biblioteca") }
                    } else {
                        items(songs.size) { index ->
                            val song = songs[index]
                            SongRow(
                                song = song,
                                onClick = { player.playSongListFrom(songs, song) },
                                onToggleFavorite = { library.toggleFavorite(song.id) },
                            )
                        }
                    }
                }

                "Álbumes" -> {
                    items(albums.size) { index ->
                        val (album, sample) = albums[index]
                        AlbumArtistRow(
                            title = album,
                            subtitle = "${songs.count { it.album == album }} canciones",
                            icon = Icons.Rounded.Album,
                            artSong = sample,
                            onClick = { onOpenAlbum(album) },
                        )
                    }
                }

                "Artistas" -> {
                    items(artists.size) { index ->
                        val (artist, count) = artists[index]
                        val artSong = songs.firstOrNull { it.artist == artist }
                        AlbumArtistRow(
                            title = artist,
                            subtitle = "$count canciones",
                            icon = Icons.Rounded.Person,
                            artSong = artSong,
                            roundArt = true,
                            onClick = { onOpenArtist(artist) },
                        )
                    }
                }

                "Carpetas" -> {
                    if (folders.isEmpty()) {
                        item { EmptyTab("No se encontraron carpetas de audio") }
                    }
                    items(folders.size) { index ->
                        val folder = folders[index]
                        FolderRow(
                            folder = folder,
                            onClick = { onOpenFolder(folder.folderPath) },
                            onLongClick = { folderToHide = folder },
                        )
                    }
                }

                "Playlists" -> {
                    if (playlists.isEmpty()) {
                        item { EmptyTab("Crea tu primera lista de reproducción") }
                    }
                    items(playlists.size) { index ->
                        val playlist = playlists[index]
                        val isFavorites = playlist.name.equals(
                            SongRepository.FAVORITES_PLAYLIST,
                            ignoreCase = true,
                        )
                        AlbumArtistRow(
                            title = playlist.name,
                            subtitle = "${playlist.songCount} canciones",
                            // «Me gusta» lleva corazón en vez del icono genérico de lista.
                            icon = if (isFavorites) Icons.Filled.Favorite
                            else Icons.Rounded.PlaylistPlay,
                            artSong = null,
                            onClick = { onOpenPlaylist(playlist.id) },
                        )
                    }
                }

                "Omitidos" -> {
                    item {
                        Text(
                            text = "Audios de menos de un minuto, notas de voz y descargas " +
                                "que no son canciones. Puedes mostrarlos en la biblioteca.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    if (omittedSongs.isEmpty()) {
                        item { EmptyTab("No hay audios omitidos") }
                    }
                    items(omittedSongs.size) { index ->
                        val song = omittedSongs[index]
                        SongRow(
                            song = song,
                            onClick = { player.playSongListFrom(omittedSongs, song) },
                            onToggleFavorite = { library.toggleFavorite(song.id) },
                            trailing = {
                                TextButton(onClick = {
                                    library.setSongIncluded(song.id, !song.userIncluded)
                                }) {
                                    Text(if (song.userIncluded) "Omitir" else "Mostrar")
                                }
                            },
                        )
                    }
                }

                "Ocultos" -> {
                    if (hiddenFolders.isNotEmpty()) {
                        item { SectionLabel("Carpetas ocultas") }
                        items(hiddenFolders.size) { index ->
                            val folder = hiddenFolders[index]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            Brush.linearGradient(listOf(Vino400, Vino700)),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.folderName.ifBlank { "Carpeta" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Oculta",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { library.unhideFolder(folder.folderPath) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = "Mostrar carpeta",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    item { SectionLabel("Canciones ocultas") }
                    if (songOnlyHidden.isEmpty()) {
                        item { EmptyTab("No hay canciones ocultas") }
                    }
                    items(songOnlyHidden.size) { index ->
                        val song = songOnlyHidden[index]
                        SongRow(
                            song = song,
                            onClick = { player.playSongListFrom(songOnlyHidden, song) },
                            onToggleFavorite = { library.toggleFavorite(song.id) },
                            trailing = {
                                IconButton(onClick = {
                                    library.setSongHidden(song.id, false)
                                }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = "Mostrar canción",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }

        // FAB shuffle estilo Spotify (esquina inferior derecha)
        ExtendedFloatingActionButton(
            onClick = {
                val list = if (selectedTab == "Canciones" && favorites.isNotEmpty()) favorites else songs
                if (list.isNotEmpty()) player.playSongs(list.shuffled(), 0)
            },
            icon = { Icon(Icons.Rounded.Shuffle, contentDescription = null) },
            text = { Text("Aleatorio") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        )
    }

    if (folderToHide != null) {
        val folder = folderToHide!!
        AlertDialog(
            onDismissRequest = { folderToHide = null },
            title = { Text("Ocultar carpeta") },
            text = {
                Text(
                    "«${folder.folder}» dejará de aparecer en la biblioteca, en el buscador " +
                        "y en la cola de reproducción. Podrás recuperarla desde Ocultos.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    library.hideFolder(folder.folderPath, folder.folder)
                    folderToHide = null
                }) { Text("Ocultar") }
            },
            dismissButton = {
                TextButton(onClick = { folderToHide = null }) { Text("Cancelar") }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderRow(
    folder: FolderWithCount,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Brush.linearGradient(listOf(Vino400, Vino700))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.folder.ifBlank { "Carpeta" },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append("${folder.songCount} pista(s)")
                    val others = folder.songCount - folder.musicCount
                    if (others > 0) append(" • $others audio(s) de voz")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onLongClick) {
            Icon(
                imageVector = Icons.Rounded.VisibilityOff,
                contentDescription = "Ocultar carpeta",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 6.dp),
    )
}

@Composable
private fun AlbumArtistRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    artSong: SongEntity?,
    onClick: () -> Unit,
    roundArt: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (artSong != null) {
            SongCover(
                song = artSong,
                size = 56.dp,
                cornerRadius = if (roundArt) 28.dp else 6.dp,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(if (roundArt) CircleShape else RoundedCornerShape(6.dp))
                    .background(Brush.linearGradient(listOf(Vino400, Vino700))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EmptyTab(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 64.dp, start = 32.dp, end = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
