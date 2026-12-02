package com.notch.nplayer.ui

import android.net.Uri
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.notch.nplayer.ui.components.MiniPlayer
import com.notch.nplayer.ui.screens.AlbumDetailScreen
import com.notch.nplayer.ui.screens.ArtistDetailScreen
import com.notch.nplayer.ui.screens.EqualizerScreen
import com.notch.nplayer.ui.screens.FolderDetailScreen
import com.notch.nplayer.ui.screens.HomeScreen
import com.notch.nplayer.ui.screens.KaraokeScreen
import com.notch.nplayer.ui.screens.LibraryScreen
import com.notch.nplayer.ui.screens.NowPlayingScreen
import com.notch.nplayer.ui.screens.PlaylistDetailScreen
import com.notch.nplayer.ui.screens.SettingsScreen
import com.notch.nplayer.ui.theme.AppBackground
import com.notch.nplayer.ui.theme.NavDark
import com.notch.nplayer.ui.theme.TextSecondaryDark
import com.notch.nplayer.ui.theme.TextSecondaryLight
import com.notch.nplayer.ui.viewmodel.PlayerViewModel

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: @Composable () -> Unit,
    val unselectedIcon: @Composable () -> Unit,
)

private val bottomTabs = listOf(
    BottomTab("home", "Inicio",
        { Icon(Icons.Filled.Home, contentDescription = null) },
        { Icon(Icons.Outlined.Home, contentDescription = null) }),
    BottomTab("library", "Biblioteca",
        { Icon(Icons.Rounded.LibraryMusic, contentDescription = null) },
        { Icon(Icons.Rounded.QueueMusic, contentDescription = null) }),
    BottomTab("karaoke", "Karaoke",
        { Icon(Icons.Rounded.Mic, contentDescription = null) },
        { Icon(Icons.Rounded.Mic, contentDescription = null) }),
    BottomTab("settings", "Ajustes",
        { Icon(Icons.Filled.Settings, contentDescription = null) },
        { Icon(Icons.Outlined.Settings, contentDescription = null) }),
)

/**
 * Raíz de N-Player: fondo global + NavHost + mini player + navegación inferior
 * de 4 pestañas (patrón YouTube Music adaptado a app local).
 *
 * @param darkTheme tema resuelto por MainActivity (system/dark/light de Ajustes).
 * @param backgroundImage ruta interna de la imagen de fondo elegida por el usuario.
 */
@Composable
fun NPlayerRoot(
    darkTheme: Boolean = isSystemInDarkTheme(),
    backgroundImage: String? = null,
    backgroundScrim: Float = -1f,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val player: PlayerViewModel = hiltViewModel()
    val playerState by player.state.collectAsState()

    fun openAlbum(album: String) {
        navController.navigate("album/${Uri.encode(album)}")
    }

    fun openArtist(artist: String) {
        navController.navigate("artist/${Uri.encode(artist)}")
    }

    // Karaoke es una interfaz independiente: sin mini player ni navegación inferior.
    val showBottomBar = currentRoute != "nowplaying" && currentRoute != "karaoke"

    AppBackground(darkTheme = darkTheme, backgroundImage = backgroundImage, scrimAlpha = backgroundScrim) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                if (showBottomBar) {
                    Column {
                        MiniPlayer(
                            state = playerState,
                            darkTheme = darkTheme,
                            onOpenNowPlaying = {
                                navController.navigate("nowplaying")
                            },
                            onTogglePlayPause = player::togglePlayPause,
                            onNext = player::next,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .background(
                                    Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        1f to (if (darkTheme) NavDark else Color.White).copy(alpha = 0.6f),
                                    ),
                                ),
                        )
                        NavigationBar(
                            containerColor = if (darkTheme) NavDark.copy(alpha = 0.72f)
                            else Color.White.copy(alpha = 0.72f),
                            tonalElevation = 0.dp,
                        ) {
                            val selectedColor = if (darkTheme) Color.White else Color(0xFF121212)
                            val unselectedColor =
                                if (darkTheme) TextSecondaryDark else TextSecondaryLight
                            bottomTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        if (selected) tab.selectedIcon() else tab.unselectedIcon()
                                    },
                                    label = {
                                        Text(tab.label, style = MaterialTheme.typography.labelMedium)
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = selectedColor,
                                        selectedTextColor = selectedColor,
                                        unselectedIconColor = unselectedColor,
                                        unselectedTextColor = unselectedColor,
                                        indicatorColor = Color.Transparent,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier.padding(innerPadding),
            ) {
                composable("home") {
                    HomeScreen(
                        onOpenAlbum = ::openAlbum,
                        onOpenArtist = ::openArtist,
                    )
                }
                composable("library") {
                    LibraryScreen(
                        onOpenAlbum = ::openAlbum,
                        onOpenArtist = ::openArtist,
                        onOpenPlaylist = { id -> navController.navigate("playlist/$id") },
                        onOpenFolder = { path ->
                            navController.navigate("folder/${Uri.encode(path)}")
                        },
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        onOpenEqualizer = { navController.navigate("equalizer") },
                    )
                }

                composable("karaoke") {
                    KaraokeScreen(
                        darkTheme = darkTheme,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable("equalizer") {
                    EqualizerScreen(
                        darkTheme = darkTheme,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable("nowplaying") {
                    NowPlayingScreen(
                        darkTheme = darkTheme,
                        onBack = { navController.popBackStack() },
                        onOpenEqualizer = { navController.navigate("equalizer") },
                    )
                }

                composable(
                    route = "album/{albumName}",
                    arguments = listOf(navArgument("albumName") { type = NavType.StringType }),
                ) { entry ->
                    val name = Uri.decode(entry.arguments?.getString("albumName") ?: "")
                    AlbumDetailScreen(
                        albumName = name,
                        darkTheme = darkTheme,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = "artist/{artistName}",
                    arguments = listOf(navArgument("artistName") { type = NavType.StringType }),
                ) { entry ->
                    val name = Uri.decode(entry.arguments?.getString("artistName") ?: "")
                    ArtistDetailScreen(
                        artistName = name,
                        darkTheme = darkTheme,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = "folder/{folderPath}",
                    arguments = listOf(navArgument("folderPath") { type = NavType.StringType }),
                ) { entry ->
                    val path = Uri.decode(entry.arguments?.getString("folderPath") ?: "")
                    FolderDetailScreen(
                        folderPath = path,
                        darkTheme = darkTheme,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = "playlist/{playlistId}",
                    arguments = listOf(navArgument("playlistId") { type = NavType.LongType }),
                ) { entry ->
                    val id = entry.arguments?.getLong("playlistId") ?: -1L
                    PlaylistDetailScreen(
                        playlistId = id,
                        darkTheme = darkTheme,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
