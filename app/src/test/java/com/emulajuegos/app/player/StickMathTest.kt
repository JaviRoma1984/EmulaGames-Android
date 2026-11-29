package com.emulajuegos.app.player

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StickMathTest {

    @Test
    fun `la zona muerta no manda nada y despues el recorrido se reescala`() {
        assertEquals(Offset.Zero, StickMath.analog(Offset(0.05f, -0.05f)))
        assertEquals(Offset.Zero, StickMath.analog(Offset(0.10f, 0f))) // justo en el borde de la zona muerta
        val half = StickMath.analog(Offset(0.55f, 0f)) // (0,55 - 0,10) / 0,90 = 0,5
        assertEquals(0.5f, half.x, 0.001f)
        assertEquals(0f, half.y, 0.001f)
        assertEquals(1f, StickMath.analog(Offset(1f, 0f)).x, 0.001f)
    }

    @Test
    fun `la zona muerta conserva el angulo`() {
        val o = StickMath.analog(Offset(0.6f, 0.6f))
        assertEquals(o.x, o.y, 0.0001f)
        assertTrue(o.getDistance() in 0.80f..0.85f) // (0,8485 - 0,1) / 0,9 = 0,83
    }

    @Test
    fun `la palanca pulsa las direcciones de la cruceta`() {
        assertEquals(setOf(PadButton.RIGHT), StickMath.directions(Offset(0.8f, 0f), emptySet()))
        assertEquals(setOf(PadButton.UP), StickMath.directions(Offset(0f, -0.8f), emptySet()))
        assertEquals(setOf(PadButton.LEFT), StickMath.directions(Offset(-0.9f, 0.1f), emptySet()))
        assertEquals(setOf(PadButton.DOWN, PadButton.RIGHT), StickMath.directions(Offset(0.6f, 0.6f), emptySet()))
        assertEquals(setOf(PadButton.UP, PadButton.LEFT), StickMath.directions(Offset(-0.5f, -0.5f), emptySet()))
    }

    @Test
    fun `un empujon casi recto no da diagonal`() {
        assertEquals(setOf(PadButton.RIGHT), StickMath.directions(Offset(0.8f, 0.29f), emptySet())) // unos 20 grados
        assertEquals(setOf(PadButton.RIGHT, PadButton.DOWN), StickMath.directions(Offset(0.8f, 0.46f), emptySet())) // 30
    }

    @Test
    fun `la histeresis evita que parpadee en el limite`() {
        // sin pulsar hace falta 0,45; pulsada, se mantiene hasta bajar de 0,30
        assertEquals(emptySet<PadButton>(), StickMath.directions(Offset(0.40f, 0f), emptySet()))
        assertEquals(setOf(PadButton.RIGHT), StickMath.directions(Offset(0.50f, 0f), emptySet()))
        assertEquals(setOf(PadButton.RIGHT), StickMath.directions(Offset(0.35f, 0f), setOf(PadButton.RIGHT)))
        assertEquals(emptySet<PadButton>(), StickMath.directions(Offset(0.25f, 0f), setOf(PadButton.RIGHT)))
        // el angulo tambien: con la derecha pulsada se mantiene aunque el dedo suba casi hasta 70 grados
        assertEquals(setOf(PadButton.UP), StickMath.directions(Offset(0.2f, -0.55f), emptySet()))
        assertEquals(
            setOf(PadButton.RIGHT, PadButton.UP),
            StickMath.directions(Offset(0.2f, -0.5f), setOf(PadButton.RIGHT)),
        )
    }
}
