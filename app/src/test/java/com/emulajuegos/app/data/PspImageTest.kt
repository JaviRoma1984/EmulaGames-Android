package com.emulajuegos.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PspImageTest {

    private class Bytes(private val data: ByteArray) : PspImage.Source {
        override val size: Long get() = data.size.toLong()
        override fun read(offset: Long, length: Int): ByteArray? =
            if (offset < 0 || offset + length > data.size) null else data.copyOfRange(offset.toInt(), offset.toInt() + length)
    }

    private fun put32(b: ByteArray, at: Int, value: Int) {
        b[at] = value.toByte(); b[at + 1] = (value shr 8).toByte()
        b[at + 2] = (value shr 16).toByte(); b[at + 3] = (value shr 24).toByte()
    }

    /** Una imagen ISO 9660 mínima: descriptor en el sector 16 y una carpeta raíz (sector 18) con estos nombres. */
    private fun iso(vararg names: String): ByteArray {
        val data = ByteArray(20 * 2048)
        val pvd = 16 * 2048
        data[pvd] = 1
        "CD001".toByteArray().copyInto(data, pvd + 1)
        data[pvd + 6] = 1
        data[pvd + 156] = 34 // registro de la raíz dentro del descriptor
        put32(data, pvd + 156 + 2, 18) // sector donde está la carpeta raíz
        put32(data, pvd + 156 + 10, 2048) // lo que ocupa
        var pos = 18 * 2048
        for (name in listOf(".", "..") + names) { // los dos primeros registros son «.» y «..»
            val id = when (name) { "." -> byteArrayOf(0); ".." -> byteArrayOf(1); else -> name.toByteArray() }
            val length = 33 + id.size + (if (id.size % 2 == 0) 1 else 0)
            data[pos] = length.toByte()
            data[pos + 32] = id.size.toByte()
            id.copyInto(data, pos + 33)
            pos += length
        }
        return data
    }

    @Test
    fun `una imagen con la carpeta PSP_GAME es de PSP`() {
        assertEquals(PspImage.Result.OK, PspImage.check(Bytes(iso("PSP_GAME", "UMD_DATA.BIN;1"))))
        assertEquals(PspImage.Result.OK, PspImage.check(Bytes(iso("psp_game")))) // da igual mayusculas y minusculas
    }

    /** Como [iso], pero con un archivo («DATOS.BIN») que dice empezar en el sector [extent] y ocupar [size] bytes. */
    private fun isoWithFile(extent: Int, size: Int): ByteArray {
        val data = iso("PSP_GAME", "DATOS.BIN;1")
        var pos = 18 * 2048
        while (data[pos].toInt() != 0) {
            val nameLength = data[pos + 32].toInt() and 0xFF
            if (String(data, pos + 33, nameLength).startsWith("DATOS.BIN")) {
                put32(data, pos + 2, extent)
                put32(data, pos + 10, size)
                break
            }
            pos += data[pos].toInt() and 0xFF
        }
        return data
    }

    @Test
    fun `una imagen a la que le falta un trozo se detecta y se dice cuanto`() {
        // el archivo acaba en 100 x 2048 + 1.000.000 = 1.204.800 y la imagen mide 40.960: faltan 1.163.840 bytes
        val cortada = Bytes(isoWithFile(100, 1_000_000))
        assertEquals(PspImage.Result.INCOMPLETE, PspImage.check(cortada))
        assertEquals(1_163_840L, PspImage.missingBytes(cortada))
        // lo que cabe entero, sea del tamano que sea, esta bien
        assertEquals(PspImage.Result.OK, PspImage.check(Bytes(isoWithFile(10, 1000))))
        // un sector de menos al final (el relleno que dejan muchos volcados) no cuenta
        val justa = Bytes(isoWithFile(19, 4096)) // acaba en 43.008, 2.048 mas alla de la imagen
        assertEquals(PspImage.Result.OK, PspImage.check(justa))
        assertEquals(0L, PspImage.missingBytes(justa))
    }

    @Test
    fun `una imagen de PS1 o PS2 no es de PSP`() {
        assertEquals(PspImage.Result.NOT_PSP, PspImage.check(Bytes(iso("SYSTEM.CNF;1", "SLUS_123.45;1"))))
    }

    @Test
    fun `un archivo estropeado, a ceros o demasiado corto no es una imagen`() {
        assertEquals(PspImage.Result.NOT_AN_IMAGE, PspImage.check(Bytes(ByteArray(4096)))) // el de mi prueba
        assertEquals(PspImage.Result.NOT_AN_IMAGE, PspImage.check(Bytes(ByteArray(2))))
        assertEquals(PspImage.Result.NOT_AN_IMAGE, PspImage.check(Bytes(ByteArray(0))))
        val sinRaiz = iso("PSP_GAME").also { put32(it, 16 * 2048 + 156 + 2, 0) }
        assertEquals(PspImage.Result.NOT_AN_IMAGE, PspImage.check(Bytes(sinRaiz)))
        val cortada = iso("PSP_GAME").copyOf(17 * 2048) // se corta antes de la carpeta raíz
        assertEquals(PspImage.Result.NOT_AN_IMAGE, PspImage.check(Bytes(cortada)))
    }

    @Test
    fun `los cso se aceptan por su cabecera y un pbp cortado no`() {
        assertEquals(PspImage.Result.OK, PspImage.check(Bytes(byteArrayOf(0x43, 0x49, 0x53, 0x4F, 0, 0, 0, 0))))
        assertEquals(PspImage.Result.NOT_AN_IMAGE, PspImage.check(Bytes(byteArrayOf(0, 0x50, 0x42, 0x50, 1, 0, 0, 0)))) // cabecera cortada
        assertEquals(PspImage.Result.NOT_AN_IMAGE, PspImage.check(Bytes(byteArrayOf(0x50, 0x4B, 3, 4, 0, 0, 0, 0)))) // un zip
    }

    /** Un EBOOT.PBP mínimo: cabecera con la posición de DATA.PSAR y, ahí, la firma de lo que lleva dentro. */
    private fun pbp(psarSignature: String?): ByteArray {
        val data = ByteArray(600)
        byteArrayOf(0, 0x50, 0x42, 0x50).copyInto(data, 0)
        data[4] = 0; data[5] = 0; data[6] = 1; data[7] = 0 // versión
        val psar = 512
        for (i in 0 until 8) put32(data, 8 + i * 4, 40) // el resto de trozos, vacíos
        put32(data, 8 + 7 * 4, if (psarSignature == null) data.size else psar)
        psarSignature?.toByteArray()?.copyInto(data, psar)
        return data
    }

    @Test
    fun `un EBOOT de PS1 de la tienda de PSP no se abre en el emulador de PSP`() {
        assertEquals(PspImage.Result.NOT_PSP, PspImage.check(Bytes(pbp("PSISOIMG0000"))))
        assertEquals(PspImage.Result.NOT_PSP, PspImage.check(Bytes(pbp("PSTITLEIMG000000"))))
    }

    @Test
    fun `un EBOOT de PSP o un programa casero si`() {
        assertEquals(PspImage.Result.OK, PspImage.check(Bytes(pbp("NPUMDIMG"))))
        assertEquals(PspImage.Result.OK, PspImage.check(Bytes(pbp(null)))) // sin DATA.PSAR, como los programas caseros
    }

    @Test
    fun `los EBOOT se llaman como su carpeta`() {
        assertEquals("Bloody Roar 2.pbp", Names.gameFileName("EBOOT.PBP", "Bloody Roar 2"))
        assertEquals("Daxter.pbp", Names.gameFileName("eboot.pbp", " Daxter "))
        assertEquals("EBOOT.PBP", Names.gameFileName("EBOOT.PBP", null)) // sin carpeta, se queda igual
        assertEquals("Juego.iso", Names.gameFileName("Juego.iso", "PSP")) // lo demas no se toca
        assertEquals("otro.pbp", Names.gameFileName("otro.pbp", "Carpeta"))
    }
}
