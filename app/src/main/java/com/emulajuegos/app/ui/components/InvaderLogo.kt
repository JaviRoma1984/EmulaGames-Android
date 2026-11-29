package com.emulajuegos.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/** El invasor de píxeles del logo (Space Invaders, 11 x 8); «#» es un píxel encendido. */
private val INVADER = listOf(
    "..#.....#..",
    "...#...#...",
    "..#######..",
    ".##.###.##.",
    "###########",
    "#.#######.#",
    "#.#.....#.#",
    "...##.##...",
)

private val LogoBackground = Color(0xFF0A0A0A) // casi negro
private val PixelGreen = Color(0xFF0AF70A) // verde vivo
private val GridGreen = Color(0xFF17C617) // las líneas entre píxeles, algo más oscuras

/**
 * El logo de la app: un invasor de píxeles verde vivo, con la rejilla entre píxeles, sobre un cuadrado casi negro de esquinas
 * redondeadas. El icono del escritorio es el mismo dibujo (res/drawable/ic_launcher_foreground.xml).
 */
@Composable
fun InvaderLogo(size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size * 0.326f)
    Canvas(
        modifier
            .size(size)
            .clip(shape)
            .border(1.dp, Color(0x22FFFFFF), shape),
    ) {
        drawRect(LogoBackground)
        val spriteW = this.size.width * 0.84f
        val cell = spriteW / 11f
        val x0 = (this.size.width - spriteW) / 2f
        val y0 = (this.size.height - cell * INVADER.size) / 2f
        val gap = max(0.7f, cell * 0.05f)
        INVADER.forEachIndexed { row, line ->
            line.forEachIndexed { col, ch ->
                if (ch == '#') {
                    val tl = Offset(x0 + col * cell, y0 + row * cell)
                    drawRect(GridGreen, tl, Size(cell, cell))
                    drawRect(PixelGreen, tl + Offset(gap, gap), Size(cell - 2 * gap, cell - 2 * gap))
                }
            }
        }
    }
}
