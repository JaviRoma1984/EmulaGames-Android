package com.emulajuegos.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Paleta de la app: fondo casi negro azulado y un acento violeta. */
object Pal {
    val Bg = Color(0xFF0D0F17)
    val Surface = Color(0xFF171A26)
    val SurfaceHigh = Color(0xFF20243A)
    val Outline = Color(0xFF2B3047)
    val Text = Color(0xFFEDEFF7)
    val TextDim = Color(0xFF9AA0B8)
    val Accent = Color(0xFF7C6CFF)
    val Good = Color(0xFF5BD68A)
}

@Composable
fun EmulaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Pal.Accent,
            onPrimary = Color.White,
            secondary = Pal.Accent,
            onSecondary = Color.White,
            background = Pal.Bg,
            onBackground = Pal.Text,
            surface = Pal.Surface,
            onSurface = Pal.Text,
            surfaceVariant = Pal.SurfaceHigh,
            onSurfaceVariant = Pal.TextDim,
            outline = Pal.Outline,
            secondaryContainer = Pal.SurfaceHigh,
            onSecondaryContainer = Pal.Text,
        ),
        content = content,
    )
}
