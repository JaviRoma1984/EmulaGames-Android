package com.emulajuegos.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NamesTest {

    @Test
    fun titleQuitaEtiquetasYExtension() {
        assertEquals("Pokemon Red", Names.titleFromFileName("Pokemon Red (USA, Europe) [!].gb"))
        assertEquals("Super Mario Land 2", Names.titleFromFileName("Super_Mario_Land_2 (Rev 1).gb"))
        assertEquals("Demo EmulaGames", Names.titleFromFileName("Demo EmulaGames.gb"))
    }

    @Test
    fun titleSinNadaTrasQuitarEtiquetasConservaElNombre() {
        assertEquals("(Beta)", Names.titleFromFileName("(Beta).gb"))
    }

    @Test
    fun safeFileNameNoPermiteRutas() {
        assertEquals("evil.gb", Names.safeFileName("../../evil.gb"))
        assertEquals("evil.gb", Names.safeFileName("..\\..\\evil.gb"))
        assertEquals("a_b.gb", Names.safeFileName("a:b.gb"))
        assertEquals("juego", Names.safeFileName("..."))
    }

    @Test
    fun extensionEnMinusculas() {
        assertEquals("gba", Names.extensionOf("Juego.GBA"))
        assertEquals("", Names.extensionOf("sin_extension"))
        assertEquals("gb", Names.extensionOf("a.b.c.gb"))
    }

    @Test
    fun safeKeyDejaSoloCaracteresSeguros() {
        assertEquals("gb_Demo_EmulaGames.gb", Names.safeKey("gb/Demo EmulaGames.gb"))
    }

    @Test
    fun cadaExtensionPerteneceAUnaSolaConsola() {
        assertEquals("gb", Consoles.byExtension("gb")?.id)
        assertEquals("gbc", Consoles.byExtension("GBC")?.id)
        assertEquals("gba", Consoles.byExtension("gba")?.id)
        assertNull(Consoles.byExtension("nes"))
        // Solo las imagenes de disco se comparten entre consolas (PSP y PlayStation): ahi se mira dentro
        val shared = Consoles.all.flatMap { it.extensions }.groupBy { it }.filterValues { it.size > 1 }.keys
        assertEquals(setOf("iso", "pbp"), shared)
        // y las de disco se miran siempre, tambien las que ya solo usa una consola (un .chd de PS2 no es de PS1)
        assertTrue(DiscSniffer.EXTENSIONS.containsAll(shared))
        assertTrue(DiscSniffer.EXTENSIONS.containsAll(setOf("chd", "cso")))
    }

    @Test
    fun todasLasConsolasUsanUnNucleoYUnMando() {
        assertTrue(Consoles.all.isNotEmpty())
        Consoles.all.forEach {
            assertTrue(it.coreLib.endsWith(".so"))
            assertTrue(it.screenAspect > 1f)
        }
    }
}
