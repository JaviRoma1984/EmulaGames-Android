package com.emulajuegos.app.data

/**
 * La BIOS de PlayStation es el firmware de la consola: tiene derechos de Sony, así que ni se incluye en la app ni se
 * baja de ningún sitio. Si el usuario la pone en su carpeta de juegos (sacada de su propia consola), aquí se
 * reconoce por su nombre y su tamaño y la app la copia a donde la busca el núcleo.
 */
object BiosFiles {

    enum class Kind {
        /** BIOS de PlayStation (512 KB): sin ella el núcleo usa una de emergencia, pero algunos juegos fallan. */
        PS1,
    }

    private const val PS1_SIZE = 524_288L

    /** El tipo de BIOS que parece este archivo, o null si no lo parece. */
    fun kindOf(fileName: String, size: Long): Kind? {
        val name = fileName.lowercase()
        val ext = name.substringAfterLast('.', "")
        val base = name.substringBeforeLast('.')
        val biosName = base.startsWith("scph") || "bios" in base
        return if (biosName && ext == "bin" && size == PS1_SIZE) Kind.PS1 else null
    }

    /** ¿Es un archivo de apoyo (BIOS, datos de un .cue...) que no debe salir como «archivo sin reconocer»? */
    fun isSupport(fileName: String, size: Long): Boolean {
        val ext = fileName.lowercase().substringAfterLast('.', "")
        return kindOf(fileName, size) != null || ext in setOf("bin", "img", "sub", "ccd", "mds", "mdf", "sbi", "m3u")
    }
}
