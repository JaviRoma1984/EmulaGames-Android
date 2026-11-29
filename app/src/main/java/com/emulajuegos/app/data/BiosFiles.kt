package com.emulajuegos.app.data

/**
 * Las BIOS de PlayStation y PlayStation 2 son el firmware de la consola: tienen derechos de Sony, así que ni se
 * incluyen en la app ni se bajan de ningún sitio. Si el usuario las pone en su carpeta de juegos (sacadas de su
 * propia consola), aquí se reconocen por su nombre y su tamaño y la app las copia a donde las busca el núcleo.
 */
object BiosFiles {

    enum class Kind {
        /** BIOS de PlayStation (512 KB): sin ella el núcleo usa una de emergencia, pero algunos juegos fallan. */
        PS1,

        /** BIOS de PlayStation 2 (de 2 a 8 MB, normalmente 4 MB): sin ella la PS2 no arranca. */
        PS2,

        /** Archivos que acompañan a la BIOS de PS2 (rom1, rom2, erom, nvm, mec). */
        PS2_EXTRA,
    }

    private const val PS1_SIZE = 524_288L
    private const val PS2_MIN = 1L shl 20
    private const val PS2_MAX = 8L shl 20
    private val extras = setOf("rom1", "rom2", "erom", "nvm", "mec")

    /** El tipo de BIOS que parece este archivo, o null si no lo parece. */
    fun kindOf(fileName: String, size: Long): Kind? {
        val name = fileName.lowercase()
        val ext = name.substringAfterLast('.', "")
        val base = name.substringBeforeLast('.')
        val biosName = base.startsWith("scph") || base.startsWith("ps2-") || "bios" in base
        if (!biosName) return null
        return when {
            ext in extras -> Kind.PS2_EXTRA
            ext == "bin" && size == PS1_SIZE -> Kind.PS1
            ext == "bin" && size in PS2_MIN..PS2_MAX -> Kind.PS2
            else -> null
        }
    }

    /** ¿Es un archivo de apoyo (BIOS, datos de un .cue...) que no debe salir como «archivo sin reconocer»? */
    fun isSupport(fileName: String, size: Long): Boolean {
        val ext = fileName.lowercase().substringAfterLast('.', "")
        return kindOf(fileName, size) != null || ext in setOf("bin", "img", "sub", "ccd", "mds", "mdf", "sbi", "m3u") || ext in extras
    }
}
