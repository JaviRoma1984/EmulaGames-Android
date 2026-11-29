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
            GlyphKind.PSP -> drawPsp(body, bodyDark, ink)
            GlyphKind.PS1 -> drawPs1(body, bodyDark, ink)
            GlyphKind.PS2 -> drawPs2(body, bodyDark, ink)
        }
    }
}

/** La PlayStation: caja baja y ancha con la tapa redonda del disco, los dos botones de delante y las dos ranuras de mando. */
private fun DrawScope.drawPs1(body: Color, dark: Color, ink: Color) {
    val s = size.minDimension
    val bw = s * 1.0f
    val bh = s * 0.52f
    val left = (size.width - bw) / 2f
    val top = (size.height - bh) / 2f
    drawRoundRect(body, Offset(left, top), Size(bw, bh), CornerRadius(s * 0.07f))
    // tapa del disco: un círculo hundido
    val c = Offset(left + bw * 0.5f, top + bh * 0.42f)
    drawCircle(dark, s * 0.20f, c)
    drawCircle(ink, s * 0.17f, c)
    drawCircle(body, s * 0.05f, c)
    // los dos botones de delante y las ranuras de los mandos
    drawRoundRect(ink, Offset(left + bw * 0.10f, top + bh * 0.80f), Size(bw * 0.14f, bh * 0.10f), CornerRadius(s * 0.015f))
    drawRoundRect(ink, Offset(left + bw * 0.28f, top + bh * 0.80f), Size(bw * 0.14f, bh * 0.10f), CornerRadius(s * 0.015f))
    drawRoundRect(ink, Offset(left + bw * 0.58f, top + bh * 0.82f), Size(bw * 0.14f, bh * 0.08f), CornerRadius(s * 0.015f))
    drawRoundRect(ink, Offset(left + bw * 0.76f, top + bh * 0.82f), Size(bw * 0.14f, bh * 0.08f), CornerRadius(s * 0.015f))
}

/** La PlayStation 2: caja alta y estrecha, de pie, con la bandeja del disco y el botón redondo. */
private fun DrawScope.drawPs2(body: Color, dark: Color, ink: Color) {
    val s = size.minDimension
    val bw = s * 0.46f
    val bh = s * 1.0f
    val left = (size.width - bw) / 2f
    val top = (size.height - bh) / 2f
    drawRoundRect(body, Offset(left, top), Size(bw, bh), CornerRadius(s * 0.05f))
    // franja con la bandeja del disco
    drawRoundRect(dark, Offset(left + bw * 0.12f, top + bh * 0.10f), Size(bw * 0.76f, bh * 0.30f), CornerRadius(s * 0.02f))
    drawRoundRect(ink, Offset(left + bw * 0.20f, top + bh * 0.22f), Size(bw * 0.60f, bh * 0.05f), CornerRadius(s * 0.01f))
    // botón redondo y la luz
    drawCircle(ink, s * 0.045f, Offset(left + bw * 0.5f, top + bh * 0.55f))
    drawRoundRect(ink, Offset(left + bw * 0.25f, top + bh * 0.70f), Size(bw * 0.50f, bh * 0.025f), CornerRadius(s * 0.01f))
    drawRoundRect(ink, Offset(left + bw * 0.25f, top + bh * 0.78f), Size(bw * 0.50f, bh * 0.025f), CornerRadius(s * 0.01f))
}

/** La PSP: cuerpo alargado con la pantalla ancha en el medio, cruceta y palanca a la izquierda y cuatro botones a la derecha. */
private fun DrawScope.drawPsp(body: Color, dark: Color, ink: Color) {
    val s = size.minDimension
    val bw = s * 1.0f
    val bh = s * 0.50f
    val left = (size.width - bw) / 2f
    val top = (size.height - bh) / 2f
    drawRoundRect(body, Offset(left, top), Size(bw, bh), CornerRadius(s * 0.12f))
    // pantalla ancha
    drawRoundRect(ink, Offset(left + bw * 0.22f, top + bh * 0.10f), Size(bw * 0.56f, bh * 0.80f), CornerRadius(s * 0.03f))
    drawRect(dark, Offset(left + bw * 0.245f, top + bh * 0.19f), Size(bw * 0.51f, bh * 0.62f))
    // cruceta y, debajo, la palanca
    val arm = s * 0.032f
    val cx = left + bw * 0.115f
    val cy = top + bh * 0.33f
    drawRoundRect(ink, Offset(cx - arm * 1.6f, cy - arm * 0.5f), Size(arm * 3.2f, arm), CornerRadius(arm * 0.3f))
    drawRoundRect(ink, Offset(cx - arm * 0.5f, cy - arm * 1.6f), Size(arm, arm * 3.2f), CornerRadius(arm * 0.3f))
    drawCircle(ink, s * 0.034f, Offset(cx, top + bh * 0.76f))
    // los cuatro botones en rombo
    val bx = left + bw * 0.885f
    val by = top + bh * 0.42f
    val d = s * 0.045f
    val r = s * 0.024f
    drawCircle(ink, r, Offset(bx, by - d))
    drawCircle(ink, r, Offset(bx, by + d))
    drawCircle(ink, r, Offset(bx - d, by))
    drawCircle(ink, r, Offset(bx + d, by))
    // select / start
    drawRoundRect(ink, Offset(left + bw * 0.80f, top + bh * 0.80f), Size(bw * 0.06f, s * 0.018f), CornerRadius(s * 0.009f))
    drawRoundRect(ink, Offset(left + bw * 0.88f, top + bh * 0.80f), Size(bw * 0.06f, s * 0.018f), CornerRadius(s * 0.009f))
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
