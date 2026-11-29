package com.emulajuegos.app.data

import android.content.Context

/**
 * Lo que el núcleo MAME sabe de cada juego: de qué .zip depende (su «padre» o la BIOS de su placa) y cómo
 * se llama de verdad. La tabla es `assets/mame_juegos.txt`, sacada del propio núcleo con
 * `tools/sacar_juegos_mame.py`; una línea por juego: `nombre <TAB> padre <TAB> banderas (hex) <TAB> descripción`.
 */
class MameCatalog private constructor(private val entries: Map<String, Entry>) {

    class Entry(
        /** El .zip (sin extensión) de cuyos archivos depende; null si no depende de ninguno. */
        val parent: String?,
        /** No es un juego sino una BIOS o una placa común (neogeo, pgm...): hace falta, pero no se juega. */
        val bios: Boolean,
        val description: String,
    )

    val size: Int get() = entries.size

    /** ¿Este MAME conoce el juego? (Los más modernos, como los de Atomiswave, no existen en el núcleo.) */
    fun knows(set: String): Boolean = set.lowercase() in entries

    fun isBios(set: String): Boolean = entries[set.lowercase()]?.bios == true

    fun description(set: String): String? = entries[set.lowercase()]?.description

    /**
     * Los .zip que hacen falta para jugar [set], él el primero: [juego, padre, abuelo...]. MAME busca cada
     * archivo de la ROM en el .zip del juego y, si no está ahí, en el de su padre y así hacia arriba
     * (las BIOS son el padre de los juegos de su placa).
     */
    fun chain(set: String): List<String> {
        val out = ArrayList<String>()
        var current: String? = set.lowercase()
        while (current != null && current !in out && out.size < MAX_CHAIN) {
            out += current
            current = entries[current]?.parent
        }
        return out
    }

    companion object {
        private const val MAX_CHAIN = 8
        private const val NOT_A_DRIVER = 0x4000

        fun parse(lines: Sequence<String>): MameCatalog {
            val map = HashMap<String, Entry>(8192)
            for (line in lines) {
                if (line.isEmpty() || line[0] == '#') continue
                val parts = line.split('\t', limit = 4)
                if (parts.size < 4) continue
                val flags = parts[2].toIntOrNull(16) ?: 0
                map[parts[0]] = Entry(
                    parent = parts[1].ifEmpty { null },
                    bios = flags and NOT_A_DRIVER != 0,
                    description = parts[3],
                )
            }
            return MameCatalog(map)
        }

        @Volatile
        private var cached: MameCatalog? = null

        /** La tabla de la app, leída una sola vez; null si el archivo no está (se usan reglas más simples). */
        fun get(context: Context): MameCatalog? {
            cached?.let { return it }
            val loaded = runCatching {
                context.applicationContext.assets.open("mame_juegos.txt").bufferedReader(Charsets.UTF_8)
                    .useLines { parse(it) }
            }.getOrNull()?.takeIf { it.size > 1000 }
            cached = loaded
            return loaded
        }
    }
}
