package com.notch.nplayer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Vino400,
    onPrimary = Color.White,
    primaryContainer = Vino700,
    onPrimaryContainer = Color.White,
    secondary = Vino200,
    onSecondary = Color.Black,
    tertiary = Vino400,
    onTertiary = Color.White,
    background = BlackBase,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceDarkHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainer = NavDark,
    outline = DividerDark,
    outlineVariant = DividerDark,
    error = Color(0xFFEF4444),
    onError = Color.White,
)

private val LightColorScheme = lightColorScheme(
    primary = Vino600,
    onPrimary = Color.White,
    primaryContainer = Borgona,
    onPrimaryContainer = Color.White,
    secondary = Vino600,
    onSecondary = Color.White,
    tertiary = Vino600,
    onTertiary = Color.White,
    background = WhiteBase,
    onBackground = TextPrimaryLight,
    surface = WhiteBase,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainer = SurfaceLight,
    outline = DividerLight,
    outlineVariant = DividerLight,
    inverseSurface = ClaroRedSoft,
    inverseOnSurface = TextPrimaryLight,
    error = Color(0xFFDC2626),
    onError = Color.White,
)

/** Tema principal de N-Player: vino + fade negro (oscuro) / borgoña + fade blanco (claro). */
@Composable
fun NPlayerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = NPlayerTypography,
        content = content,
    )
}

/** Color de arranque del degradado de marca (vino/rojo claro). */
fun brandTopColor(darkTheme: Boolean): Color = if (darkTheme) Vino700 else ClaroRedTop

/** Color de fondo final del fade (negro/blanco). */
fun brandFadeColor(darkTheme: Boolean): Color = if (darkTheme) BlackBase else WhiteBase

/**
 * Degradado vertical de marca: vino arriba → negro (oscuro) y rojo arriba →
 * blanco (claro). El tema claro parte de un rojo vivo que se aclara hasta el
 * blanco puro, manteniendo el texto oscuro legible.
 */
fun brandGradient(darkTheme: Boolean): Brush {
    if (darkTheme) {
        return Brush.verticalGradient(
            0f to Vino700,
            0.45f to Vino800,
            1f to BlackBase,
        )
    }
    return Brush.verticalGradient(
        0f to ClaroRedTop,
        0.18f to ClaroRedMid,
        0.5f to ClaroRedSoft,
        1f to WhiteBase,
    )
}

/**
 * Degradado dinámico para Reproduciendo ahora / detalle: color dominante de la
 * carátula (extraído con Palette) fundiéndose a negro/blanco — patrón Spotify.
 */
fun dynamicGradient(top: Color, darkTheme: Boolean): Brush {
    val end = brandFadeColor(darkTheme)
    val mid = if (darkTheme) {
        Color(red = top.red * 0.45f, green = top.green * 0.45f, blue = top.blue * 0.45f)
    } else {
        Color(
            red = top.red * 0.55f + 0.45f,
            green = top.green * 0.55f + 0.45f,
            blue = top.blue * 0.55f + 0.45f,
        )
    }
    return Brush.verticalGradient(
        0f to top,
        0.5f to mid,
        1f to end,
    )
}
