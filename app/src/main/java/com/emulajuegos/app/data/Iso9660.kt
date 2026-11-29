package com.emulajuegos.app.data

/** Lo mínimo de una imagen ISO 9660 para saber qué lleva en su carpeta raíz (sectores de 2048 bytes). */
object Iso9660 {

    /** Una entrada de la carpeta raíz: dónde empieza (en sectores) y cuánto ocupa. */
    class Entry(val name: String, val extent: Long, val size: Long, val isDirectory: Boolean)

    private const val SECTOR = 2048

    /** Lo que hay en la carpeta raíz, o null si no es una imagen ISO 9660 (o está cortada o estropeada). */
    fun rootEntries(source: PspImage.Source): List<Entry>? {
        // Descriptor primario: sector 16, byte 1 y «CD001».
        val pvd = source.read(16L * SECTOR, SECTOR) ?: return null
        if (pvd[0] != 1.toByte() || String(pvd, 1, 5, Charsets.ISO_8859_1) != "CD001") return null

        // Registro de la carpeta raíz, dentro del descriptor (posición 156): dónde está y cuánto ocupa.
        val extent = le32(pvd, 156 + 2)
        val dirSize = le32(pvd, 156 + 10)
        if (extent <= 0 || dirSize <= 0 || dirSize > 1L shl 20) return null
        val dir = source.read(extent * SECTOR, dirSize.toInt()) ?: return null

        val out = ArrayList<Entry>()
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
                val flags = dir[pos + 25].toInt() and 0xFF
                val name = String(dir, pos + 33, nameLength, Charsets.ISO_8859_1).substringBefore(';')
                out += Entry(name, le32(dir, pos + 2), le32(dir, pos + 10), isDirectory = flags and 2 != 0)
            }
            pos += recordLength
        }
        return out
    }

    /** Los primeros [max] bytes de un archivo de la imagen (o menos, si es más corto); null si no se puede leer. */
    fun readFile(source: PspImage.Source, entry: Entry, max: Int): ByteArray? {
        val length = minOf(entry.size, max.toLong()).toInt()
        if (length <= 0) return ByteArray(0)
        return source.read(entry.extent * SECTOR, length)
    }

    private fun le32(b: ByteArray, at: Int): Long =
        (b[at].toLong() and 0xFF) or ((b[at + 1].toLong() and 0xFF) shl 8) or
            ((b[at + 2].toLong() and 0xFF) shl 16) or ((b[at + 3].toLong() and 0xFF) shl 24)
}
