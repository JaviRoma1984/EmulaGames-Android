package com.emulajuegos.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.emulajuegos.app.data.ConsoleDef
import com.emulajuegos.app.data.GlyphKind
import com.emulajuegos.app.ui.theme.Pal

/**
 * Dibujo sencillo de la consola (portatil vertical u horizontal), pintado con el
 * color de la consola. Sin imagenes: todo son formas.
 */
@Composable
fun ConsoleGlyph(console: ConsoleDef, modifier: Modifier = Modifier, dim: Boolean = false) {
    Canvas(modifier) {
        val alpha = if (dim) 0.4f else 1f
        val body = console.colorStart.copy(alpha = alpha)
        val bodyDark = console.colorEnd.copy(alpha = alpha)
        val ink = Pal.Bg.copy(alpha = 0.92f)
        when (console.glyph) {
            GlyphKind.HANDHELD_PORTRAIT -> drawPortrait(body, bodyDark, ink)
            GlyphKind.HANDHELD_LANDSCAPE -> drawLandscape(body, bodyDark, ink)
            GlyphKind.ARCADE -> drawArcade(body, bodyDark, ink)
        }
    }
}

/** Un mueble de recreativa visto de frente: marquesina, pantalla, panel con palanca y botones, y la moneda. */
private fun DrawScope.drawArcade(body: Color, dark: Color, ink: Color) {
    val s = size.minDimension
    val bw = s * 0.62f
    val bh = s * 1.0f
    val left = (size.width - bw) / 2f
    val top = (size.height - bh) / 2f
    drawRoundRect(body, Offset(left, top), Size(bw, bh), CornerRadius(s * 0.07f))
    // marquesina y pantalla
    drawRoundRect(ink, Offset(left + bw * 0.12f, top + bh * 0.05f), Size(bw * 0.76f, bh * 0.09f), CornerRadius(s * 0.015f))
    drawRoundRect(ink, Offset(left + bw * 0.10f, top + bh * 0.18f), Size(bw * 0.80f, bh * 0.34f), CornerRadius(s * 0.03f))
    drawRect(dark, Offset(left + bw * 0.17f, top + bh * 0.23f), Size(bw * 0.66f, bh * 0.24f))
    // panel de mandos, más ancho que el mueble
    drawRoundRect(dark, Offset(left - bw * 0.07f, top + bh * 0.56f), Size(bw * 1.14f, bh * 0.15f), CornerRadius(s * 0.025f))
    drawCircle(ink, s * 0.032f, Offset(left + bw * 0.24f, top + bh * 0.635f))
    drawCircle(ink, s * 0.032f, Offset(left + bw * 0.62f, top + bh * 0.635f))
    drawCircle(ink, s * 0.032f, Offset(left + bw * 0.80f, top + bh * 0.635f))
    // ranura de la moneda
    drawRoundRect(ink, Offset(left + bw * 0.40f, top + bh * 0.80f), Size(bw * 0.20f, bh * 0.03f), CornerRadius(s * 0.01f))
}

private fun DrawScope.drawPortrait(body: Color, dark: Color, ink: Color) {
    val s = size.minDimension
    val bw = s * 0.64f
    val bh = s * 0.98f
    val left = (size.width - bw) / 2f
    val top = (size.height - bh) / 2f
    drawRoundRect(body, Offset(left, top), Size(bw, bh), CornerRadius(s * 0.09f))
    // marco y pantalla
    drawRoundRect(ink, Offset(left + bw * 0.09f, top + bh * 0.07f), Size(bw * 0.82f, bh * 0.44f), CornerRadius(s * 0.03f))
    drawRect(dark, Offset(left + bw * 0.17f, top + bh * 0.12f), Size(bw * 0.66f, bh * 0.34f))
    // cruceta
    val cx = left + bw * 0.28f
    val cy = top + bh * 0.68f
    val arm = s * 0.045f
    drawRoundRect(ink, Offset(cx - arm * 1.7f, cy - arm * 0.55f), Size(arm * 3.4f, arm * 1.1f), CornerRadius(arm * 0.3f))
    drawRoundRect(ink, Offset(cx - arm * 0.55f, cy - arm * 1.7f), Size(arm * 1.1f, arm * 3.4f), CornerRadius(arm * 0.3f))
    // botones A y B
    drawCircle(ink, s * 0.055f, Offset(left + bw * 0.80f, top + bh * 0.64f))
    drawCircle(ink, s * 0.055f, Offset(left + bw * 0.62f, top + bh * 0.72f))
    // select / start
    drawRoundRect(ink, Offset(left + bw * 0.30f, top + bh * 0.88f), Size(bw * 0.15f, s * 0.025f), CornerRadius(s * 0.012f))
    drawRoundRect(ink, Offset(left + bw * 0.52f, top + bh * 0.88f), Size(bw * 0.15f, s * 0.025f), CornerRadius(s * 0.012f))
}

private fun DrawScope.drawLandscape(body: Color, dark: Color, ink: Color) {
    val s = size.minDimension
    val bw = s * 1.0f
    val bh = s * 0.60f
    val left = (size.width - bw) / 2f
    val top = (size.height - bh) / 2f
    drawRoundRect(body, Offset(left, top), Size(bw, bh), CornerRadius(s * 0.14f))
    drawRoundRect(ink, Offset(left + bw * 0.27f, top + bh * 0.13f), Size(bw * 0.46f, bh * 0.74f), CornerRadius(s * 0.03f))
    drawRect(dark, Offset(left + bw * 0.31f, top + bh * 0.21f), Size(bw * 0.38f, bh * 0.58f))
    val arm = s * 0.04f
    val cx = left + bw * 0.14f
    val cy = top + bh * 0.5f
    drawRoundRect(ink, Offset(cx - arm * 1.6f, cy - arm * 0.5f), Size(arm * 3.2f, arm), CornerRadius(arm * 0.3f))
    drawRoundRect(ink, Offset(cx - arm * 0.5f, cy - arm * 1.6f), Size(arm, arm * 3.2f), CornerRadius(arm * 0.3f))
    drawCircle(ink, s * 0.05f, Offset(left + bw * 0.88f, top + bh * 0.42f))
    drawCircle(ink, s * 0.05f, Offset(left + bw * 0.80f, top + bh * 0.58f))
}
