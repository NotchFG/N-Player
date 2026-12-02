package com.notch.nplayer.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.notch.nplayer.playback.EqPreset
import com.notch.nplayer.ui.theme.Vino200
import com.notch.nplayer.ui.theme.Vino400
import com.notch.nplayer.ui.theme.Vino700
import com.notch.nplayer.ui.viewmodel.EqualizerViewModel
import kotlin.math.abs

private const val MIN_DB = -15f
private const val MAX_DB = 15f

/**
 * Ecualizador — patrón Lark Player: 10 deslizadores verticales
 * (31 Hz – 16 kHz, ±15 dB), tarjetas de preset por género, graves y
 * virtualizador, más una curva de respuesta en vivo.
 */
@Composable
fun EqualizerScreen(
    darkTheme: Boolean,
    onBack: () -> Unit,
) {
    val vm: EqualizerViewModel = hiltViewModel()
    val state by vm.state.collectAsState()

    val accent = if (darkTheme) Vino400 else Vino700
    val cardColor = if (darkTheme) Color.White.copy(alpha = 0.06f)
    else Color.Black.copy(alpha = 0.05f)
    val labelColor = if (darkTheme) Color.White.copy(alpha = 0.75f)
    else Color.Black.copy(alpha = 0.7f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        // ── Barra superior ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    tint = if (darkTheme) Color.White else MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = "Ecualizador",
                style = MaterialTheme.typography.titleLarge,
                color = if (darkTheme) Color.White else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = vm::reset) {
                Icon(
                    Icons.Rounded.RestartAlt,
                    contentDescription = "Restablecer",
                    tint = if (darkTheme) Color.White.copy(alpha = 0.8f)
                    else MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        // ── Activar / desactivar ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ecualizador activo",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (darkTheme) Color.White else MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "10 bandas • 31 Hz – 16 kHz • ±15 dB",
                    style = MaterialTheme.typography.bodySmall,
                    color = labelColor,
                )
            }
            Switch(
                checked = state.enabled,
                onCheckedChange = vm::setEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accent,
                    uncheckedThumbColor = if (darkTheme) Color.White.copy(alpha = 0.7f)
                    else Color.White,
                    uncheckedTrackColor = if (darkTheme) Color.White.copy(alpha = 0.24f)
                    else Color.Black.copy(alpha = 0.24f),
                ),
            )
        }

        // ── Curva de respuesta ──
        ResponseCurve(
            levels = state.levelsDb,
            enabled = state.enabled,
            accent = accent,
            darkTheme = darkTheme,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        )

        // ── Presets ──
        Text(
            text = "Presets",
            style = MaterialTheme.typography.titleMedium,
            color = if (darkTheme) Color.White else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EqPreset.entries.forEach { preset ->
                val selected = state.presetName == preset.label
                Box(
                    modifier = Modifier
                        .background(
                            brush = if (selected) Brush.horizontalGradient(listOf(Vino700, Vino400))
                            else Brush.horizontalGradient(listOf(cardColor, cardColor)),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) Color.Transparent
                            else if (darkTheme) Color.White.copy(alpha = 0.10f)
                            else Color.Black.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable(onClick = { vm.applyPreset(preset) })
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) Color.White
                        else if (darkTheme) Color.White.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── 10 deslizadores verticales ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            state.levelsDb.forEachIndexed { index, level ->
                VerticalBand(
                    label = state.bandLabels.getOrElse(index) { "?" },
                    levelDb = level,
                    enabled = state.enabled,
                    accent = accent,
                    darkTheme = darkTheme,
                    onLevelChange = { vm.setBandLevel(index, it) },
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // ── Graves / Virtualizador ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            EffectSlider(
                title = "Graves (BassBoost)",
                value = state.bassStrength,
                supported = state.bassSupported,
                accent = accent,
                darkTheme = darkTheme,
                onChange = vm::setBassStrength,
            )
            EffectSlider(
                title = "Virtualizador",
                value = state.virtualizerStrength,
                supported = state.virtualizerSupported,
                accent = accent,
                darkTheme = darkTheme,
                onChange = vm::setVirtualizerStrength,
            )
        }

        Spacer(Modifier.height(28.dp))
    }
}

// ─────────────────────── Deslizador vertical (10 bandas) ───────────────────────

@Composable
private fun VerticalBand(
    label: String,
    levelDb: Float,
    enabled: Boolean,
    accent: Color,
    darkTheme: Boolean,
    onLevelChange: (Float) -> Unit,
) {
    val active = if (enabled) accent
    else if (darkTheme) Color.White.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.35f)
    val trackColor = if (darkTheme) Color.White.copy(alpha = 0.14f)
    else Color.Black.copy(alpha = 0.12f)
    val valueColor = if (darkTheme) Color.White else MaterialTheme.colorScheme.onBackground

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(32.dp),
    ) {
        Text(
            text = formatDb(levelDb),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (abs(levelDb) > 0.05f) active else valueColor.copy(alpha = 0.5f),
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Spacer(Modifier.height(6.dp))
        // Slider horizontal rotado −90° → vertical (el arrastre sigue el giro)
        Box(
            modifier = Modifier
                .width(32.dp)
                .height(190.dp),
            contentAlignment = Alignment.Center,
        ) {
            Slider(
                value = levelDb,
                onValueChange = onLevelChange,
                valueRange = MIN_DB..MAX_DB,
                enabled = enabled,
                modifier = Modifier
                    .requiredWidth(190.dp)
                    .rotate(-90f),
                colors = SliderDefaults.colors(
                    thumbColor = active,
                    activeTrackColor = active,
                    inactiveTrackColor = trackColor,
                    disabledThumbColor = active,
                    disabledActiveTrackColor = active,
                    disabledInactiveTrackColor = trackColor,
                ),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (darkTheme) Color.White.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

// ─────────────────────── Curva de respuesta ───────────────────────

@Composable
private fun ResponseCurve(
    levels: List<Float>,
    enabled: Boolean,
    accent: Color,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val lineColor = if (enabled) accent else if (darkTheme) Color.White.copy(alpha = 0.4f)
    else Color.Black.copy(alpha = 0.35f)
    val gridColor = if (darkTheme) Color.White.copy(alpha = 0.10f)
    else Color.Black.copy(alpha = 0.08f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp)
            .background(
                if (darkTheme) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.04f),
                RoundedCornerShape(14.dp),
            ),
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        // Líneas de rejilla: 0 dB central + ±15 dB
        drawLine(gridColor, Offset(0f, midY), Offset(w, midY), strokeWidth = 2f)
        drawLine(gridColor, Offset(0f, 8f), Offset(w, 8f), strokeWidth = 1f)
        drawLine(gridColor, Offset(0f, h - 8f), Offset(w, h - 8f), strokeWidth = 1f)

        val pts = levels.mapIndexed { i, db ->
            val x = if (levels.size > 1) i * w / (levels.size - 1) else w / 2f
            val norm = (db - MIN_DB) / (MAX_DB - MIN_DB) // 0..1
            Offset(x, h - 8f - norm * (h - 16f))
        }

        if (pts.size >= 2) {
            val path = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) {
                    val p0 = pts[i - 1]
                    val p1 = pts[i]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }
            drawPath(
                path = path,
                color = lineColor.copy(alpha = if (enabled) 0.95f else 0.6f),
                style = Stroke(width = 4f, cap = StrokeCap.Round),
            )
            // Puntos de cada banda
            pts.forEach { p ->
                drawCircle(lineColor, radius = 5f, center = p)
                drawCircle(
                    if (darkTheme) Color(0xFF121212) else Color.White,
                    radius = 2.5f,
                    center = p,
                )
            }
        }
    }
}

// ─────────────────────── Graves / Virtualizador ───────────────────────

@Composable
private fun EffectSlider(
    title: String,
    value: Int,
    supported: Boolean,
    accent: Color,
    darkTheme: Boolean,
    onChange: (Int) -> Unit,
) {
    val labelColor = if (darkTheme) Color.White else MaterialTheme.colorScheme.onBackground
    val trackColor = if (darkTheme) Color.White.copy(alpha = 0.14f)
    else Color.Black.copy(alpha = 0.12f)

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = labelColor,
            )
            Text(
                text = if (supported) "${value / 10}%" else "No disponible",
                style = MaterialTheme.typography.labelMedium,
                color = if (supported) accent else labelColor.copy(alpha = 0.5f),
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt()) },
            valueRange = 0f..1000f,
            enabled = supported,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = trackColor,
                disabledThumbColor = trackColor,
                disabledActiveTrackColor = trackColor,
                disabledInactiveTrackColor = trackColor,
            ),
        )
    }
}

// ─────────────────────── Helpers ───────────────────────

private fun formatDb(level: Float): String =
    if (abs(level) < 0.05f) "0" else "%+.0f".format(level)
