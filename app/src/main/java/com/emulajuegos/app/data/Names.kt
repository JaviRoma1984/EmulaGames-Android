package com.emulajuegos.app.data

/**
 * Funciones puras para los nombres de archivo (se prueban en JVM, sin Android).
 */
object Names {

    /**
     * Nombre con el que se conoce un juego dentro de la app. Los juegos de PSP que vienen como carpetas de la
     * memory stick se llaman todos «EBOOT.PBP»: ahí manda el nombre de su carpeta («Daxter/EBOOT.PBP» -> «Daxter.pbp»).
     */
    fun gameFileName(fileName: String, parentFolder: String?): String =
        if (fileName.equals("EBOOT.PBP", ignoreCase = true) && !parentFolder.isNullOrBlank()) {
            parentFolder.trim() + ".pbp"
        } else {
            fileName
        }


    // Etiquetas entre parentesis o corchetes: "(USA, Europe)", "[!]", "(Rev 1)"...
    private val tags = Regex("\\s*[(\\[][^)\\]]*[)\\]]")
    private val manySpaces = Regex("\\s+")
    private val forbidden = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")
    private val notKeyChar = Regex("[^A-Za-z0-9._-]")

    /** "Pokemon Red (USA, Europe) [!].gb" -> "Pokemon Red". */
    fun titleFromFileName(fileName: String): String {
        val noExt = fileName.substringBeforeLast('.', fileName)
        val clean = noExt
            .replace(tags, "")
            .replace('_', ' ')
            .replace(manySpaces, " ")
            .trim()
        return clean.ifBlank { noExt }
    }

    /**
     * Nombre de archivo seguro para guardarlo en la app: sin rutas (evita que un
     * nombre raro se salga de la carpeta) y sin caracteres prohibidos.
     */
    fun safeFileName(raw: String): String {
        val last = raw.substringAfterLast('/').substringAfterLast('\\')
        val clean = last.replace(forbidden, "_").trim().trim('.')
        return clean.ifBlank { "juego" }
    }

    /** Extension en minusculas, sin el punto ("Juego.GBA" -> "gba"). */
    fun extensionOf(fileName: String): String =
        if ('.' in fileName) fileName.substringAfterLast('.').lowercase() else ""

    /** Clave de carpeta para las partidas guardadas de un juego. */
    fun safeKey(gameId: String): String = gameId.replace(notKeyChar, "_")
}
