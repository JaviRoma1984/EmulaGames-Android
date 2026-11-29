package com.emulajuegos.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PspTest {

    @Test
    fun `las imagenes de PSP se reparten en la consola PSP`() {
        // Las imagenes de disco pueden ser de PSP, PlayStation o PlayStation 2: se decide mirando dentro del archivo
        assertEquals(listOf(Consoles.PS1, Consoles.PS2, Consoles.PSP), Consoles.candidates("iso").sortedBy { it.id })
        assertEquals(setOf(Consoles.PSP, Consoles.PS1), Consoles.candidates("PBP").toSet())
        assertTrue(Consoles.PSP in Consoles.candidates("cso"))
        assertEquals(Consoles.PS1, Consoles.byExtension("cue")) // este solo es de PlayStation
        assertNull(Consoles.byExtension("iso")) // ambiguo
        assertNull(Consoles.byExtension("bin")) // los .bin son los datos de un .cue: no son juegos por si solos
        assertEquals(Consoles.all.size, Consoles.all.map { it.id }.toSet().size) // ids distintos
        assertTrue(Consoles.PSP in Consoles.all)
    }

    @Test
    fun `la PSP se juega de lado con palanca, sin autoguardado y con juegos grandes`() {
        val psp = Consoles.PSP
        assertTrue(psp.landscape)
        assertTrue(psp.analog)
        assertTrue(psp.bigFiles)
        assertFalse(psp.resumable)
        assertFalse(psp.arcade)
        assertEquals(16f / 9f, psp.screenAspect, 0.001f)
        assertTrue(psp.coreLib.startsWith("lib") && psp.coreLib.endsWith(".so"))
        // LibretroDroid solo pinta con OpenGL ES: el nucleo no debe elegir Vulkan por su cuenta
        assertTrue(psp.coreOptions.contains("ppsspp_backend" to "opengl"))
        // Las demas consolas siguen como estaban
        assertFalse(Consoles.GBA.analog || Consoles.MAME.analog || Consoles.GB.analog)
        assertFalse(Consoles.GBA.bigFiles || Consoles.MAME.bigFiles)
        assertTrue(Consoles.MAME.arcade)
    }

    private fun zipOf(vararg entries: Pair<String, String?>): ByteArrayInputStream {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, content) in entries) {
                zip.putNextEntry(ZipEntry(name))
                if (content != null) zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return ByteArrayInputStream(out.toByteArray())
    }

    @Test
    fun `los archivos de sistema se descomprimen dentro de su carpeta y nada sale de ella`() {
        val base = Files.createTempDirectory("psp-test").toFile()
        try {
            val dest = java.io.File(base, "sistema")
            dest.mkdirs()
            PspAssets.unzip(
                zipOf(
                    "PPSSPP/" to null,
                    "PPSSPP/ppge_atlas.zim" to "atlas",
                    "PPSSPP/flash0/font/ltn0.pgf" to "fuente",
                    "../fuera.txt" to "no debe salir",
                    "PPSSPP/../../fuera2.txt" to "tampoco",
                ),
                dest,
            )
            assertEquals("atlas", java.io.File(dest, "PPSSPP/ppge_atlas.zim").readText())
            assertEquals("fuente", java.io.File(dest, "PPSSPP/flash0/font/ltn0.pgf").readText())
            assertFalse(java.io.File(base, "fuera.txt").exists())
            assertFalse(java.io.File(base.parentFile, "fuera2.txt").exists())
            assertFalse(java.io.File(base, "fuera2.txt").exists())
        } finally {
            base.deleteRecursively()
        }
    }

    @Test
    fun `el zip de archivos de sistema que lleva la app trae lo imprescindible`() {
        val file = listOf("src/main/assets/psp/PPSSPP.zip", "app/src/main/assets/psp/PPSSPP.zip")
            .map { java.io.File(it) }.first { it.isFile }
        val names = java.util.zip.ZipFile(file).use { zip -> zip.entries().asSequence().map { it.name }.toList() }
        assertTrue("ppge_atlas.zim" in names.map { it.substringAfterLast('/') })
        assertTrue(names.all { it.startsWith("PPSSPP/") })
        assertTrue(names.none { ".." in it.split('/') })
    }
}
