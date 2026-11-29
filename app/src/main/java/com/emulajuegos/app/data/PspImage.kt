package com.emulajuegos.app.data

import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * Comprobación previa de un juego de PSP. Con un archivo que no es de PSP (una imagen de PS1 o de PS2, un
 * archivo estropeado o a medias...) el núcleo no da error: arranca igualmente y se cae la app entera. Por eso se
 * mira antes de copiarlo y de abrirlo:
 *  - `.pbp` empieza por «\0PBP» y `.cso` por «CISO»: no se puede mirar más dentro sin descomprimirlos.
 *  - `.iso`: tiene que ser una imagen ISO 9660 con la carpeta «PSP_GAME» en la raíz (las de PS1 y PS2 llevan
 *    «SYSTEM.CNF» en su lugar).
 */
object PspImage {

    enum class Result {
        /** Parece un juego de PSP. */
        OK,

        /** No es una imagen de disco (está estropeado, incompleto o es otra cosa). */
        NOT_AN_IMAGE,

        /** Es una imagen de disco, pero de otra consola (PS1, PS2...). */
        NOT_PSP,

        /** Es un juego de PSP, pero al archivo le falta un trozo (copia o descarga a medias): el emulador se caería. */
        INCOMPLETE,
    }

    /** Lo mínimo para mirar una imagen: su tamaño y leer un trozo en cualquier punto. */
    interface Source {
        val size: Long

        /** [length] bytes desde [offset], o null si no se pueden leer enteros. */
        fun read(offset: Long, length: Int): ByteArray?
    }

    class ChannelSource(private val channel: FileChannel) : Source {
        override val size: Long get() = channel.size()

        override fun read(offset: Long, length: Int): ByteArray? {
            if (offset < 0 || length < 0 || offset + length > size) return null
            val buffer = ByteBuffer.allocate(length)
            var position = offset
            while (buffer.hasRemaining()) {
                val n = channel.read(buffer, position)
                if (n < 0) return null
                position += n
            }
            return buffer.array()
        }
    }

    private const val SECTOR = 2048
    private val PBP_MAGIC = byteArrayOf(0, 0x50, 0x42, 0x50)
    private val CSO_MAGIC = byteArrayOf(0x43, 0x49, 0x53, 0x4F)

    fun check(source: Source): Result {
        val head = source.read(0, 4) ?: return Result.NOT_AN_IMAGE
        if (head.contentEquals(PBP_MAGIC)) return checkPbp(source)
        if (head.contentEquals(CSO_MAGIC)) return Result.OK

        // Descriptor primario de ISO 9660: en el sector 16, byte 1 y «CD001».
        val pvd = source.read(16L * SECTOR, SECTOR) ?: return Result.NOT_AN_IMAGE
        if (pvd[0] != 1.toByte() || String(pvd, 1, 5, Charsets.ISO_8859_1) != "CD001") return Result.NOT_AN_IMAGE

        // Registro de la carpeta raíz, dentro del descriptor (posición 156): dónde está y cuánto ocupa.
        val extent = le32(pvd, 156 + 2)
        val dirSize = le32(pvd, 156 + 10)
        if (extent <= 0 || dirSize <= 0 || dirSize > 1 shl 20) return Result.NOT_AN_IMAGE
        val dir = source.read(extent.toLong() * SECTOR, dirSize) ?: return Result.NOT_AN_IMAGE

        var pos = 0
        while (pos < dir.size) {
            val recordLength = dir[pos].toInt() and 0xFF
            if (recordLength == 0) { // relleno hasta el final del sector
                pos = (pos / SECTOR + 1) * SECTOR
                continue
            }
            if (pos + 33 > dir.size) break
            val nameLength = dir[pos + 32].toInt() and 0xFF
            if (pos + 33 + nameLength <= dir.size) {
                val name = String(dir, pos + 33, nameLength, Charsets.ISO_8859_1).substringBefore(';').uppercase()
                if (name == "PSP_GAME") return if (missingBytes(source) > 0) Result.INCOMPLETE else Result.OK
            }
            pos += recordLength
        }
        return Result.NOT_PSP
    }

    /**
     * Cuántos bytes le faltan al archivo para tener todo lo que dice su propio índice (donde acaba el último archivo
     * de la imagen); 0 si está entero, si solo le falta el relleno del final (un par de sectores) o si no se puede saber.
     */
    fun missingBytes(source: Source): Long {
        val end = Iso9660.dataEnd(source) ?: return 0L
        val missing = end - source.size
        return if (missing > 2L * SECTOR) missing else 0L
    }

    /**
     * Un EBOOT.PBP puede ser un juego de PSP o un juego de PS1 «de la tienda» (formato POPS): los de PS1 llevan
     * dentro (en DATA.PSAR, el último trozo) una imagen de disco que empieza por «PSISOIMG» o «PSTITLEIMG», y el
     * emulador de PSP no sabe abrirlos.
     */
    private fun checkPbp(source: Source): Result {
        val header = source.read(0, 40) ?: return Result.NOT_AN_IMAGE
        val psar = le32(header, 36).toLong() and 0xFFFFFFFFL // la última de las 8 posiciones de la cabecera
        if (psar in 40 until source.size - 12) {
            val signature = source.read(psar, 12)?.let { String(it, Charsets.ISO_8859_1) }.orEmpty()
            if (signature.startsWith("PSISOIMG") || signature.startsWith("PSTITLEIMG")) return Result.NOT_PSP
        }
        return Result.OK
    }

    private fun le32(b: ByteArray, at: Int): Int =
        (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8) or
            ((b[at + 2].toInt() and 0xFF) shl 16) or ((b[at + 3].toInt() and 0xFF) shl 24)
}
