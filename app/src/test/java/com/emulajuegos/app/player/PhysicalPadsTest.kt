package com.emulajuegos.app.player

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class PhysicalPadsTest {

    private val izquierdo = 11
    private val derecho = 12

    private fun move(left: Offset = Offset.Zero, right: Offset = Offset.Zero, buttons: Set<PadButton> = emptySet()) =
        GamepadInput.State(buttons, left, right)

    @Test
    fun `mover la palanca de un Joy-Con no suelta la del otro`() {
        val pads = PhysicalPads()
        pads.move(izquierdo, move(left = Offset(1f, 0f)))
        pads.move(derecho, move(right = Offset(0f, -1f))) // el derecho no tiene palanca izquierda: la manda a cero
        assertEquals(Offset(1f, 0f), pads.left())
        assertEquals(Offset(0f, -1f), pads.right())
        pads.move(izquierdo, move()) // se suelta la izquierda
        assertEquals(Offset.Zero, pads.left())
        assertEquals(Offset(0f, -1f), pads.right())
    }

    @Test
    fun `los botones de los dos mandos se suman y cada uno suelta los suyos`() {
        val pads = PhysicalPads()
        pads.key(izquierdo, PadButton.UP, down = true)
        pads.key(derecho, PadButton.A, down = true)
        pads.move(derecho, move(buttons = setOf(PadButton.R2)))
        assertEquals(setOf(PadButton.UP, PadButton.A), pads.keyButtons())
        assertEquals(setOf(PadButton.R2), pads.axisButtons())
        pads.key(derecho, PadButton.A, down = false)
        assertEquals(setOf(PadButton.UP), pads.keyButtons())
    }

    @Test
    fun `solo las palancas marcadas hacen tambien de cruceta`() {
        val pads = PhysicalPads()
        pads.move(izquierdo, move(left = Offset(1f, 0f))) // un mando normal: su palanca no es cruceta
        assertEquals(Offset.Zero, pads.dpadStick())
        pads.move(derecho, GamepadInput.State(emptySet(), Offset(0f, 1f), Offset.Zero, stickAsDpad = true))
        assertEquals(Offset(0f, 1f), pads.dpadStick())
    }

    @Test
    fun `un mando que se desconecta suelta lo suyo y nada mas`() {
        val pads = PhysicalPads()
        pads.key(izquierdo, PadButton.LEFT, down = true)
        pads.move(izquierdo, move(left = Offset(-1f, 0f)))
        pads.key(derecho, PadButton.B, down = true)
        pads.remove(izquierdo)
        assertEquals(setOf(PadButton.B), pads.keyButtons())
        assertEquals(Offset.Zero, pads.left())
        pads.clear()
        assertEquals(emptySet<PadButton>(), pads.keyButtons())
    }
}
