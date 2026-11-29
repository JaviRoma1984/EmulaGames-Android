package com.emulajuegos.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaystationTest {

    private class Bytes(private val data: ByteArray) : PspImage.Source {
        override val size: Long get() = data.size.toLong()
        override fun read(offset: Long, length: Int): ByteArray? =
            if (offset < 0 || offset + length > data.size) null else data.copyOfRange(offset.toInt(), offset.toInt() + length)
    }

    private fun put32le(b: ByteArray, at: Int, value: Int) {
        b[at] = value.toByte(); b[at + 1] = (value shr 8).toByte()
        b[at + 2] = (value shr 16).toByte(); b[at + 3] = (value shr 24).toByte()
    }

    private fun put32be(b: ByteArray, at: Int, value: Int) {
        b[at] = (value shr 24).toByte(); b[at + 1] = (value shr 16).toByte()
        b[at + 2] = (value shr 8).toByte(); b[at + 3] = value.toByte()
    }

    /** Una entrada de la carpeta raíz de una imagen de prueba: una carpeta o un archivo con su contenido. */
    private class Item(val name: String, val directory: Boolean = false, val content: String = "")

    /** Imagen ISO 9660 mínima: descriptor en el sector 16, carpeta raíz en el 18 y los archivos desde el 19. */
    private fun iso(vararg items: Item): ByteArray {
        val data = ByteArray(40 * 2048)
        val pvd = 16 * 2048
        data[pvd] = 1
        "CD001".toByteArray().copyInto(data, pvd + 1)
        data[pvd + 6] = 1
        data[pvd + 156] = 34
        put32le(data, pvd + 156 + 2, 18)
        put32le(data, pvd + 156 + 10, 2048)
        var pos = 18 * 2048
        var nextSector = 19
        val all = listOf(Item(".", true), Item("..", true)) + items
        for (item in all) {
            val id = when (item.name) { "." -> byteArrayOf(0); ".." -> byteArrayOf(1); else -> item.name.toByteArray() }
            val length = 33 + id.size + (if (id.size % 2 == 0) 1 else 0)
            data[pos] = length.toByte()
            val bytes = item.content.toByteArray()
            val sector = if (item.directory || bytes.isEmpty()) 30 else nextSector++
            put32le(data, pos + 2, sector)
            put32le(data, pos + 10, if (item.directory) 2048 else bytes.size)
            data[pos + 25] = if (item.directory) 2 else 0
            data[pos + 32] = id.size.toByte()
            id.copyInto(data, pos + 33)
            bytes.copyInto(data, sector * 2048)
            pos += length
        }
        return data
    }

    @Test
    fun `una imagen iso se reconoce por lo que lleva en su raiz`() {
        val psp = iso(Item("PSP_GAME", directory = true), Item("UMD_DATA.BIN;1", content = "x"))
        val ps2 = iso(Item("SYSTEM.CNF;1", content = "BOOT2 = cdrom0:\\SLUS_200.62;1\r\nVER = 1.00\r\n"), Item("SLUS_200.62;1", content = "x"))
        val ps1 = iso(Item("SYSTEM.CNF;1", content = "BOOT = cdrom:\\SLES_017.22;1\r\nTCB = 4\r\nEVENT = 10\r\n"))
        val nada = iso(Item("LEEME.TXT;1", content = "hola"))
        assertEquals(DiscSniffer.Kind.PSP, DiscSniffer.sniff("iso", Bytes(psp)))
        assertEquals(DiscSniffer.Kind.PS2, DiscSniffer.sniff("ISO", Bytes(ps2)))
        assertEquals(DiscSniffer.Kind.PS1, DiscSniffer.sniff("iso", Bytes(ps1)))
        assertEquals(DiscSniffer.Kind.UNKNOWN, DiscSniffer.sniff("iso", Bytes(nada)))
        assertEquals(DiscSniffer.Kind.UNKNOWN, DiscSniffer.sniff("iso", Bytes(ByteArray(5000)))) // ni es una imagen
    }

    private fun chd(version: Int, unitBytes: Int): ByteArray {
        val h = ByteArray(124)
        "MComprHD".toByteArray().copyInto(h, 0)
        put32be(h, 8, 124)
        put32be(h, 12, version)
        put32be(h, 60, unitBytes)
        return h
    }

    @Test
    fun `un chd es de PlayStation si es un CD y de PlayStation 2 si es un DVD`() {
        assertEquals(DiscSniffer.Kind.PS1, DiscSniffer.sniff("chd", Bytes(chd(5, 2448))))
        assertEquals(DiscSniffer.Kind.PS2, DiscSniffer.sniff("chd", Bytes(chd(5, 2048))))
        assertEquals(DiscSniffer.Kind.UNKNOWN, DiscSniffer.sniff("chd", Bytes(chd(4, 2448)))) // versiones viejas: no se miran
        assertEquals(DiscSniffer.Kind.UNKNOWN, DiscSniffer.sniff("chd", Bytes(ByteArray(124)))) // no es un chd
    }

    private fun pbp(signature: String): ByteArray {
        val data = ByteArray(600)
        byteArrayOf(0, 0x50, 0x42, 0x50).copyInto(data, 0)
        for (i in 0 until 8) put32le(data, 8 + i * 4, 40)
        put32le(data, 8 + 7 * 4, 512)
        signature.toByteArray().copyInto(data, 512)
        return data
    }

    private fun cso(totalBytes: Long): ByteArray {
        val h = ByteArray(24)
        "CISO".toByteArray().copyInto(h, 0)
        for (i in 0 until 8) h[8 + i] = (totalBytes shr (8 * i)).toByte()
        return h
    }

    @Test
    fun `pbp, cso y cue se reparten entre las consolas`() {
        assertEquals(DiscSniffer.Kind.PS1, DiscSniffer.sniff("pbp", Bytes(pbp("PSISOIMG0000")))) // los EBOOT de PS1 de la tienda de PSP
        assertEquals(DiscSniffer.Kind.PSP, DiscSniffer.sniff("pbp", Bytes(pbp("NPUMDIMG"))))
        assertEquals(DiscSniffer.Kind.PSP, DiscSniffer.sniff("cso", Bytes(cso(700L * 1024 * 1024))))
        assertEquals(DiscSniffer.Kind.PS2, DiscSniffer.sniff("cso", Bytes(cso(4_000_000_000L)))) // no cabe en un UMD
        assertEquals(DiscSniffer.Kind.PS1, DiscSniffer.sniff("cue", Bytes(ByteArray(0)))) // solo mira el nombre
        assertEquals(DiscSniffer.Kind.UNKNOWN, DiscSniffer.sniff("zip", Bytes(ByteArray(100))))
    }

    @Test
    fun `la BIOS se reconoce por su nombre y su tamano`() {
        assertEquals(BiosFiles.Kind.PS1, BiosFiles.kindOf("scph1001.bin", 524_288))
        assertEquals(BiosFiles.Kind.PS1, BiosFiles.kindOf("SCPH5501.BIN", 524_288)) // da igual mayusculas y minusculas
        assertEquals(BiosFiles.Kind.PS2, BiosFiles.kindOf("scph70012.bin", 4_194_304))
        assertEquals(BiosFiles.Kind.PS2, BiosFiles.kindOf("SCPH-39001.bin", 4_194_304))
        assertEquals(BiosFiles.Kind.PS2_EXTRA, BiosFiles.kindOf("scph70012.rom1", 1024))
        assertNull(BiosFiles.kindOf("juego.bin", 4_194_304)) // un .bin cualquiera no es una BIOS
        assertNull(BiosFiles.kindOf("scph1001.bin", 1000)) // tamaño que no es de BIOS
        assertTrue(BiosFiles.isSupport("Juego (USA).bin", 700_000_000)) // datos de un .cue: no es un «archivo sin reconocer»
        assertFalse(BiosFiles.isSupport("notas.txt", 10))
    }

    @Test
    fun `un cue dice que archivos de datos usa`() {
        val cue = "FILE \"Juego (USA) (Track 1).bin\" BINARY\r\n  TRACK 01 MODE2/2352\r\n    INDEX 01 00:00:00\r\n" +
            "FILE \"Juego (USA) (Track 2).bin\" BINARY\r\n  TRACK 02 AUDIO\r\n    INDEX 01 00:00:00\r\n" +
            "file otro.bin binary\r\n"
        assertEquals(listOf("Juego (USA) (Track 1).bin", "Juego (USA) (Track 2).bin", "otro.bin"), CueSheet.files(cue))
        assertEquals(listOf("a.bin"), CueSheet.files("FILE \"C:\\\\roms\\\\a.bin\" BINARY\nFILE \"a.bin\" BINARY")) // sin carpetas ni repetidos
        assertEquals(emptyList<String>(), CueSheet.files("REM nada\nTRACK 01 AUDIO"))
    }

    @Test
    fun `las consolas de Sony se juegan de lado con sus palancas y la PS2 pide BIOS`() {
        for (c in listOf(Consoles.PS1, Consoles.PS2)) {
            assertTrue(c.landscape)
            assertTrue(c.analog && c.twoSticks && c.bigFiles)
            assertTrue(c.coreLib.startsWith("lib") && c.coreLib.endsWith(".so"))
        }
        assertFalse(Consoles.PSP.twoSticks) // la PSP solo tiene una palanca
        assertTrue(Consoles.PS2.needsBios)
        assertFalse(Consoles.PS1.needsBios) // la PS1 va con una BIOS de emergencia
        assertTrue(Consoles.PS1.resumable) // el nucleo de PS1 guarda estados pequenos
        assertFalse(Consoles.PS2.resumable)
        assertTrue(Consoles.PS2.coreOptions.contains("armsx2_renderer" to "OpenGL"))
    }
}
