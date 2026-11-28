package com.emulajuegos.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MameTest {

    @Test
    fun `las recreativas conocidas salen con su titulo`() {
        assertEquals("Pac-Man", MameTitles.titleOf("pacman.zip"))
        assertEquals("Street Fighter II: The World Warrior", MameTitles.titleOf("sf2.zip"))
        assertEquals("Metal Slug", MameTitles.titleOf("MSLUG.ZIP")) // da igual mayusculas y minusculas
    }

    @Test
    fun `las desconocidas salen con el nombre del archivo y mayuscula inicial`() {
        assertEquals("Sf2ua", MameTitles.titleOf("sf2ua.zip"))
        assertEquals("Mi juego raro", MameTitles.titleOf("mi_juego_raro.zip"))
    }

    @Test
    fun `los zip son de MAME y se juegan de lado`() {
        assertEquals(Consoles.MAME, Consoles.byExtension("zip"))
        assertEquals(Consoles.MAME, Consoles.byExtension("ZIP"))
        assertTrue(Consoles.MAME.landscape)
        assertTrue(Consoles.GBA.landscape)
        assertFalse(Consoles.GB.landscape)
        assertFalse(Consoles.GBC.landscape)
    }

    @Test
    fun `cada consola tiene su extension y la lib del nucleo`() {
        assertEquals(setOf("gb", "gbc", "gba", "zip"), Consoles.all.flatMap { it.extensions }.toSet())
        assertTrue(Consoles.MAME.coreLib.startsWith("lib") && Consoles.MAME.coreLib.endsWith(".so"))
    }
}
