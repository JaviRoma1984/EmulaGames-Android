package com.emulajuegos.app.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream
import kotlin.math.abs

data class Game(
    /** "<consola>/<archivo>", p. ej. "gb/Tetris (World).gb". */
    val id: String,
    val console: ConsoleDef,
    val title: String,
    val fileName: String,
    val sizeBytes: Long,
    val isDemo: Boolean,
    /** Milisegundos de la ultima vez que se jugo, o null si nunca. */
    val lastPlayed: Long?,
    /** Marcado como favorito (mantener pulsado 3 s): sale el primero de la lista. */
    val favorite: Boolean = false,
    /** Si el juego esta en la biblioteca interna de la app (las demos propias). */
    val file: File?,
    /** Si el juego esta en la carpeta que eligio el usuario. */
    val uri: Uri?,
    val modified: Long,
    /** Archivo que no se juega pero hace falta junto a otros (la BIOS neogeo.zip de MAME...): no sale en las listas. */
    val isSupportFile: Boolean = false,
) {
    val isLinked: Boolean get() = uri != null
}

/**
 * Orden de las listas: primero los favoritos y despues el resto; dentro de cada grupo, por orden
 * alfabetico del titulo. Al quitar un favorito vuelve solo a su sitio alfabetico.
 */
fun orderGames(games: List<Game>): List<Game> =
    games.sortedWith(compareByDescending<Game> { it.favorite }.thenBy { it.title.lowercase() })

/** Todo lo que hay ahora mismo: los juegos (ya repartidos por consola) y lo que sobra de la carpeta. */
data class LibrarySnapshot(
    val games: List<Game>,
    /** Archivos de la carpeta elegida que no se reconocen como juegos de Game Boy. */
    val unknownFiles: List<String>,
    /** Cuantos juegos se han encontrado en la carpeta elegida. */
    val foundInFolder: Int,
    /** false si la carpeta elegida no se puede leer ahora. */
    val folderReadable: Boolean,
) {
    /** Los juegos de una consola, para las listas (sin las BIOS y demás archivos de apoyo). */
    fun of(console: ConsoleDef): List<Game> = games.filter { it.console.id == console.id && !it.isSupportFile }

    /** Todos los archivos de una consola, también los de apoyo (BIOS) que hay que copiar junto a los juegos. */
    fun allOf(console: ConsoleDef): List<Game> = games.filter { it.console.id == console.id }

    companion object {
        val Empty = LibrarySnapshot(emptyList(), emptyList(), 0, true)
    }
}

/**
 * Biblioteca de juegos. Junta dos orígenes:
 *  1. La CARPETA que el usuario elige en la pantalla principal (con permiso persistente): se
 *     recorre y cada archivo se reparte por su extensión (.gb, .gbc, .gba) en su consola.
 *  2. La biblioteca interna de la app: solo las demos propias.
 * Si un juego está en los dos sitios con el mismo nombre, manda el de la carpeta elegida.
 */
class GameLibrary(private val context: Context) {

    val storage = AppStorage(context)
    val folder = LinkedFolder(context)
    private val prefs = context.getSharedPreferences("biblioteca", Context.MODE_PRIVATE)

    /** Lo que el núcleo MAME sabe de cada juego (de qué .zip depende, su nombre); null si falta la tabla. */
    private val mame: MameCatalog? by lazy { MameCatalog.get(context) }

    /** Última lectura de la biblioteca (para pintar algo mientras llega la nueva). */
    @Volatile
    var last: LibrarySnapshot = LibrarySnapshot.Empty
        private set

    /** Ids de los juegos favoritos, leidos al empezar cada lectura de la biblioteca. */
    @Volatile
    private var favorites: Set<String> = emptySet()

    private class DemoRom(val console: ConsoleDef, val asset: String, val fileName: String)

    companion object {
        private const val DEMO_PREFIX = "Demo EmulaNintendo"

        /** Nombre que tenian las demos antes de llamarse EmulaNintendo la app. */
        private const val LEGACY_DEMO_PREFIX = "Demo EmulaJuegos"

        /** Subir este numero cuando cambie alguna demo incluida en assets. */
        private const val DEMO_VERSION = 4

        /** Los .zip de MAME mas grandes que esto no se copian como «dependencia» (BIOS o padre) de otro juego. */
        private const val MAME_MAX_DEPENDENCY_BYTES = 250L * 1024 * 1024

        // Las demos son programas propios (tools/crear_demo_gb.py y crear_demo_gba.py), sin
        // derechos de nadie. La misma ROM de Game Boy vale para Game Boy Color (corre en modo
        // compatible).
        private val demos = listOf(
            DemoRom(Consoles.GB, "demo/demo-emulanintendo.gb", "$DEMO_PREFIX.gb"),
            DemoRom(Consoles.GBC, "demo/demo-emulanintendo.gb", "$DEMO_PREFIX.gbc"),
            DemoRom(Consoles.GBA, "demo/demo-emulanintendo.gba", "$DEMO_PREFIX.gba"),
        )
    }

    /**
     * Al cambiar el nombre de la app las demos pasaron a llamarse «Demo EmulaNintendo»: se quitan las
     * antiguas (y sus partidas de prueba) una sola vez para que no salgan repetidas en las listas.
     */
    private fun removeLegacyDemos() {
        if (prefs.getBoolean("demos_antiguas_quitadas", false)) return
        val editor = prefs.edit()
        val favorites = prefs.getStringSet("favoritos", emptySet())?.toMutableSet() ?: mutableSetOf()
        for (c in Consoles.all) {
            val legacy = File(storage.romsDir(c), "$LEGACY_DEMO_PREFIX.${c.extensions.first()}")
            if (!legacy.exists()) continue
            val id = "${c.id}/${legacy.name}"
            legacy.delete()
            GameSaves.deleteAllFor(context, id)
            editor.remove(playedKey(id))
            favorites.remove(id)
        }
        editor.putStringSet("favoritos", favorites).putBoolean("demos_antiguas_quitadas", true).apply()
    }

    /** Copia las demos propias para poder probar la app sin la ROM de nadie. */
    fun ensureDemo() {
        removeLegacyDemos()
        for (demo in demos) {
            val removedKey = "demo_eliminada_${demo.console.id}"
            val versionKey = "demo_version_${demo.console.id}"
            if (prefs.getBoolean(removedKey, false)) continue
            val dir = storage.romsDir(demo.console).apply { mkdirs() }
            val target = File(dir, demo.fileName)
            if (target.exists() && prefs.getInt(versionKey, 0) == DEMO_VERSION) continue
            context.assets.open(demo.asset).use { input -> writeAtomically(target, input) }
            prefs.edit().putInt(versionKey, DEMO_VERSION).apply()
        }
    }

    /** Lee las dos fuentes y reparte los juegos por consola. Puede tardar: llamar fuera del hilo principal. */
    fun scan(): LibrarySnapshot {
        favorites = prefs.getStringSet("favoritos", emptySet())?.toSet() ?: emptySet()
        val byId = LinkedHashMap<String, Game>()

        // 1) Biblioteca interna.
        for (c in Consoles.all) {
            storage.romsDir(c)
                .listFiles { f -> f.isFile && Names.extensionOf(f.name) in c.extensions }
                ?.forEach { f ->
                    val g = internalGame(c, f)
                    byId[g.id] = g
                }
        }

        // 2) Carpeta elegida por el usuario (gana si el nombre coincide).
        var found = 0
        var unknown = emptyList<String>()
        var readable = true
        if (folder.isLinked) {
            val result = folder.scan()
            readable = result.readable
            unknown = result.others.sortedBy { it.lowercase() }
            for (rom in result.roms) {
                val c = Consoles.byExtension(Names.extensionOf(rom.name)) ?: continue
                val g = linkedGame(c, rom)
                byId[g.id] = g
                if (!g.isSupportFile) found++
            }
        }

        val snapshot = LibrarySnapshot(
            games = orderGames(disambiguateMameTitles(byId.values.toList())),
            unknownFiles = unknown,
            foundInFolder = found,
            folderReadable = readable,
        )
        last = snapshot
        return snapshot
    }

    fun find(gameId: String): Game? = scan().games.firstOrNull { it.id == gameId }

    /**
     * Prepara un juego para jugarlo: devuelve el archivo que leerá el núcleo. Si el juego está en la
     * carpeta elegida se copia (una vez) a la caché de la app. Puede tardar: fuera del hilo principal.
     */
    fun prepare(gameId: String): Pair<Game, File>? {
        val game = find(gameId) ?: return null
        return game to materialize(game)
    }

    private fun materialize(game: Game): File {
        game.file?.let { return it }
        val main = cacheCopy(game)
        if (game.console.id == Consoles.MAME.id) {
            // Un juego de MAME puede necesitar la BIOS (neogeo.zip...) o el «padre» del que es clon: son otros
            // .zip de la misma carpeta y el nucleo los busca junto al juego. Con la tabla del nucleo se copian
            // solo esos (su padre, la BIOS de su placa...); sin ella, todos los de MAME. Los que ya estan al
            // dia se saltan, asi que solo la primera vez tarda.
            val needed = mame?.let { MameSupport.chain(game.fileName, it).drop(1).toSet() }
            for (other in last.allOf(Consoles.MAME)) {
                if (other.id == game.id || other.uri == null || other.sizeBytes > MAME_MAX_DEPENDENCY_BYTES) continue
                if (needed != null && MameSupport.setName(other.fileName) !in needed) continue
                try {
                    cacheCopy(other)
                } catch (e: Exception) {
                    // si uno falla, el juego puede funcionar igualmente sin el
                }
            }
        }
        return main
    }

    /** Copia un juego de la carpeta elegida a la cache de la app (una sola vez) y devuelve la copia. */
    private fun cacheCopy(game: Game): File {
        val source = game.uri ?: error("juego sin origen")
        val dir = storage.romCacheDir(game.console).apply { mkdirs() }
        val target = File(dir, Names.safeFileName(game.fileName))
        val upToDate = target.isFile &&
            game.sizeBytes > 0 && target.length() == game.sizeBytes &&
            (game.modified <= 0 || abs(target.lastModified() - game.modified) < 2000)
        if (!upToDate) {
            val input = context.contentResolver.openInputStream(source)
                ?: error("no se pudo abrir ${game.fileName}")
            input.use { writeAtomically(target, it) }
            if (game.modified > 0) target.setLastModified(game.modified)
        }
        return target
    }

    fun markPlayed(game: Game) {
        prefs.edit().putLong(playedKey(game.id), System.currentTimeMillis()).apply()
    }

    /** Marca o desmarca un juego como favorito. Devuelve si ha quedado como favorito. */
    fun toggleFavorite(gameId: String): Boolean {
        val current = prefs.getStringSet("favoritos", emptySet())?.toMutableSet() ?: mutableSetOf()
        val nowFavorite = if (gameId in current) {
            current.remove(gameId)
            false
        } else {
            current.add(gameId)
            true
        }
        prefs.edit().putStringSet("favoritos", current).apply()
        return nowFavorite
    }

    /** Borra un juego de la biblioteca interna y sus partidas. Los de la carpeta elegida no se tocan. */
    fun delete(game: Game) {
        val internal = game.file ?: return
        internal.delete()
        GameSaves.deleteAllFor(context, game.id)
        val editor = prefs.edit().remove(playedKey(game.id))
        prefs.getStringSet("favoritos", emptySet())?.let { favs ->
            if (game.id in favs) editor.putStringSet("favoritos", favs.toMutableSet().apply { remove(game.id) })
        }
        if (game.isDemo) editor.putBoolean("demo_eliminada_${game.console.id}", true)
        editor.apply()
    }

    private fun writeAtomically(target: File, input: InputStream) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.outputStream().use { out -> input.copyTo(out) }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.delete()
            error("no se pudo guardar ${target.name}")
        }
    }

    private fun internalGame(console: ConsoleDef, file: File): Game {
        val id = "${console.id}/${file.name}"
        return Game(
            id = id,
            console = console,
            title = titleOf(console, file.name),
            fileName = file.name,
            sizeBytes = file.length(),
            isDemo = file.name.startsWith(DEMO_PREFIX),
            lastPlayed = playedAt(id),
            favorite = id in favorites,
            file = file,
            uri = null,
            modified = file.lastModified(),
            isSupportFile = isSupportFile(console, file.name),
        )
    }

    private fun linkedGame(console: ConsoleDef, rom: LinkedRom): Game {
        val id = "${console.id}/${rom.name}"
        return Game(
            id = id,
            console = console,
            title = titleOf(console, rom.name),
            fileName = rom.name,
            sizeBytes = rom.size,
            isDemo = false,
            lastPlayed = playedAt(id),
            favorite = id in favorites,
            file = null,
            uri = rom.uri,
            modified = rom.modified,
            isSupportFile = isSupportFile(console, rom.name),
        )
    }

    /** ¿Es una BIOS o placa común de MAME (neogeo.zip...)? No se juega: no sale en las listas. */
    private fun isSupportFile(console: ConsoleDef, fileName: String): Boolean =
        console.id == Consoles.MAME.id && MameSupport.isBios(fileName, mame)

    /** Titulo de la lista: el de la recreativa si es de MAME (pacman.zip -> «Pac-Man»), o el nombre limpio del archivo. */
    private fun titleOf(console: ConsoleDef, fileName: String): String =
        if (console.id == Consoles.MAME.id) MameTitles.titleOf(fileName, mame) else Names.titleFromFileName(fileName)

    /**
     * Dos recreativas con el mismo título (clones: sf2.zip y sf2ua.zip) salen con su descripción completa de
     * MAME («... (World 910522)», «... (US 910522)») para poder distinguirlas.
     */
    private fun disambiguateMameTitles(games: List<Game>): List<Game> {
        val catalog = mame ?: return games
        val repeated = games
            .filter { it.console.id == Consoles.MAME.id && !it.isSupportFile }
            .groupBy { it.title }
            .filterValues { it.size > 1 }
            .keys
        if (repeated.isEmpty()) return games
        return games.map { g ->
            if (g.console.id == Consoles.MAME.id && g.title in repeated) {
                catalog.description(MameSupport.setName(g.fileName))?.let { g.copy(title = it) } ?: g
            } else {
                g
            }
        }
    }

    private fun playedAt(gameId: String): Long? = prefs.getLong(playedKey(gameId), 0L).takeIf { it > 0 }

    private fun playedKey(gameId: String) = "jugado_$gameId"
}
