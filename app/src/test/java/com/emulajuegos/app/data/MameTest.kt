package com.emulajuegos.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MameTest {

    /** La tabla de verdad de la app (assets/mame_juegos.txt), sacada del propio núcleo. */
    private fun realCatalog(): MameCatalog {
        val file = listOf("src/main/assets/mame_juegos.txt", "app/src/main/assets/mame_juegos.txt")
            .map { File(it) }.first { it.isFile }
        return MameCatalog.parse(file.readLines(Charsets.UTF_8).asSequence())
    }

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
    fun `con la tabla del nucleo salen los titulos de verdad sin los parentesis finales`() {
        val catalog = realCatalog()
        assertEquals("Tekken 3", MameTitles.titleOf("tekken3.zip", catalog))
        assertEquals("Bloody Roar 2", MameTitles.titleOf("bldyror2.zip", catalog))
        assertEquals("Metal Slug", MameTitles.titleOf("mslug.zip", catalog)) // los de la lista de arriba mandan
        assertEquals("Zzzz", MameTitles.titleOf("zzzz.zip", catalog)) // ni en la tabla: el nombre del archivo
        assertEquals("Foo", MameTitles.stripTrailingParentheses("Foo (World) (set 2)"))
        assertEquals("1941 - Counter Attack", MameTitles.stripTrailingParentheses("1941 - Counter Attack (World)"))
        assertEquals("(raro)", MameTitles.stripTrailingParentheses("(raro)")) // si no queda nada, se deja como esta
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
    fun `las recreativas no se guardan solas y las portatiles si`() {
        assertFalse(Consoles.MAME.resumable)
        assertTrue(Consoles.GB.resumable)
        assertTrue(Consoles.GBC.resumable)
        assertTrue(Consoles.GBA.resumable)
    }

    @Test
    fun `la tabla del nucleo sabe de que BIOS o padre depende cada juego`() {
        val catalog = realCatalog()
        assertTrue(catalog.size > 6000)
        assertEquals(listOf("mslug", "neogeo"), catalog.chain("mslug"))
        assertEquals(listOf("mslug5", "neogeo"), catalog.chain("MSLUG5")) // da igual mayusculas y minusculas
        assertEquals(listOf("bldyror2", "coh1002e"), catalog.chain("bldyror2")) // la BIOS de su placa, no neogeo
        assertEquals(listOf("tekken3"), catalog.chain("tekken3")) // sin padre
        assertTrue(catalog.isBios("neogeo"))
        assertTrue(catalog.isBios("coh1002e"))
        assertFalse(catalog.isBios("mslug"))
        assertEquals("Neo-Geo", catalog.description("neogeo"))
        assertFalse("mslug6 es de Atomiswave: no existe en este MAME", catalog.knows("mslug6"))
        assertTrue(catalog.knows("pbobble"))
    }

    @Test
    fun `la tabla se lee de lineas con tabuladores e ignora comentarios`() {
        val catalog = MameCatalog.parse(
            sequenceOf(
                "# comentario", "", "neogeo\t\t4000\tNeo-Geo",
                "mslug\tneogeo\t0\tMetal Slug", "mslugh\tmslug\t0\tMetal Slug (hack)", "linearota", "a\tb",
            ),
        )
        assertEquals(3, catalog.size)
        assertEquals(listOf("mslugh", "mslug", "neogeo"), catalog.chain("mslugh"))
        assertTrue(catalog.isBios("neogeo"))
        assertFalse(catalog.isBios("mslug"))
    }

    @Test
    fun `una cadena de padres que da la vuelta no se queda colgada`() {
        val catalog = MameCatalog.parse(sequenceOf("a\tb\t0\tA", "b\ta\t0\tB"))
        assertEquals(listOf("a", "b"), catalog.chain("a"))
    }

    @Test
    fun `las BIOS no son juegos pero se siguen copiando junto a ellos`() {
        val catalog = realCatalog()
        assertTrue(MameSupport.isBios("neogeo.zip"))
        assertTrue(MameSupport.isBios("NEOGEO.ZIP"))
        assertTrue(MameSupport.isBios("pgm.zip"))
        assertTrue(MameSupport.isBios("coh1002e.zip", catalog)) // la de Bloody Roar 2: solo la conoce la tabla
        assertFalse(MameSupport.isBios("mslug.zip", catalog))
        assertFalse(MameSupport.isBios("pacman.zip", catalog))

        fun game(file: String, support: Boolean = false) = Game(
            id = "mame/$file", console = Consoles.MAME, title = MameTitles.titleOf(file), fileName = file,
            sizeBytes = 1, isDemo = false, lastPlayed = null, file = null, uri = null, modified = 0,
            isSupportFile = support,
        )
        val snapshot = LibrarySnapshot(
            games = listOf(game("mslug2.zip"), game("neogeo.zip", support = true), game("pbobble.zip")),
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
    fun `el aviso de fallo dice exactamente que zip falta`() {
        val catalog = realCatalog()
        val inside = listOf("241-c1.c1", "241-m1.m1")

        // Metal Slug 2 sin la BIOS de Neo Geo
        val noNeogeo = MameSupport.explain("Metal Slug 2", "mslug2.zip", catalog, inside, listOf("mslug2.zip", "pbobble.zip"))
        assertTrue(noNeogeo, "neogeo.zip" in noNeogeo && "BIOS «Neo-Geo»" in noNeogeo && "no está" in noNeogeo)

        // Bloody Roar 2: la BIOS de su placa es otra (coh1002e), no neogeo
        val br2 = MameSupport.explain("Bloody Roar 2", "bldyror2.zip", catalog, emptyList(), listOf("bldyror2.zip", "neogeo.zip"))
        assertTrue(br2, "coh1002e.zip" in br2 && "Eighting / Raizing ZN-1" in br2)
        assertFalse(br2, "neogeo.zip" in br2)

        // Con la BIOS puesta (da igual mayúsculas) el aviso ya no dice que falte
        val conBios = MameSupport.explain("Metal Slug 2", "mslug2.zip", catalog, inside, listOf("mslug2.zip", "NeoGeo.zip"))
        assertFalse(conBios, "no está" in conBios)
        assertTrue(conBios, "neogeo.zip" in conBios && "no consigue arrancarlo" in conBios && "0.78" in conBios)

        // Juego sin padre y con todo en su sitio
        val solo = MameSupport.explain("Tekken 3", "tekken3.zip", catalog, emptyList(), listOf("tekken3.zip"))
        assertTrue(solo, "no necesita otros .zip" in solo && "no consigue arrancarlo" in solo)

        // Metal Slug 6 (Atomiswave): el núcleo no lo conoce
        val mslug6 = MameSupport.explain("Metal Slug 6", "mslug6.zip", catalog, emptyList(), listOf("mslug6.zip"))
        assertTrue(mslug6, "no conoce el juego" in mslug6 && "Atomiswave" in mslug6)
    }

    @Test
    fun `sin tabla el aviso usa los nombres de los archivos`() {
        val neo = listOf("241-c1.c1", "241-m1.m1", "241-v1.v1", "241-p1.p1")
        val sinBios = MameSupport.explain("Metal Slug 2", "mslug2.zip", null, neo, listOf("mslug2.zip", "pbobble.zip"))
        assertTrue(sinBios, "neogeo.zip" in sinBios && "Neo Geo" in sinBios && "no está" in sinBios)

        val conBios = MameSupport.explain("Metal Slug 2", "mslug2.zip", null, neo, listOf("mslug2.zip", "NeoGeo.zip"))
        assertFalse(conBios, "no está" in conBios)
        assertTrue(conBios, "sí está" in conBios && "0.78" in conBios)

        val otro = MameSupport.explain("Metal Slug 6", "mslug6.zip", null, listOf("ax3001f01.bin"), listOf("mslug6.zip"))
        assertTrue(otro, "padre" in otro && "Atomiswave" in otro)
    }

    @Test
    fun `cada consola tiene su extension y la lib del nucleo`() {
        assertEquals(setOf("gb", "gbc", "gba", "cue", "chd", "pbp", "iso", "cso", "zip"), Consoles.all.flatMap { it.extensions }.toSet())
        assertTrue(Consoles.MAME.coreLib.startsWith("lib") && Consoles.MAME.coreLib.endsWith(".so"))
    }
}
