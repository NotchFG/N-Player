package com.notch.nplayer.ui.components

import android.app.Activity
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.notch.nplayer.data.local.SongEntity
import com.notch.nplayer.ui.util.shareSong
import com.notch.nplayer.ui.viewmodel.LibraryViewModel

/**
 * Hoja de acciones al mantener pulsada una canción: añadir a playlist,
 * compartir, ocultar/mostrar y eliminar el archivo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongActionsSheet(
    song: SongEntity,
    onDismiss: () -> Unit,
) {
    val library: LibraryViewModel = hiltViewModel()
    val playlists by library.playlists.collectAsState()
    val context = LocalContext.current

    var showPlaylistPicker by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) library.deleteSong(song)
    }

    fun requestDelete() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val pending = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    listOf(Uri.parse(song.uri)),
                )
                deleteLauncher.launch(
                    IntentSenderRequest.Builder(pending.intentSender).build(),
                )
            } catch (_: Exception) {
                library.deleteSong(song)
            }
        } else {
            library.deleteSong(song)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(song)

        if (showPlaylistPicker) {
            Text(
                text = "Añadir a una lista",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            playlists.forEach { playlist ->
                SheetAction(
                    icon = Icons.Rounded.PlaylistAdd,
                    label = playlist.name,
                    subtitle = "${playlist.songCount} canciones",
                    onClick = {
                        library.addToPlaylist(playlist.id, song.id)
                        onDismiss()
                    },
                )
            }
            SheetAction(
                icon = Icons.Rounded.Add,
                label = "Nueva lista de reproducción",
                onClick = { showCreateDialog = true },
            )
        } else {
            SheetAction(
                icon = Icons.Rounded.PlaylistAdd,
                label = "Añadir a lista de reproducción",
                onClick = { showPlaylistPicker = true },
            )
            SheetAction(
                icon = Icons.Rounded.Share,
                label = "Compartir",
                onClick = {
                    shareSong(context, song)
                    onDismiss()
                },
            )
            SheetAction(
                icon = if (song.isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                label = if (song.isHidden) "Quitar de ocultos" else "Ocultar canción",
                subtitle = if (song.isHidden) null else "No volverá a aparecer en las listas",
                onClick = {
                    library.setSongHidden(song.id, !song.isHidden)
                    onDismiss()
                },
            )
            // Las pistas que solo existen en línea no se pueden eliminar del dispositivo.
            if (song.isLocal) {
                SheetAction(
                    icon = Icons.Rounded.Delete,
                    label = "Eliminar del dispositivo",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = { showDeleteConfirm = true },
                )
            }
        }

        androidx.compose.foundation.layout.Spacer(
            modifier = Modifier.padding(bottom = 24.dp),
        )
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Nueva lista") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    singleLine = true,
                    label = { Text("Nombre") },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newPlaylistName.isNotBlank(),
                    onClick = {
                        library.createPlaylist(newPlaylistName.trim()) { id ->
                            library.addToPlaylist(id, song.id)
                        }
                        showCreateDialog = false
                        onDismiss()
                    },
                ) { Text("Crear") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancelar") }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar archivo") },
            text = {
                Text(
                    "Se borrará «${song.title}» del almacenamiento del dispositivo. " +
                        "Esta acción no se puede deshacer.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDismiss()
                    requestDelete()
                }) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun SheetHeader(song: SongEntity) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SongCover(song = song, size = 48.dp)
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
}

@Composable
private fun SheetAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (tint == MaterialTheme.colorScheme.onSurface) {
                MaterialTheme.colorScheme.primary
            } else {
                tint
            },
            modifier = Modifier.size(24.dp),
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = tint,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
