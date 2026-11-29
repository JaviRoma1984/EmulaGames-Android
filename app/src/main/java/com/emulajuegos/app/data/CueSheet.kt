package com.emulajuegos.app.data

/** Lo que hace falta saber de una hoja de pistas (.cue) de PlayStation: qué archivos de datos (.bin) usa. */
object CueSheet {

    private val fileLine = Regex("""^\s*FILE\s+(?:"([^"]+)"|(\S+))\s+\S+\s*$""", RegexOption.IGNORE_CASE)

    /** Los nombres de los archivos de datos que nombra el .cue, sin carpetas y sin repetir. */
    fun files(cue: String): List<String> =
        cue.lineSequence()
            .mapNotNull { line -> fileLine.matchEntire(line.trimEnd('\r'))?.let { it.groupValues[1].ifEmpty { it.groupValues[2] } } }
            .map { it.substringAfterLast('/').substringAfterLast('\\') }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
}
