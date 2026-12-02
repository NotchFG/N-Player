package com.notch.nplayer.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage

/**
 * Fondo global de la app.
 *
 * Orden de capas (patrón observado en Spotify/YTM/Lark):
 * 1. Degradado de marca (vino→negro / borgoña→blanco) o degradado dinámico
 *    con el color dominante de la carátula.
 * 2. Imagen de fondo personalizada del usuario (si existe), recortada a pantalla.
 * 3. Scrim de legibilidad (60% negro en oscuro / 70% blanco en claro).
 *
 * @param backgroundImage fuente para Coil (Uri, String URL, File o drawable).
 * @param dominantColor color extraído con Palette para degradados dinámicos.
 * @param scrimAlpha opacidad del scrim; 0 desactiva (solo degradado).
 */
@Composable
fun AppBackground(
    modifier: Modifier = Modifier,
    darkTheme: Boolean,
    backgroundImage: Any? = null,
    dominantColor: Color? = null,
    scrimAlpha: Float = -1f,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier = modifier.fillMaxSize()) {
        // 1. Degradado base
        val gradient = if (dominantColor != null) {
            dynamicGradient(dominantColor, darkTheme)
        } else {
            brandGradient(darkTheme)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradient),
        )

        // 2. Imagen de fondo personalizada + 3. scrim
        if (backgroundImage != null) {
            AsyncImage(
                model = backgroundImage,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            val resolvedScrim = if (scrimAlpha < 0f) {
                if (darkTheme) 0.60f else 0.35f
            } else {
                scrimAlpha
            }
            if (resolvedScrim > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (darkTheme) Color(0xCC000000).copy(alpha = resolvedScrim)
                            else Color(0xCCFFFFFF).copy(alpha = resolvedScrim),
                        ),
                )
            }
        }

        content()
    }
}

/**
 * Cabecera con degradado dinámico que se funde hacia el fondo de la pantalla
 * (patrón "playlist detail" de Spotify: carátula → color → negro).
 */
@Composable
fun GradientHeader(
    topColor: Color,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    endColor: Color = brandFadeColor(darkTheme),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                0f to topColor,
                0.65f to topColor.copy(alpha = if (darkTheme) 0.35f else 0.35f),
                1f to endColor,
            ),
        ),
        content = content,
    )
}
