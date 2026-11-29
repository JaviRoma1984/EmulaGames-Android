package com.emulajuegos.app.player

import android.graphics.Paint
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import com.emulajuegos.app.data.PadStyle
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Botones del mando. [keyCode] es el codigo Android que LibretroDroid traduce al "RetroPad". */
enum class PadButton(val keyCode: Int) {
    UP(KeyEvent.KEYCODE_DPAD_UP),
    DOWN(KeyEvent.KEYCODE_DPAD_DOWN),
    LEFT(KeyEvent.KEYCODE_DPAD_LEFT),
    RIGHT(KeyEvent.KEYCODE_DPAD_RIGHT),
    A(KeyEvent.KEYCODE_BUTTON_A),
    B(KeyEvent.KEYCODE_BUTTON_B),
    X(KeyEvent.KEYCODE_BUTTON_X),
    Y(KeyEvent.KEYCODE_BUTTON_Y),
    START(KeyEvent.KEYCODE_BUTTON_START),
    SELECT(KeyEvent.KEYCODE_BUTTON_SELECT),
    L(KeyEvent.KEYCODE_BUTTON_L1),
    R(KeyEvent.KEYCODE_BUTTON_R1),
    L2(KeyEvent.KEYCODE_BUTTON_L2),
    R2(KeyEvent.KEYCODE_BUTTON_R2),
}

/**
 * Posiciones de cada boton dentro del area del mando. Todo se calcula a partir del
 * ancho y el alto disponibles, asi que se adapta a cualquier movil. La misma
 * geometria sirve para dibujar y para saber que boton toca el dedo.
 */
private class PadGeometry(val style: PadStyle, val w: Float, val h: Float) {
    private val gba = style == PadStyle.GAMEBOY_ADVANCE
    private val s = min(w, h * 1.05f)

    // Los tamanos van limitados tambien por el ancho para que nada se salga de la pantalla.
    val dpadR = min(s * 0.225f, w * 0.215f)
    val armW = dpadR * 0.66f
    val btnR = min(s * 0.105f, w * 0.10f)

    // Cruceta a la izquierda (algo separada del borde)...
    val dpadC = Offset(max(w * 0.215f, dpadR + w * 0.04f), h * if (gba) 0.53f else 0.43f)

    // ...y A/B hacia el lado derecho (con un margen amplio al borde), con B abajo a la izquierda de
    // A (en diagonal, como la consola). Asi queda un hueco claro entre la cruceta y el boton B.
    val aC = Offset(w - btnR - w * 0.09f, h * if (gba) 0.45f else 0.36f)
    val bC = Offset(aC.x - btnR * 2.3f, aC.y + btnR * 1.45f)

    val selC = Offset(w * 0.385f, h * if (gba) 0.89f else 0.87f)
    val staC = Offset(w * 0.615f, h * if (gba) 0.89f else 0.87f)
    val pill = Size(min(s * 0.22f, w * 0.27f), min(s * 0.07f, w * 0.085f))
    val pillAngle = -25f

    val shoulder = Size(w * 0.36f, h * 0.11f)
    val lC = Offset(w * 0.22f, h * 0.08f)
    val rC = Offset(w * 0.78f, h * 0.08f)

    /** Que botones estan bajo un dedo en [p]. Puede ser mas de uno (diagonales de la cruceta). */
    fun hit(p: Offset): Set<PadButton> {
        val out = HashSet<PadButton>(3)

        // Cruceta: cada direccion cubre 120 grados; se solapan 30 grados en las diagonales.
        val d = p - dpadC
        if (d.getDistance() <= dpadR * 1.3f) {
            val t = dpadR * 0.2f
            val ax = abs(d.x)
            val ay = abs(d.y)
            if (d.x > t && ay < d.x * 1.73f) out += PadButton.RIGHT
            if (d.x < -t && ay < ax * 1.73f) out += PadButton.LEFT
            if (d.y > t && ax < d.y * 1.73f) out += PadButton.DOWN
            if (d.y < -t && ax < ay * 1.73f) out += PadButton.UP
        }

        if ((p - aC).getDistance() <= btnR * 1.3f) out += PadButton.A
        if ((p - bC).getDistance() <= btnR * 1.3f) out += PadButton.B
        if (inPill(p, selC)) out += PadButton.SELECT
        if (inPill(p, staC)) out += PadButton.START

        if (gba) {
            if (inRect(p, lC, shoulder)) out += PadButton.L
            if (inRect(p, rC, shoulder)) out += PadButton.R
        }
        return out
    }

    private fun inRect(p: Offset, c: Offset, size: Size): Boolean {
        val slop = size.height * 0.4f
        return abs(p.x - c.x) <= size.width / 2f + slop && abs(p.y - c.y) <= size.height / 2f + slop
    }

    /** Las pastillas Select/Start van inclinadas: se gira el punto para compararlo en recto. */
    private fun inPill(p: Offset, c: Offset): Boolean {
        val a = Math.toRadians((-pillAngle).toDouble())
        val dx = p.x - c.x
        val dy = p.y - c.y
        val lx = (dx * cos(a) - dy * sin(a)).toFloat()
        val ly = (dx * sin(a) + dy * cos(a)).toFloat()
        val slop = pill.height * 0.9f
        return abs(lx) <= pill.width / 2f + slop && abs(ly) <= pill.height / 2f + slop
    }
}

private val padBody = Color(0xFF2A2E3F)
private val padBodyOn = Color(0xFF6B73A0)
private val padArrow = Color(0xFF4C526B)
private val padDark = Color(0xFF1E2130)
private val padPill = Color(0xFF3A3F55)
private val padPillOn = Color(0xFF5A6182)
private val padLabel = Color(0xFF7C839F)

// Línea perimetral de cruceta, botones y pastillas: clara para que se vean bien sobre el fondo oscuro,
// y blanca mientras se pulsan.
private val padOutline = Color(0xFF8C94BD)
private val padOutlineOn = Color.White

/**
 * Mando tactil dibujado como el de la Game Boy original: cruceta a la izquierda,
 * A y B en diagonal a la derecha y Select/Start inclinados abajo. Reconoce varios
 * dedos a la vez y deja deslizar el dedo de un boton a otro.
 *
 * @param onButtons conjunto COMPLETO de botones pulsados cada vez que cambia.
 */
@Composable
fun GamePad(
    style: PadStyle,
    onButtons: (Set<PadButton>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var areaSize by remember { mutableStateOf(IntSize.Zero) }
    var pressed by remember { mutableStateOf(emptySet<PadButton>()) }
    val view = LocalView.current
    val currentOnButtons by rememberUpdatedState(onButtons)
    val geo = remember(style, areaSize) {
        PadGeometry(style, areaSize.width.toFloat(), areaSize.height.toFloat())
    }

    val labelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Canvas(
        modifier = modifier
            .onSizeChanged { areaSize = it }
            .pointerInput(geo) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val now = HashSet<PadButton>()
                        for (change in event.changes) {
                            if (change.pressed) now += geo.hit(change.position)
                            change.consume()
                        }
                        if (now != pressed) {
                            if (now.any { it !in pressed }) {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            }
                            pressed = now
                            currentOnButtons(now)
                        }
                    }
                }
            },
    ) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        // La geometria de la composicion puede ir un fotograma por detras del tamano real
        // (se dibuja antes de recomponer): si no coincide, se recalcula con el tamano actual.
        val g = if (geo.w == size.width && geo.h == size.height) geo else PadGeometry(style, size.width, size.height)
        drawPad(g, pressed, labelPaint)
    }
}

private fun DrawScope.drawPad(g: PadGeometry, on: Set<PadButton>, paint: Paint) {
    val gba = g.style == PadStyle.GAMEBOY_ADVANCE

    if (gba) {
        drawShoulder(g.lC, g.shoulder, PadButton.L in on, "L", paint)
        drawShoulder(g.rC, g.shoulder, PadButton.R in on, "R", paint)
    } else {
        drawGrille(g)
    }

    drawDpad(g.dpadC, g.dpadR, g.armW, on)

    // ---- A y B ----
    if (gba) {
        drawRoundButton(g.bC, g.btnR, PadButton.B in on, "B", paint, Color(0xFF9A93FF), Color(0xFF6C63FF), Color(0xFF3B2FB5))
        drawRoundButton(g.aC, g.btnR, PadButton.A in on, "A", paint, Color(0xFF9A93FF), Color(0xFF6C63FF), Color(0xFF3B2FB5))
    } else {
        drawRoundButton(g.bC, g.btnR, PadButton.B in on, "B", paint, Color(0xFFE0457F), Color(0xFFB0245A), Color(0xFF7A1240))
        drawRoundButton(g.aC, g.btnR, PadButton.A in on, "A", paint, Color(0xFFE0457F), Color(0xFFB0245A), Color(0xFF7A1240))
    }

    // ---- Select y Start ----
    drawPill(g, g.selC, PadButton.SELECT in on, "SELECT", paint)
    drawPill(g, g.staC, PadButton.START in on, "START", paint)
}

/** La cruceta: dos brazos en cruz, la mitad pulsada iluminada y las cuatro flechas. */
private fun DrawScope.drawDpad(c: Offset, r: Float, aw: Float, on: Set<PadButton>) {
    val corner = CornerRadius(aw * 0.22f)
    drawRoundRect(Color(0x55000000), Offset(c.x - r, c.y - aw / 2 + aw * 0.06f), Size(2 * r, aw), corner)
    drawRoundRect(Color(0x55000000), Offset(c.x - aw / 2, c.y - r + aw * 0.06f), Size(aw, 2 * r), corner)
    // Línea perimetral: los dos brazos, algo más grandes y de color claro, debajo del relleno
    // (así rodea la cruz entera sin cortarla en el centro).
    val lw = max(2.5f, aw * 0.045f)
    val outline = if (on.any { it == PadButton.UP || it == PadButton.DOWN || it == PadButton.LEFT || it == PadButton.RIGHT }) {
        padOutlineOn
    } else {
        padOutline
    }
    val outlineCorner = CornerRadius(aw * 0.22f + lw)
    drawRoundRect(outline, Offset(c.x - r - lw, c.y - aw / 2 - lw), Size(2 * r + 2 * lw, aw + 2 * lw), outlineCorner)
    drawRoundRect(outline, Offset(c.x - aw / 2 - lw, c.y - r - lw), Size(aw + 2 * lw, 2 * r + 2 * lw), outlineCorner)
    drawRoundRect(padBody, Offset(c.x - r, c.y - aw / 2), Size(2 * r, aw), corner)
    drawRoundRect(padBody, Offset(c.x - aw / 2, c.y - r), Size(aw, 2 * r), corner)
    if (PadButton.LEFT in on) drawRoundRect(padBodyOn, Offset(c.x - r, c.y - aw / 2), Size(r, aw), corner)
    if (PadButton.RIGHT in on) drawRoundRect(padBodyOn, Offset(c.x, c.y - aw / 2), Size(r, aw), corner)
    if (PadButton.UP in on) drawRoundRect(padBodyOn, Offset(c.x - aw / 2, c.y - r), Size(aw, r), corner)
    if (PadButton.DOWN in on) drawRoundRect(padBodyOn, Offset(c.x - aw / 2, c.y), Size(aw, r), corner)
    val tri = aw * 0.17f
    val off = r * 0.74f
    drawTriangle(Offset(c.x - off, c.y), -1f, 0f, tri, if (PadButton.LEFT in on) Color.White else padArrow)
    drawTriangle(Offset(c.x + off, c.y), 1f, 0f, tri, if (PadButton.RIGHT in on) Color.White else padArrow)
    drawTriangle(Offset(c.x, c.y - off), 0f, -1f, tri, if (PadButton.UP in on) Color.White else padArrow)
    drawTriangle(Offset(c.x, c.y + off), 0f, 1f, tri, if (PadButton.DOWN in on) Color.White else padArrow)
    drawCircle(padDark, aw * 0.22f, c)
}

private fun DrawScope.drawTriangle(center: Offset, dx: Float, dy: Float, size: Float, color: Color) {
    // Triangulo que apunta hacia (dx, dy) (un eje unitario).
    val tip = center + Offset(dx * size, dy * size)
    val px = -dy
    val py = dx
    val base = center - Offset(dx * size * 0.6f, dy * size * 0.6f)
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(base.x + px * size, base.y + py * size)
        lineTo(base.x - px * size, base.y - py * size)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawRoundButton(
    c: Offset,
    r: Float,
    on: Boolean,
    label: String,
    paint: Paint,
    light: Color,
    mid: Color,
    dark: Color,
) {
    val rr = if (on) r * 0.93f else r
    drawCircle(Color(0x66000000), rr * 1.05f, c + Offset(0f, rr * 0.09f))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(if (on) light else mid, dark),
            center = c - Offset(rr * 0.3f, rr * 0.35f),
            radius = rr * 1.6f,
        ),
        radius = rr,
        center = c,
    )
    // Línea perimetral clara (blanca al pulsar), justo en el borde del botón.
    val lw = max(2.5f, rr * 0.065f)
    drawCircle(if (on) padOutlineOn else padOutline, rr + lw / 2f, c, style = Stroke(lw))
    paint.color = android.graphics.Color.argb(230, 255, 255, 255)
    paint.textSize = rr * 0.95f
    drawContext.canvas.nativeCanvas.drawText(label, c.x, c.y + rr * 0.33f, paint)
}

private fun DrawScope.drawPill(g: PadGeometry, c: Offset, on: Boolean, label: String, paint: Paint) =
    drawPillAt(c, g.pill, g.pillAngle, on, label, paint)

/** Pastilla inclinada (Select / Start) con su rótulo debajo. */
private fun DrawScope.drawPillAt(c: Offset, pill: Size, angle: Float, on: Boolean, label: String, paint: Paint) {
    rotate(angle, pivot = c) {
        val tl = Offset(c.x - pill.width / 2f, c.y - pill.height / 2f)
        drawRoundRect(Color(0x55000000), tl + Offset(0f, pill.height * 0.12f), pill, CornerRadius(pill.height / 2f))
        val lw = max(2.5f, pill.height * 0.09f)
        drawRoundRect(
            if (on) padOutlineOn else padOutline,
            tl - Offset(lw, lw), Size(pill.width + 2 * lw, pill.height + 2 * lw), CornerRadius(pill.height / 2f + lw),
        )
        drawRoundRect(if (on) padPillOn else padPill, tl, pill, CornerRadius(pill.height / 2f))
        paint.color = android.graphics.Color.argb(255, 124, 131, 159)
        paint.textSize = pill.height * 0.62f
        drawContext.canvas.nativeCanvas.drawText(label, c.x, c.y + pill.height * 1.55f, paint)
    }
}

private fun DrawScope.drawShoulder(c: Offset, size: Size, on: Boolean, label: String, paint: Paint) {
    val tl = Offset(c.x - size.width / 2f, c.y - size.height / 2f)
    val lw = max(2.5f, size.height * 0.06f)
    drawRoundRect(
        if (on) padOutlineOn else padOutline,
        tl - Offset(lw, lw), Size(size.width + 2 * lw, size.height + 2 * lw), CornerRadius(size.height * 0.45f + lw),
    )
    drawRoundRect(if (on) padBodyOn else padBody, tl, size, CornerRadius(size.height * 0.45f))
    paint.color = android.graphics.Color.argb(255, 200, 205, 225)
    paint.textSize = size.height * 0.5f
    drawContext.canvas.nativeCanvas.drawText(label, c.x, c.y + size.height * 0.18f, paint)
}

// ====================================================================== mando en horizontal

/** Mitad del mando con el móvil de lado: la cruceta (izquierda) o los botones (derecha). */
enum class PadSide { LEFT, RIGHT }

/**
 * Geometría de una mitad del mando horizontal de la Game Boy Advance: a la izquierda la cruceta y el
 * botón L; a la derecha A, B, Select, Start y el botón R. Todo en proporción al área disponible.
 */
private interface SideLayout {
    val w: Float
    val h: Float
    fun hit(p: Offset): Set<PadButton>

    /** Centro y radio de la palanca analógica de esta mitad, si la tiene (la PSP y la PlayStation). */
    val stickCenter: Offset? get() = null
    val stickRadius: Float get() = 0f

    /** Cuánto del radio hay que recorrer con el dedo para llegar al máximo (1 = el borde de la base). */
    val stickFullTravel: Float get() = 1f

    /** Hasta dónde, desde el centro, un dedo cuenta como «sobre la palanca». */
    val stickGrab: Float get() = stickRadius * 1.7f

    /** La palanca hace también de cruceta (ocho direcciones) y lleva zona muerta: la PlayStation no tiene cruceta. */
    val stickIsDpad: Boolean get() = false
}

private class SideGeometry(val side: PadSide, override val w: Float, override val h: Float) : SideLayout {
    // Izquierda
    val dpadR = min(w * 0.40f, h * 0.30f)
    val armW = dpadR * 0.66f
    val dpadC = Offset(w * 0.52f, h * 0.60f)

    // Derecha: A arriba a la derecha y B abajo a su izquierda (en diagonal, como la consola)
    val btnR = min(w * 0.17f, h * 0.13f)
    val aC = Offset(w * 0.70f, h * 0.40f)
    val bC = Offset(aC.x - btnR * 2.3f, aC.y + btnR * 1.45f)
    val pill = Size(min(w * 0.34f, h * 0.30f), min(w * 0.10f, h * 0.075f))
    val pillAngle = -25f
    val selC = Offset(w * 0.30f, h * 0.83f)
    val staC = Offset(w * 0.70f, h * 0.83f)

    // Botón de hombro (L en la izquierda, R en la derecha), arriba del todo
    val shoulder = Size(w * 0.62f, h * 0.12f)
    val shoulderC = Offset(w * 0.50f, h * 0.085f)

    override fun hit(p: Offset): Set<PadButton> {
        val out = HashSet<PadButton>(3)
        if (side == PadSide.LEFT) {
            val d = p - dpadC
            if (d.getDistance() <= dpadR * 1.3f) {
                val t = dpadR * 0.2f
                val ax = abs(d.x)
                val ay = abs(d.y)
                if (d.x > t && ay < d.x * 1.73f) out += PadButton.RIGHT
                if (d.x < -t && ay < ax * 1.73f) out += PadButton.LEFT
                if (d.y > t && ax < d.y * 1.73f) out += PadButton.DOWN
                if (d.y < -t && ax < ay * 1.73f) out += PadButton.UP
            }
            if (hitRect(p, shoulderC, shoulder)) out += PadButton.L
        } else {
            if ((p - aC).getDistance() <= btnR * 1.3f) out += PadButton.A
            if ((p - bC).getDistance() <= btnR * 1.3f) out += PadButton.B
            if (hitPill(p, selC, pill, pillAngle)) out += PadButton.SELECT
            if (hitPill(p, staC, pill, pillAngle)) out += PadButton.START
            if (hitRect(p, shoulderC, shoulder)) out += PadButton.R
        }
        return out
    }
}

/**
 * Mando de recreativa con el movil de lado: a la izquierda la palanca (y arriba la moneda); a la
 * derecha, Start arriba y los seis botones en dos filas (1 2 3 / 4 5 6). Los botones 1 a 6 son los
 * del mando de libretro B, A, Y, X, L y R, que es como los entiende el nucleo de MAME.
 */
private class ArcadeGeometry(
    val side: PadSide,
    override val w: Float,
    override val h: Float,
    /** true: los 6 botones; false: solo 3, bastante más grandes (la mayoría de recreativas no usan más). */
    val six: Boolean = true,
) : SideLayout {
    val stickR = min(w * 0.40f, h * 0.30f)
    val armW = stickR * 0.66f
    val stickC = Offset(w * 0.50f, h * 0.62f)

    val pill = Size(min(w * 0.46f, h * 0.30f), min(w * 0.11f, h * 0.075f))
    val coinC = Offset(w * 0.50f, h * 0.12f)
    val startC = Offset(w * 0.50f, h * 0.12f)

    // La mitad del mando es estrecha (la pantalla se queda casi todo el ancho) pero alta: los 6 botones van en
    // DOS columnas de tres, bien separados, y no en tres columnas pegadas. Los números suben desde abajo, donde
    // descansa el pulgar: el 1 y el 2 (los que más se usan) quedan en la columna del borde, abajo; la columna de
    // la izquierda va algo más arriba, siguiendo el arco del pulgar. Con 3 botones, son enormes y en zigzag.
    val btnR = if (six) min(w * 0.185f, h * 0.085f) else min(w * 0.29f, h * 0.115f)
    val buttons: List<Pair<PadButton, Offset>> = if (six) {
        listOf(
            PadButton.B to Offset(w * 0.72f, h * 0.83f), // 1
            PadButton.A to Offset(w * 0.72f, h * 0.60f), // 2
            PadButton.Y to Offset(w * 0.72f, h * 0.37f), // 3
            PadButton.X to Offset(w * 0.28f, h * 0.80f), // 4
            PadButton.L to Offset(w * 0.28f, h * 0.57f), // 5
            PadButton.R to Offset(w * 0.28f, h * 0.34f), // 6
        )
    } else {
        listOf(
            PadButton.B to Offset(w * 0.62f, h * 0.80f), // 1
            PadButton.A to Offset(w * 0.38f, h * 0.57f), // 2
            PadButton.Y to Offset(w * 0.62f, h * 0.34f), // 3
        )
    }

    override fun hit(p: Offset): Set<PadButton> {
        val out = HashSet<PadButton>(3)
        if (side == PadSide.LEFT) {
            val d = p - stickC
            if (d.getDistance() <= stickR * 1.3f) {
                val t = stickR * 0.2f
                val ax = abs(d.x)
                val ay = abs(d.y)
                if (d.x > t && ay < d.x * 1.73f) out += PadButton.RIGHT
                if (d.x < -t && ay < ax * 1.73f) out += PadButton.LEFT
                if (d.y > t && ax < d.y * 1.73f) out += PadButton.DOWN
                if (d.y < -t && ax < ay * 1.73f) out += PadButton.UP
            }
            if (hitPill(p, coinC, pill, 0f)) out += PadButton.SELECT
        } else {
            for ((button, c) in buttons) if ((p - c).getDistance() <= btnR * 1.15f) out += button
            if (hitPill(p, startC, pill, 0f)) out += PadButton.START
        }
        return out
    }
}

/**
 * Mando de la PSP con el móvil de lado. Izquierda: el botón L arriba, la cruceta y, debajo, la palanca
 * analógica. Derecha: el botón R arriba, los cuatro botones en rombo (△ ○ ✕ □) y Select y Start abajo.
 * Los cuatro botones son los del mando de libretro: ✕ = B, ○ = A, □ = Y y △ = X.
 */
private class PspGeometry(val side: PadSide, override val w: Float, override val h: Float) : SideLayout {
    val shoulder = Size(w * 0.62f, h * 0.10f)
    val shoulderC = Offset(w * 0.50f, h * 0.075f)

    // Izquierda
    val dpadR = min(w * 0.33f, h * 0.15f)
    val armW = dpadR * 0.66f
    val dpadC = Offset(w * 0.50f, h * 0.35f)
    override val stickRadius = min(w * 0.30f, h * 0.13f)
    override val stickCenter: Offset? = if (side == PadSide.LEFT) Offset(w * 0.50f, h * 0.72f) else null

    // Derecha
    val btnR = min(w * 0.125f, h * 0.075f)
    val faceC = Offset(w * 0.50f, h * 0.36f)
    val faceD = btnR * 2.05f
    val triangleC = faceC + Offset(0f, -faceD)
    val circleC = faceC + Offset(faceD, 0f)
    val crossC = faceC + Offset(0f, faceD)
    val squareC = faceC + Offset(-faceD, 0f)
    val pill = Size(min(w * 0.30f, h * 0.26f), min(w * 0.09f, h * 0.065f))
    val pillAngle = -25f
    val selC = Offset(w * 0.28f, h * 0.84f)
    val staC = Offset(w * 0.72f, h * 0.84f)

    override fun hit(p: Offset): Set<PadButton> {
        val out = HashSet<PadButton>(3)
        if (side == PadSide.LEFT) {
            val d = p - dpadC
            if (d.getDistance() <= dpadR * 1.3f) {
                val t = dpadR * 0.2f
                val ax = abs(d.x)
                val ay = abs(d.y)
                if (d.x > t && ay < d.x * 1.73f) out += PadButton.RIGHT
                if (d.x < -t && ay < ax * 1.73f) out += PadButton.LEFT
                if (d.y > t && ax < d.y * 1.73f) out += PadButton.DOWN
                if (d.y < -t && ax < ay * 1.73f) out += PadButton.UP
            }
            if (hitRect(p, shoulderC, shoulder)) out += PadButton.L
        } else {
            if ((p - triangleC).getDistance() <= btnR * 1.2f) out += PadButton.X
            if ((p - circleC).getDistance() <= btnR * 1.2f) out += PadButton.A
            if ((p - crossC).getDistance() <= btnR * 1.2f) out += PadButton.B
            if ((p - squareC).getDistance() <= btnR * 1.2f) out += PadButton.Y
            if (hitPill(p, selC, pill, pillAngle)) out += PadButton.SELECT
            if (hitPill(p, staC, pill, pillAngle)) out += PadButton.START
            if (hitRect(p, shoulderC, shoulder)) out += PadButton.R
        }
        return out
    }
}

/**
 * Mando de PlayStation con el móvil de lado. Izquierda: L2 y L1 arriba, una sola palanca grande en el medio (sin
 * cruceta: la palanca también «pulsa» la cruceta, en ocho direcciones) y Select abajo. Derecha: R2 y R1 arriba, los
 * cuatro botones en rombo (△ ○ ✕ □), grandes y en el medio (no hay palanca derecha), con Start abajo. Los botones
 * son los del mando de libretro: ✕ = B, ○ = A, □ = Y, △ = X, L1 = L, R1 = R.
 */
private class PlaystationGeometry(val side: PadSide, override val w: Float, override val h: Float) : SideLayout {
    // L2/R2 y L1/R1: dos filas anchas y altas que se reparten la franja de arriba (antes 0,62 de ancho y 0,075 de alto:
    // estrechas, y con las zonas de toque solapadas entre sí).
    val shoulder = Size(w * 0.84f, h * 0.115f)
    val upperC = Offset(w * 0.50f, h * 0.070f) // L2 / R2
    val lowerC = Offset(w * 0.50f, h * 0.200f) // L1 / R1

    // Derecha: sin palanca debajo, los botones se agrandan hasta ocupar ~84 % del ancho de la mitad (antes ~69 %) y
    // bajan al medio de la altura libre, entre R1 y Start; el rombo se junta un poco (1,8 radios) para que quepan.
    val btnR = min(w * 0.15f, h * 0.10f)
    val faceC = Offset(w * 0.50f, h * 0.52f)
    val faceD = btnR * 1.8f
    val triangleC = faceC + Offset(0f, -faceD)
    val circleC = faceC + Offset(faceD, 0f)
    val crossC = faceC + Offset(0f, faceD)
    val squareC = faceC + Offset(-faceD, 0f)

    // Izquierda: sin cruceta, solo la palanca; grande (antes 0,27 de ancho y 0,11 de alto) y a la misma altura que los
    // botones de la otra mitad. Se llega al máximo con el dedo al 85 % del radio y se agarra desde algo más lejos que
    // su base, sin pisar L1 ni Select.
    override val stickRadius = min(w * 0.38f, h * 0.25f)
    override val stickCenter: Offset? = if (side == PadSide.LEFT) Offset(w * 0.50f, h * 0.52f) else null
    override val stickFullTravel = StickMath.FULL_TRAVEL
    override val stickGrab = stickRadius * 1.45f
    override val stickIsDpad = true

    val pill = Size(min(w * 0.40f, h * 0.28f), min(w * 0.09f, h * 0.06f))
    // Select (izquierda) / Start (derecha): su rótulo va debajo, así que la pastilla sube un poco para que quepa
    val pillC = Offset(w * 0.50f, h * 0.875f)

    /** Un botón de hombro: toda su fila, algo más ancha que el dibujo; las dos filas se tocan pero no se solapan. */
    private fun hitShoulder(p: Offset, c: Offset): Boolean =
        abs(p.x - c.x) <= shoulder.width / 2f + h * 0.02f && abs(p.y - c.y) <= shoulder.height / 2f + h * 0.0075f

    override fun hit(p: Offset): Set<PadButton> {
        val out = HashSet<PadButton>(3)
        if (side == PadSide.LEFT) {
            if (hitShoulder(p, upperC)) out += PadButton.L2
            if (hitShoulder(p, lowerC)) out += PadButton.L
            if (hitPill(p, pillC, pill, 0f)) out += PadButton.SELECT
        } else {
            if ((p - triangleC).getDistance() <= btnR * 1.2f) out += PadButton.X
            if ((p - circleC).getDistance() <= btnR * 1.2f) out += PadButton.A
            if ((p - crossC).getDistance() <= btnR * 1.2f) out += PadButton.B
            if ((p - squareC).getDistance() <= btnR * 1.2f) out += PadButton.Y
            if (hitShoulder(p, upperC)) out += PadButton.R2
            if (hitShoulder(p, lowerC)) out += PadButton.R
            if (hitPill(p, pillC, pill, 0f)) out += PadButton.START
        }
        return out
    }
}

private fun hitRect(p: Offset, c: Offset, size: Size): Boolean {
    val slop = size.height * 0.4f
    return abs(p.x - c.x) <= size.width / 2f + slop && abs(p.y - c.y) <= size.height / 2f + slop
}

/** Las pastillas van inclinadas: se gira el punto para compararlo en recto. */
private fun hitPill(p: Offset, c: Offset, pill: Size, angle: Float): Boolean {
    val a = Math.toRadians((-angle).toDouble())
    val dx = p.x - c.x
    val dy = p.y - c.y
    val lx = (dx * cos(a) - dy * sin(a)).toFloat()
    val ly = (dx * sin(a) + dy * cos(a)).toFloat()
    val slop = pill.height * 0.9f
    return abs(lx) <= pill.width / 2f + slop && abs(ly) <= pill.height / 2f + slop
}

/**
 * Una mitad del mando para jugar con el móvil de lado (Game Boy Advance y recreativas de MAME). Se
 * usan dos (una a cada lado de la pantalla); cada una avisa de sus botones y quien la usa junta los
 * dos conjuntos. Como cada mitad recibe sus propios dedos, se pueden pulsar a la vez la cruceta o la
 * palanca y los botones.
 */
@Composable
fun GamePadSide(
    side: PadSide,
    style: PadStyle,
    onButtons: (Set<PadButton>) -> Unit,
    modifier: Modifier = Modifier,
    /** Palanca analógica (la PSP): cuánto se ha movido en cada eje, de -1 a 1 (Y positivo = hacia abajo). */
    onStick: ((Float, Float) -> Unit)? = null,
    /** Recreativas: 6 botones (true) o 3 grandes (false). */
    arcadeSix: Boolean = true,
) {
    var areaSize by remember { mutableStateOf(IntSize.Zero) }
    var pressed by remember { mutableStateOf(emptySet<PadButton>()) }
    var stick by remember { mutableStateOf(Offset.Zero) }
    val view = LocalView.current
    val currentOnButtons by rememberUpdatedState(onButtons)
    val currentOnStick by rememberUpdatedState(onStick)
    val geo = remember(side, style, areaSize, arcadeSix) {
        sideLayout(side, style, areaSize.width.toFloat(), areaSize.height.toFloat(), arcadeSix)
    }

    val labelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Canvas(
        modifier = modifier
            .onSizeChanged { areaSize = it }
            .pointerInput(geo) {
                awaitPointerEventScope {
                    var digital: Set<PadButton> = emptySet() // direcciones que la palanca «pulsa» ahora (PlayStation)
                    while (true) {
                        val event = awaitPointerEvent()
                        val now = HashSet<PadButton>()
                        var moved = Offset.Zero
                        val stickC = geo.stickCenter
                        for (change in event.changes) {
                            if (change.pressed) {
                                if (stickC != null && (change.position - stickC).getDistance() <= geo.stickGrab) {
                                    // Sobre la palanca: el dedo manda lo que se aleja del centro de la base.
                                    val v = (change.position - stickC) / (geo.stickRadius * geo.stickFullTravel)
                                    val len = v.getDistance()
                                    moved = if (len > 1f) v / len else v
                                } else {
                                    now += geo.hit(change.position)
                                }
                            }
                            change.consume()
                        }
                        // La palanca de la PlayStation hace también de cruceta: ocho direcciones, con histéresis.
                        val dirs: Set<PadButton> = if (geo.stickIsDpad) StickMath.directions(moved, digital) else emptySet()
                        now += dirs
                        if (now != pressed) {
                            if ((now - dirs).any { it !in pressed }) {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            } else if (dirs.isNotEmpty() && digital.isEmpty()) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) // un toque suave al «engranar»
                            }
                            pressed = now
                            currentOnButtons(now)
                        }
                        digital = dirs
                        if (moved != stick) {
                            stick = moved
                            // La PlayStation lleva zona muerta y recorrido reescalado; las demás mandan lo que hace el dedo.
                            val out = if (geo.stickIsDpad) StickMath.analog(moved) else moved
                            currentOnStick?.invoke(out.x, out.y)
                        }
                    }
                }
            },
    ) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val g = if (geo.w == size.width && geo.h == size.height) geo else sideLayout(side, style, size.width, size.height, arcadeSix)
        drawSide(g, pressed, stick, labelPaint)
    }
}

private fun sideLayout(side: PadSide, style: PadStyle, w: Float, h: Float, arcadeSix: Boolean = true): SideLayout = when (style) {
    PadStyle.ARCADE -> ArcadeGeometry(side, w, h, arcadeSix)
    PadStyle.PSP -> PspGeometry(side, w, h)
    PadStyle.PLAYSTATION -> PlaystationGeometry(side, w, h)
    else -> SideGeometry(side, w, h)
}

private fun DrawScope.drawSide(g: SideLayout, on: Set<PadButton>, stick: Offset, paint: Paint) {
    when (g) {
        is PlaystationGeometry -> if (g.side == PadSide.LEFT) {
            drawShoulder(g.upperC, g.shoulder, PadButton.L2 in on, "L2", paint)
            drawShoulder(g.lowerC, g.shoulder, PadButton.L in on, "L1", paint)
            g.stickCenter?.let { drawStick(it, g.stickRadius, stick) }
            drawPillAt(g.pillC, g.pill, 0f, PadButton.SELECT in on, "SELECT", paint)
        } else {
            drawShoulder(g.upperC, g.shoulder, PadButton.R2 in on, "R2", paint)
            drawShoulder(g.lowerC, g.shoulder, PadButton.R in on, "R1", paint)
            drawFaceButton(g.triangleC, g.btnR, PadButton.X in on, Face.TRIANGLE)
            drawFaceButton(g.circleC, g.btnR, PadButton.A in on, Face.CIRCLE)
            drawFaceButton(g.crossC, g.btnR, PadButton.B in on, Face.CROSS)
            drawFaceButton(g.squareC, g.btnR, PadButton.Y in on, Face.SQUARE)
            drawPillAt(g.pillC, g.pill, 0f, PadButton.START in on, "START", paint)
        }
        is PspGeometry -> if (g.side == PadSide.LEFT) {
            drawShoulder(g.shoulderC, g.shoulder, PadButton.L in on, "L", paint)
            drawDpad(g.dpadC, g.dpadR, g.armW, on)
            g.stickCenter?.let { drawStick(it, g.stickRadius, stick) }
        } else {
            drawShoulder(g.shoulderC, g.shoulder, PadButton.R in on, "R", paint)
            drawFaceButton(g.triangleC, g.btnR, PadButton.X in on, Face.TRIANGLE)
            drawFaceButton(g.circleC, g.btnR, PadButton.A in on, Face.CIRCLE)
            drawFaceButton(g.crossC, g.btnR, PadButton.B in on, Face.CROSS)
            drawFaceButton(g.squareC, g.btnR, PadButton.Y in on, Face.SQUARE)
            drawPillAt(g.selC, g.pill, g.pillAngle, PadButton.SELECT in on, "SELECT", paint)
            drawPillAt(g.staC, g.pill, g.pillAngle, PadButton.START in on, "START", paint)
        }
        is SideGeometry -> if (g.side == PadSide.LEFT) {
            drawShoulder(g.shoulderC, g.shoulder, PadButton.L in on, "L", paint)
            drawDpad(g.dpadC, g.dpadR, g.armW, on)
        } else {
            drawShoulder(g.shoulderC, g.shoulder, PadButton.R in on, "R", paint)
            drawRoundButton(g.bC, g.btnR, PadButton.B in on, "B", paint, Color(0xFF9A93FF), Color(0xFF6C63FF), Color(0xFF3B2FB5))
            drawRoundButton(g.aC, g.btnR, PadButton.A in on, "A", paint, Color(0xFF9A93FF), Color(0xFF6C63FF), Color(0xFF3B2FB5))
            drawPillAt(g.selC, g.pill, g.pillAngle, PadButton.SELECT in on, "SELECT", paint)
            drawPillAt(g.staC, g.pill, g.pillAngle, PadButton.START in on, "START", paint)
        }
        is ArcadeGeometry -> if (g.side == PadSide.LEFT) {
            drawPillAt(g.coinC, g.pill, 0f, PadButton.SELECT in on, "MONEDA", paint)
            drawDpad(g.stickC, g.stickR, g.armW, on)
        } else {
            drawPillAt(g.startC, g.pill, 0f, PadButton.START in on, "START", paint)
            g.buttons.forEachIndexed { i, (button, c) ->
                drawRoundButton(c, g.btnR, button in on, "${i + 1}", paint, Color(0xFFFFB27A), Color(0xFFE86A2C), Color(0xFF8A3510))
            }
        }
    }
}

private enum class Face { TRIANGLE, CIRCLE, CROSS, SQUARE }

private val faceTriangle = Color(0xFF4DD6A0)
private val faceCircle = Color(0xFFFF6B7A)
private val faceCross = Color(0xFF6FB1FF)
private val faceSquare = Color(0xFFF08CE0)

/** Botón de la PSP: redondo, oscuro, con su símbolo (△ ○ ✕ □) de color y la línea clara alrededor. */
private fun DrawScope.drawFaceButton(c: Offset, r: Float, on: Boolean, face: Face) {
    val rr = if (on) r * 0.93f else r
    drawCircle(Color(0x66000000), rr * 1.05f, c + Offset(0f, rr * 0.09f))
    drawCircle(if (on) padBodyOn else padBody, rr, c)
    val lw = max(2.5f, rr * 0.065f)
    drawCircle(if (on) padOutlineOn else padOutline, rr + lw / 2f, c, style = Stroke(lw))
    val k = rr * 0.5f
    val sw = max(3f, rr * 0.14f)
    when (face) {
        Face.TRIANGLE -> {
            val path = Path().apply {
                moveTo(c.x, c.y - k)
                lineTo(c.x + k * 0.98f, c.y + k * 0.72f)
                lineTo(c.x - k * 0.98f, c.y + k * 0.72f)
                close()
            }
            drawPath(path, faceTriangle, style = Stroke(sw, join = StrokeJoin.Round))
        }
        Face.CIRCLE -> drawCircle(faceCircle, k, c, style = Stroke(sw))
        Face.CROSS -> {
            val d = k * 0.88f
            drawLine(faceCross, c + Offset(-d, -d), c + Offset(d, d), sw, StrokeCap.Round)
            drawLine(faceCross, c + Offset(d, -d), c + Offset(-d, d), sw, StrokeCap.Round)
        }
        Face.SQUARE -> drawRect(faceSquare, c - Offset(k * 0.9f, k * 0.9f), Size(k * 1.8f, k * 1.8f), style = Stroke(sw, join = StrokeJoin.Round))
    }
}

/** Palanca analógica: la base hundida con su línea clara y el palito, que sigue al dedo. */
private fun DrawScope.drawStick(c: Offset, r: Float, pos: Offset) {
    val active = pos != Offset.Zero
    drawCircle(Color(0x66000000), r * 1.05f, c + Offset(0f, r * 0.06f))
    val lw = max(2.5f, r * 0.06f)
    drawCircle(if (active) padOutlineOn else padOutline, r + lw / 2f, c, style = Stroke(lw))
    drawCircle(padDark, r, c)
    // flechitas tenues en los cuatro lados de la base
    val tri = r * 0.1f
    val off = r * 0.82f
    drawTriangle(Offset(c.x, c.y - off), 0f, -1f, tri, padArrow)
    drawTriangle(Offset(c.x, c.y + off), 0f, 1f, tri, padArrow)
    drawTriangle(Offset(c.x - off, c.y), -1f, 0f, tri, padArrow)
    drawTriangle(Offset(c.x + off, c.y), 1f, 0f, tri, padArrow)
    val kr = r * 0.52f
    val kc = c + Offset(pos.x * r * 0.5f, pos.y * r * 0.5f)
    drawCircle(Color(0x66000000), kr * 1.05f, kc + Offset(0f, kr * 0.08f))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(if (active) padBodyOn else Color(0xFF454B66), padBody),
            center = kc - Offset(kr * 0.3f, kr * 0.35f),
            radius = kr * 1.5f,
        ),
        radius = kr,
        center = kc,
    )
    drawCircle(if (active) padOutlineOn else padOutline, kr, kc, style = Stroke(max(2f, kr * 0.08f)))
}

/** Rejilla del altavoz, abajo a la derecha, como la de la Game Boy original. */
private fun DrawScope.drawGrille(g: PadGeometry) {
    val x0 = g.w * 0.74f
    val gap = g.w * 0.028f
    val y1 = g.h * 0.96f
    val y0 = g.h * 0.78f
    for (i in 0 until 6) {
        val x = x0 + i * gap
        drawLine(
            color = Color(0xFF232738),
            start = Offset(x, y1),
            end = Offset(x + g.w * 0.05f, y0),
            strokeWidth = g.w * 0.012f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}
