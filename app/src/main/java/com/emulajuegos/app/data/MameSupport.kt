package com.emulajuegos.app.data

/**
 * Cosas de MAME que no son «un juego que se abre y ya»:
 *  - Las BIOS (neogeo.zip...) son .zip que hacen falta junto a los juegos de su placa, pero no se juegan:
 *    no salen en las listas (aunque se copian junto al juego que las necesita, ver [GameLibrary]).
 *  - Cuando un juego no arranca el emulador solo dice «error 1»; [explain] dice qué .zip falta.
 *
 * Casi todo sale de la tabla [MameCatalog] (lo que el propio núcleo sabe de cada juego). Si esa tabla no
 * estuviera, se usan unas reglas más simples (una lista de BIOS conocidas y los nombres de los archivos).
 */
object MameSupport {

    /** Nombre (sin .zip) de las BIOS o placas comunes más conocidas, por si no hay tabla. */
    private val biosSetsWithoutCatalog = setOf(
        "neogeo", "pgm", "playch10", "decocass", "skns", "stvbios", "konamigx",
        "megaplay", "megatech", "nss", "hng64", "cpzn1", "cpzn2",
    )

    /** La BIOS que necesitan todos los juegos de Neo Geo (Metal Slug, King of Fighters, Samurai Shodown...). */
    const val NEO_GEO_BIOS = "neogeo.zip"

    /** El nombre del juego de MAME: el del .zip, sin la extensión y en minúsculas. */
    fun setName(fileName: String): String = fileName.substringBeforeLast('.').lowercase()

    fun isBios(fileName: String, catalog: MameCatalog? = null): Boolean {
        val set = setName(fileName)
        return catalog?.isBios(set) == true || set in biosSetsWithoutCatalog
    }

    /** Los .zip que necesita el juego, él el primero (con la tabla: su padre y la BIOS de su placa). */
    fun chain(fileName: String, catalog: MameCatalog?): List<String> =
        catalog?.chain(setName(fileName)) ?: listOf(setName(fileName))

    // Sin tabla: los juegos de Neo Geo llevan archivos con el número del cartucho: «201-c1.c1» (gráficos),
    // «201-m1.m1» (sonido), «201-v1.v1» (voces), «201-s1.s1» (letras), «268-c1c.c1»...
    private val sprites = Regex("""-c\d+[a-z]?\.""")
    private val sound = Regex("""-m1[a-z]?\.""")
    private val voices = Regex("""-v\d+[a-z]?\.""")
    private val fixLayer = Regex("""-s1\.""")

    /** ¿Los archivos de dentro del .zip son los de un cartucho de Neo Geo? (solo para cuando no hay tabla) */
    fun looksLikeNeoGeo(entryNames: List<String>): Boolean {
        val names = entryNames.map { it.substringAfterLast('/').lowercase() }
        return names.any { sprites.containsMatchIn(it) } &&
            names.any { sound.containsMatchIn(it) } &&
            (names.any { voices.containsMatchIn(it) } || names.any { fixLayer.containsMatchIn(it) })
    }

    /**
     * Por qué puede no arrancar el juego [title] (el .zip [fileName]), para el aviso de «No se pudo abrir el
     * juego». [folderFiles] son los archivos que hay junto a él y [entryNames] los de dentro de su .zip.
     */
    fun explain(
        title: String,
        fileName: String,
        catalog: MameCatalog?,
        entryNames: List<String>,
        folderFiles: Collection<String>,
    ): String {
        if (catalog == null) return explainWithoutCatalog(title, entryNames, folderFiles)
        val set = setName(fileName)
        if (!catalog.knows(set)) {
            return "MAME (la versión 0.78, de 2004) no conoce el juego «$set»: es posterior a esa versión (los de " +
                "Atomiswave o Naomi, por ejemplo) y este emulador no puede abrirlo."
        }
        val present = folderFiles.map { it.lowercase() }.toSet()
        val needed = catalog.chain(set).drop(1)
        val missing = needed.filter { "$it.zip" !in present }
        if (missing.isNotEmpty()) {
            val many = missing.size > 1
            return "«$title» necesita ${if (many) "estos archivos" else "este archivo"} y no " +
                "${if (many) "están" else "está"} en tu carpeta de juegos:\n" +
                missing.joinToString("\n") { "• $it.zip — ${describe(it, catalog)}" } +
                "\n\nPonlo${if (many) "s" else ""} junto a los demás .zip y vuelve a abrirlo. Tiene${if (many) "n" else ""} que ser " +
                "${if (many) "los" else "el"} de la versión 0.78 de MAME (la de este emulador)."
        }
        val others = if (needed.isEmpty()) {
            "«$title» no necesita otros .zip"
        } else {
            "«$title» necesita ${needed.joinToString(", ") { "$it.zip" }} y ${if (needed.size > 1) "están" else "está"} en tu carpeta"
        }
        return "$others, pero MAME no consigue arrancarlo. Lo más probable es que sus .zip sean de una versión de " +
            "MAME distinta a la de este emulador (la 0.78, de 2004): les faltan archivos o llevan otros."
    }

    /** «la BIOS “Neo-Geo”» o «el juego “padre” “Nombre”» para decir qué es un .zip que falta. */
    private fun describe(set: String, catalog: MameCatalog): String {
        val description = catalog.description(set)
        return when {
            description == null -> "otro .zip del que depende"
            catalog.isBios(set) -> "la BIOS «$description»"
            else -> "el juego «padre» «$description»"
        }
    }

    private fun explainWithoutCatalog(title: String, entryNames: List<String>, folderFiles: Collection<String>): String {
        val hasBios = folderFiles.any { it.equals(NEO_GEO_BIOS, ignoreCase = true) }
        return when {
            looksLikeNeoGeo(entryNames) && !hasBios ->
                "«$title» es un juego de Neo Geo y necesita la BIOS «$NEO_GEO_BIOS», que no está en tu carpeta " +
                    "de juegos. Ponla allí, junto a los demás .zip, y vuelve a abrirlo. Tiene que ser la de la " +
                    "época de este MAME (la versión 0.78, de 2004): la de un MAME moderno no suele valer."
            looksLikeNeoGeo(entryNames) ->
                "«$title» es un juego de Neo Geo y la BIOS «$NEO_GEO_BIOS» sí está, pero MAME no consigue " +
                    "arrancarlo. Lo más probable es que sus .zip sean de una versión de MAME muy distinta a la " +
                    "de este emulador (la 0.78, de 2004): les faltan archivos o llevan otros."
            else ->
                "MAME no pudo abrir «$title». Suele ser porque le falta su BIOS o su juego «padre» (otro .zip " +
                    "que tiene que estar en la misma carpeta), porque el .zip es de una versión de MAME muy " +
                    "distinta a la de este emulador (la 0.78, de 2004) o porque este MAME no conoce el juego " +
                    "(los de Atomiswave o Naomi, por ejemplo)."
        }
    }
}
