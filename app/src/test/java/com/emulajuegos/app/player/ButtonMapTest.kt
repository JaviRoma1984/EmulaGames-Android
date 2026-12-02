package com.emulajuegos.app.player

import com.emulajuegos.app.data.Consoles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ButtonMapTest {

    @Test
    fun `sin cambios cada boton del mando hace lo suyo`() {
        val map = ButtonMap()
        assertEquals(setOf(PadButton.B, PadButton.UP), map.apply(setOf(PadButton.B, PadButton.UP)))
        assertEquals("", map.encode())
    }

    @Test
    fun `elegir un boton del mando intercambia con el que lo hacia`() {
        val map = ButtonMap().assign(target = PadButton.B, source = PadButton.A) // la ✕, en el botón de la derecha
        assertEquals(PadButton.B, map.target(PadButton.A))
        assertEquals(PadButton.A, map.target(PadButton.B)) // el de abajo se queda con el ○
        assertEquals(PadButton.A, map.source(PadButton.B))
        assertEquals(setOf(PadButton.B, PadButton.LEFT), map.apply(setOf(PadButton.A, PadButton.LEFT)))
    }

    @Test
    fun `despues de muchos cambios ningun boton del juego se queda sin sitio`() {
        val map = ButtonMap()
            .assign(PadButton.B, PadButton.A)
            .assign(PadButton.L, PadButton.A)
            .assign(PadButton.SELECT, PadButton.X)
            .assign(PadButton.START, PadButton.L2)
            .assign(PadButton.B, PadButton.R)
        assertEquals(ButtonMap.REMAPPABLE, ButtonMap.REMAPPABLE.map { map.target(it) }.toSet())
        ButtonMap.REMAPPABLE.forEach { assertEquals(it, map.target(map.source(it))) }
        assertEquals(PadButton.R, map.source(PadButton.B))
    }

    @Test
    fun `elegir el que ya lo hace o un boton de movimiento no cambia nada`() {
        assertEquals(ButtonMap(), ButtonMap().assign(PadButton.A, PadButton.A))
        assertEquals(ButtonMap(), ButtonMap().assign(PadButton.A, PadButton.UP))
        assertEquals(ButtonMap(), ButtonMap().assign(PadButton.UP, PadButton.A))
        // y volver a ponerlo como venía deja la lista de cambios vacía
        assertEquals(ButtonMap(), ButtonMap().assign(PadButton.B, PadButton.A).assign(PadButton.B, PadButton.B))
    }

    @Test
    fun `se guarda y se vuelve a leer igual`() {
        val map = ButtonMap().assign(PadButton.B, PadButton.A).assign(PadButton.L2, PadButton.START)
        assertEquals(map, ButtonMap.decode(map.encode()))
    }

    @Test
    fun `lo guardado que este estropeado se ignora`() {
        assertEquals(ButtonMap(), ButtonMap.decode(null))
        assertEquals(ButtonMap(), ButtonMap.decode("A>B")) // el B se perdería
        assertEquals(ButtonMap(), ButtonMap.decode("A>Z,Z>A"))
        assertEquals(ButtonMap(), ButtonMap.decode("UP>A,A>UP"))
        assertEquals(ButtonMap(), ButtonMap.decode("cualquier cosa"))
    }

    @Test
    fun `cada consola ofrece sus botones con sus nombres`() {
        fun buttons(console: com.emulajuegos.app.data.ConsoleDef) = ButtonNames.gameButtons(console).map { it.first }
        assertEquals(listOf(PadButton.A, PadButton.B, PadButton.START, PadButton.SELECT), buttons(Consoles.GB))
        assertEquals(6, buttons(Consoles.GBA).size)
        assertEquals(10, buttons(Consoles.PS1).toSet().size)
        assertEquals(8, buttons(Consoles.PSP).toSet().size)
        assertEquals("Moneda", ButtonNames.gameButtons(Consoles.MAME).first { it.first == PadButton.SELECT }.second)
        listOf(Consoles.GB, Consoles.GBC, Consoles.GBA, Consoles.PSP, Consoles.PS1, Consoles.MAME).forEach { console ->
            assertTrue(ButtonMap.REMAPPABLE.containsAll(buttons(console)))
        }
    }

    @Test
    fun `los botones del mando se llaman como en el que se tiene en la mano`() {
        assertEquals("SL", ButtonNames.onPad(PadButton.L, PadKind.JOYCON_SIDEWAYS))
        assertEquals("L1", ButtonNames.onPad(PadButton.L, PadKind.GAMEPAD))
        assertEquals("Botón de la derecha", ButtonNames.onPad(PadButton.A, PadKind.JOYCON_SIDEWAYS))
    }
}
