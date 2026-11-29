package com.emulajuegos.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
            GlyphKind.PS1 -> drawPs1(alpha)
        }
    }
}

/** Un trapecio horizontal: borde de atrás más estrecho (en perspectiva) y borde de delante a todo el ancho. */
private fun DrawScope.trapezoid(left: Float, top: Float, width: Float, height: Float, backInset: Float): Path =
    Path().apply {
        moveTo(left + backInset, top)
        lineTo(left + width - backInset, top)
        lineTo(left + width, top + height)
        lineTo(left, top + height)
        close()
    }

/**
 * La PlayStation, vista desde arriba y de lado: caja gris baja y ancha, con la tapa redonda del disco (una elipse)
 * en la cara de arriba y, delante, los dos puertos de mando, las dos ranuras de tarjeta de memoria y la luz.
 * Lleva sus propios colores (el gris de la consola): [a] es la transparencia de las tarjetas bloqueadas.
 */
private fun DrawScope.drawPs1(a: Float) {
    val s = size.minDimension
    val w = s * 1.0f
    val topH = s * 0.30f
    val frontH = s * 0.23f
    val left = (size.width - w) / 2f
    val top = (size.height - (topH + frontH)) / 2f
    val frontTop = top + topH
    val topFace = Color(0xFFD9DCE6).copy(alpha = a)
    val frontFace = Color(0xFFB4B8C7).copy(alpha = a)
    val ringDark = Color(0xFF8B90A3).copy(alpha = a)
    val lid = Color(0xFFC9CCD8).copy(alpha = a)
    val hole = Color(0xFF2B2F3F).copy(alpha = a)
    val line = Color(0xFF7D8296).copy(alpha = a)

    // cara de arriba (trapecio) y cara de delante
    drawPath(trapezoid(left, top, w, topH, s * 0.10f), topFace)
    drawRoundRect(frontFace, Offset(left, frontTop), Size(w, frontH), CornerRadius(s * 0.035f))
    drawLine(line, Offset(left, frontTop), Offset(left + w, frontTop), s * 0.012f)

    // tapa del disco: una elipse hundida con la tapa y, en el medio, el eje
    val c = Offset(left + w * 0.5f, top + topH * 0.52f)
    drawOval(ringDark, Offset(c.x - w * 0.275f, c.y - topH * 0.40f), Size(w * 0.55f, topH * 0.80f))
    drawOval(lid, Offset(c.x - w * 0.235f, c.y - topH * 0.33f), Size(w * 0.47f, topH * 0.66f))
    drawOval(ringDark, Offset(c.x - w * 0.06f, c.y - topH * 0.10f), Size(w * 0.12f, topH * 0.20f))
    // los dos botones de arriba (abrir y reiniciar), a la izquierda de la tapa
    drawRoundRect(ringDark, Offset(left + w * 0.10f, top + topH * 0.58f), Size(w * 0.075f, topH * 0.17f), CornerRadius(s * 0.01f))
    drawRoundRect(ringDark, Offset(left + w * 0.10f, top + topH * 0.30f), Size(w * 0.075f, topH * 0.17f), CornerRadius(s * 0.01f))

    // delante: dos puertos de mando, dos ranuras de tarjeta de memoria y la luz de encendido
    val py = frontTop + frontH * 0.30f
    drawRoundRect(hole, Offset(left + w * 0.07f, py), Size(w * 0.17f, frontH * 0.42f), CornerRadius(s * 0.012f))
    drawRoundRect(hole, Offset(left + w * 0.28f, py), Size(w * 0.17f, frontH * 0.42f), CornerRadius(s * 0.012f))
    drawRoundRect(hole, Offset(left + w * 0.56f, py + frontH * 0.12f), Size(w * 0.14f, frontH * 0.16f), CornerRadius(s * 0.008f))
    drawRoundRect(hole, Offset(left + w * 0.73f, py + frontH * 0.12f), Size(w * 0.14f, frontH * 0.16f), CornerRadius(s * 0.008f))
    drawCircle(Color(0xFF52C48A).copy(alpha = a), s * 0.022f, Offset(left + w * 0.93f, py + frontH * 0.20f))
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
