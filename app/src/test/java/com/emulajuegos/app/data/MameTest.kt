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
    fun `las recreativas no tienen guardado en ranuras y las portatiles si`() {
        assertFalse(Consoles.MAME.saveSlots)
        assertTrue(Consoles.GB.saveSlots)
        assertTrue(Consoles.GBC.saveSlots)
        assertTrue(Consoles.GBA.saveSlots)
    }

    @Test
    fun `las BIOS no son juegos pero se siguen copiando junto a ellos`() {
        assertTrue(MameSupport.isBios("neogeo.zip"))
        assertTrue(MameSupport.isBios("NEOGEO.ZIP"))
        assertTrue(MameSupport.isBios("pgm.zip"))
        assertFalse(MameSupport.isBios("mslug.zip"))
        assertFalse(MameSupport.isBios("pacman.zip"))

        fun game(file: String) = Game(
            id = "mame/$file", console = Consoles.MAME, title = MameTitles.titleOf(file), fileName = file,
            sizeBytes = 1, isDemo = false, lastPlayed = null, file = null, uri = null, modified = 0,
        )
        val snapshot = LibrarySnapshot(
            games = listOf(game("mslug2.zip"), game("neogeo.zip"), game("pbobble.zip")),
            unknownFiles = emptyList(), foundInFolder = 2, folderReadable = true,
        )
        assertEquals(listOf("mslug2.zip", "pbobble.zip"), snapshot.of(Consoles.MAME).map { it.fileName })
        assertEquals(3, snapshot.allOf(Consoles.MAME).size) // la BIOS sigue ahi para copiarla junto al juego
    }

    @Test
    fun `se reconocen los juegos de Neo Geo por los archivos de su zip`() {
        // Nombres reales de mslug2.zip y mslug5.zip
        assertTrue(MameSupport.looksLikeNeoGeo(listOf("241-c1.c1", "241-c2.c2", "241-m1.m1", "241-p1.p1", "241-s1.s1", "241-v1.v1")))
        assertTrue(MameSupport.looksLikeNeoGeo(listOf("268-c1c.c1", "268-c2c.c2", "268-m1.m1", "268-v1c.v1", "268-s1.s1")))
        // CPS-1 (dino.zip), Taito/Namco y Atomiswave (mslug6.zip) no lo son
        assertFalse(MameSupport.looksLikeNeoGeo(listOf("bprg1.11d", "buf1", "cd-1m.3a", "cd-2m.4a")))
        assertFalse(MameSupport.looksLikeNeoGeo(listOf("pb-1c18.bin", "pb-ic14.bin", "pb-ic2.bin")))
        assertFalse(MameSupport.looksLikeNeoGeo(listOf("ax3001f01.bin", "ax3001m01.mrom1", "ax3001p01.fmem1")))
    }

    @Test
    fun `el aviso de fallo dice que falta la BIOS de Neo Geo`() {
        val neo = listOf("241-c1.c1", "241-m1.m1", "241-v1.v1", "241-p1.p1")
        val sinBios = MameSupport.explain("Metal Slug 2", neo, listOf("mslug2.zip", "pbobble.zip"))
        assertTrue(sinBios, "neogeo.zip" in sinBios && "Neo Geo" in sinBios && "no está" in sinBios)

        val conBios = MameSupport.explain("Metal Slug 2", neo, listOf("mslug2.zip", "NeoGeo.zip"))
        assertFalse(conBios, "no está" in conBios)
        assertTrue(conBios, "sí está" in conBios && "0.78" in conBios)

        val otro = MameSupport.explain("Metal Slug 6", listOf("ax3001f01.bin"), listOf("mslug6.zip"))
        assertTrue(otro, "padre" in otro && "Atomiswave" in otro)
    }

    @Test
    fun `cada consola tiene su extension y la lib del nucleo`() {
        assertEquals(setOf("gb", "gbc", "gba", "zip"), Consoles.all.flatMap { it.extensions }.toSet())
        assertTrue(Consoles.MAME.coreLib.startsWith("lib") && Consoles.MAME.coreLib.endsWith(".so"))
    }
}
