package com.notch.nplayer.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.notch.nplayer.ui.viewmodel.SettingsViewModel
import java.io.File

private val THEME_OPTIONS = listOf(
    "system" to "Seguir el sistema",
    "dark" to "Oscuro",
    "light" to "Claro",
)

/**
 * Ajustes reales — apariencia (tema system/dark/light + imagen de fondo
 * personalizada), ecualizador, letras y extras.
 */
@Composable
fun SettingsScreen(
    onOpenEqualizer: () -> Unit = {},
) {
    val vm: SettingsViewModel = hiltViewModel()
    val themeMode by vm.themeMode.collectAsState()
    val backgroundImage by vm.backgroundImage.collectAsState()
    val backgroundScrim by vm.backgroundScrim.collectAsState()
    val playbackSpeed by vm.playbackSpeed.collectAsState()
    val sleepTimerMinutes by vm.sleepTimerMinutes.collectAsState()
    val sleepTimerRemainingMs by vm.sleepTimerRemainingMs.collectAsState()

    var lyrics by remember { mutableStateOf(true) }
    var themeSheet by remember { mutableStateOf(false) }
    var aboutSheet by remember { mutableStateOf(false) }
    var speedSheet by remember { mutableStateOf(false) }
    var sleepSheet by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) vm.pickBackgroundImage(uri) }

    val themeLabel = THEME_OPTIONS.firstOrNull { it.first == themeMode }?.second
        ?: "Seguir el sistema"
    val themeIcon = when (themeMode) {
        "dark" -> Icons.Rounded.DarkMode
        "light" -> Icons.Rounded.LightMode
        else -> Icons.Rounded.WbSunny
    }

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
                    text = "Ajustes",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                )
            }
        }

        // ── Apariencia ──
        item { SectionTitle("Apariencia") }

        item {
            SettingRow(
                title = "Tema",
                subtitle = themeLabel,
                icon = themeIcon,
                onClick = { themeSheet = true },
            )
        }

        item {
            SettingRow(
                title = "Imagen de fondo",
                subtitle = if (backgroundImage != null) "Tocar para cambiar • Mantén pulsado para quitar"
                else "Elegir imagen de fondo",
                icon = Icons.Rounded.Image,
                onClick = {
                    imagePicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                onLongClick = {
                    if (backgroundImage != null) vm.clearBackgroundImage()
                },
                trailing = {
                    if (backgroundImage != null) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            AsyncImage(
                                model = File(backgroundImage),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                },
            )
        }

        if (backgroundImage != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Opacidad del fondo",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Ajusta cuánto se oscurece/oscurece la imagen",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val displayValue = if (backgroundScrim < 0f) 0.5f else backgroundScrim
                    Slider(
                        value = displayValue,
                        onValueChange = { vm.setBackgroundScrim(it) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "${(displayValue * 100).toInt()} %",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (backgroundScrim >= 0f) {
                        TextButton(onClick = { vm.setBackgroundScrim(-1f) }) {
                            Text("Usar automático")
                        }
                    }
                }
            }
        }

        // ── Audio ──
        item { SectionTitle("Audio") }

        item {
            SettingRow(
                title = "Ecualizador",
                subtitle = "10 bandas • presets personalizados",
                icon = Icons.Rounded.GraphicEq,
                onClick = onOpenEqualizer,
            )
        }

        item {
            SettingRow(
                title = "Letras",
                subtitle = "Mostrar letras sincronizadas",
                icon = Icons.Rounded.Lyrics,
                isToggle = true,
                checked = lyrics,
                onCheckedChange = { lyrics = it },
            )
        }

        item {
            SettingRow(
                title = "Velocidad de reproducción",
                subtitle = "${playbackSpeed}x",
                icon = Icons.Rounded.GraphicEq,
                onClick = { speedSheet = true },
            )
        }

        item {
            SettingRow(
                title = "Temporizador de sueño",
                subtitle = if (sleepTimerMinutes <= 0) "Apagado"
                else "${sleepTimerRemainingMs / 60000} min restantes",
                icon = Icons.Rounded.Timer,
                onClick = { sleepSheet = true },
            )
        }

        // ── Acerca de ──
        item { SectionTitle("Acerca de") }

        item {
            SettingRow(
                title = "Acerca de N-Player",
                subtitle = "Versión, autor y detalles de la app",
                icon = Icons.Rounded.Info,
                onClick = { aboutSheet = true },
            )
        }
    }

    if (aboutSheet) {
        AboutDialog(onDismiss = { aboutSheet = false })
    }

    // ── Diálogo de velocidad ──
    if (speedSheet) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { speedSheet = false },
            title = { Text("Velocidad de reproducción") },
            text = {
                Column {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.setPlaybackSpeed(speed)
                                    speedSheet = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${speed}x",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (speed == playbackSpeed) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { speedSheet = false }) { Text("Cerrar") }
            },
        )
    }

    // ── Diálogo de temporizador de sueño ──
    if (sleepSheet) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { sleepSheet = false },
            title = { Text("Temporizador de sueño") },
            text = {
                Column {
                    listOf(0, 15, 30, 45, 60).forEach { mins ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.setSleepTimer(mins)
                                    sleepSheet = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (mins == 0) "Apagado" else "$mins minutos",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (mins == sleepTimerMinutes) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { sleepSheet = false }) { Text("Cerrar") }
            },
        )
    }

    // ── Diálogo de tema ──
    if (themeSheet) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { themeSheet = false },
            title = { Text("Tema") },
            text = {
                Column {
                    THEME_OPTIONS.forEach { (value, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.setThemeMode(value)
                                    themeSheet = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = when (value) {
                                    "dark" -> Icons.Rounded.DarkMode
                                    "light" -> Icons.Rounded.LightMode
                                    else -> Icons.Rounded.WbSunny
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(end = 16.dp)
                                    .size(22.dp),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (value == themeMode) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Text(
                    text = "Cerrar",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { themeSheet = false }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            },
        )
    }
}

/** Información de la app: versión, autor y funciones principales. */
@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val versionName = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: "1.0"
    }
    val versionCode = remember {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            PackageInfoCompat.getLongVersionCode(info)
        }.getOrDefault(1L)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
        },
        title = { Text("N-Player") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Versión $versionName (código $versionCode)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Hecho por Notch",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Reproductor de música local, sin anuncios ni conexión.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Coded by Notch",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = "Android ${android.os.Build.VERSION.RELEASE} • ${context.packageName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 6.dp),
    )
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isToggle: Boolean = false,
    checked: Boolean = false,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                enabled = onClick != null,
                onClick = { onClick?.invoke() },
                onLongClick = { onLongClick?.invoke() },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when {
            isToggle -> Switch(
                checked = checked,
                onCheckedChange = { onCheckedChange?.invoke(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                ),
            )
            trailing != null -> trailing()
            onClick != null -> Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
