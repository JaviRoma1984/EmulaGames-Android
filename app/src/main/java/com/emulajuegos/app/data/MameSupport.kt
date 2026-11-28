package com.emulajuegos.app.data

/**
 * Cosas de MAME que no son «un juego que se abre y ya»:
 *  - Las BIOS (neogeo.zip...) son .zip que hacen falta junto a los juegos de su placa, pero no se juegan:
 *    no salen en las listas (aunque se siguen copiando junto al juego, ver [GameLibrary]).
 *  - Cuando un juego no arranca el emulador solo dice «error 1»; [explain] mira dentro del .zip y de la
 *    carpeta para decir qué falta.
 */
object MameSupport {

    /** Nombre (sin .zip) de los archivos que son solo BIOS o placa común de otros juegos. */
    private val biosSets = setOf(
        "neogeo", "pgm", "playch10", "decocass", "skns", "stvbios", "konamigx",
        "megaplay", "megatech", "nss", "hng64", "cpzn1", "cpzn2",
    )

    /** La BIOS que necesitan todos los juegos de Neo Geo (Metal Slug, King of Fighters, Samurai Shodown...). */
    const val NEO_GEO_BIOS = "neogeo.zip"

    fun isBios(fileName: String): Boolean = fileName.substringBeforeLast('.').lowercase() in biosSets

    // Los juegos de Neo Geo llevan archivos con el número del cartucho: «201-c1.c1» (gráficos), «201-m1.m1»
    // (sonido), «201-v1.v1» (voces), «201-s1.s1» (letras), «268-c1c.c1»... Los de otras placas no se llaman así.
    private val sprites = Regex("""-c\d+[a-z]?\.""")
    private val sound = Regex("""-m1[a-z]?\.""")
    private val voices = Regex("""-v\d+[a-z]?\.""")
    private val fixLayer = Regex("""-s1\.""")

    /** ¿Los archivos de dentro del .zip son los de un cartucho de Neo Geo? */
    fun looksLikeNeoGeo(entryNames: List<String>): Boolean {
        val names = entryNames.map { it.substringAfterLast('/').lowercase() }
        return names.any { sprites.containsMatchIn(it) } &&
            names.any { sound.containsMatchIn(it) } &&
            (names.any { voices.containsMatchIn(it) } || names.any { fixLayer.containsMatchIn(it) })
    }

    /**
     * Por qué puede no arrancar el juego [title], para el aviso de «No se pudo abrir el juego».
     * [entryNames] son los archivos de dentro de su .zip y [folderFiles] los que hay junto a él.
     */
    fun explain(title: String, entryNames: List<String>, folderFiles: Collection<String>): String {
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
