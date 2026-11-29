package com.emulajuegos.app.player

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs

/**
 * Las cuentas de la palanca del mando, aparte del dibujo para poder probarlas: zona muerta, recorrido y la cruceta
 * que «sale» de la palanca (la PlayStation ya no lleva cruceta propia: la palanca hace las dos cosas).
 */
object StickMath {
    /** El dedo llega al máximo a esta fracción del radio de la base: no hace falta llegar hasta el borde. */
    const val FULL_TRAVEL = 0.85f

    /** Por debajo de este recorrido (0 a 1) la palanca vale 0: el pulgar tiembla un poco y no debe mover nada. */
    const val DEAD_ZONE = 0.10f

    /** Con este recorrido se pulsa la dirección digital; se suelta por debajo de [DIGITAL_RELEASE] (histéresis). */
    const val DIGITAL_ENGAGE = 0.45f
    const val DIGITAL_RELEASE = 0.30f

    // Ocho direcciones: la cardinal cubre ±25° y la diagonal 40°; se mantiene hasta ±20° más (70°) para que al
    // rodar el pulgar no parpadeen las diagonales en el límite.
    private const val TAN_ENTER = 2.14f // tan 65°
    private const val TAN_KEEP = 2.75f // tan 70°

    private val DIRECTIONS = setOf(PadButton.UP, PadButton.DOWN, PadButton.LEFT, PadButton.RIGHT)

    /**
     * Lo que se le manda al juego. [v] es lo que ha recorrido el dedo (de 0 a 1 en cualquier dirección); tras la zona
     * muerta el recorrido se reescala para que no haya un salto al salir de ella.
     */
    fun analog(v: Offset, dead: Float = DEAD_ZONE): Offset {
        val len = v.getDistance()
        if (len <= dead) return Offset.Zero
        val scaled = ((len - dead) / (1f - dead)).coerceIn(0f, 1f)
        return v * (scaled / len)
    }

    /**
     * Las direcciones de la cruceta que corresponden a la palanca en [v] (de 0 a 1). [current] son las que ya están
     * pulsadas: con ellas se suelta más tarde de lo que se pulsó, para que no tiemble en el límite.
     */
    fun directions(v: Offset, current: Set<PadButton>): Set<PadButton> {
        val engaged = current.any { it in DIRECTIONS }
        if (v.getDistance() < if (engaged) DIGITAL_RELEASE else DIGITAL_ENGAGE) return emptySet()
        val ax = abs(v.x)
        val ay = abs(v.y)
        val keepH = PadButton.LEFT in current || PadButton.RIGHT in current
        val keepV = PadButton.UP in current || PadButton.DOWN in current
        val out = HashSet<PadButton>(2)
        if (ay < ax * (if (keepH) TAN_KEEP else TAN_ENTER)) out += if (v.x > 0f) PadButton.RIGHT else PadButton.LEFT
        if (ax < ay * (if (keepV) TAN_KEEP else TAN_ENTER)) out += if (v.y > 0f) PadButton.DOWN else PadButton.UP
        return out
    }
}
