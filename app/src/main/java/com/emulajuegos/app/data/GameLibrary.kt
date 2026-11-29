package com.emulajuegos.app.data

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileInputStream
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
    /** Si el juego no se puede jugar todavía (le falta una BIOS...), por qué; la lista lo enseña en vez de abrirlo. */
    val blockedBy: GameBlock? = null,
) {
    val isLinked: Boolean get() = uri != null
}

/** Por qué un juego no se puede abrir ahora mismo: [short] sale en su fila y [message] en el aviso al tocarlo. */
class GameBlock(val short: String, val message: String)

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

    /** Todos los archivos de la carpeta elegida en la última lectura (también los .bin de un .cue y las BIOS). */
    @Volatile
    private var lastFiles: List<LinkedRom> = emptyList()

    /** Ids de los juegos favoritos, leidos al empezar cada lectura de la biblioteca. */
    @Volatile
    private var favorites: Set<String> = emptySet()

    private class DemoRom(val console: ConsoleDef, val asset: String, val fileName: String)

    companion object {
        private const val DEMO_PREFIX = "Demo EmulaGames"

        private const val PLAYING_KEY = "jugando"
        private const val PLAYING_TIME_KEY = "jugando_hora"
        private const val FAILED_PREFIX = "fallo_"

        /** ¿Este juego ya tumbó la app una vez? Si es así se abre en «modo seguro» (PSP: CPU interpretada). */
        fun hasFailed(context: Context, gameId: String): Boolean =
            context.getSharedPreferences("biblioteca", Context.MODE_PRIVATE).getBoolean(FAILED_PREFIX + gameId, false)

        /** El juego se cerró con normalidad (o no llegó a abrirse): se borra la anotación de «abriendo un juego». */
        fun clearPlaying(context: Context) {
            context.getSharedPreferences("biblioteca", Context.MODE_PRIVATE)
                .edit().remove(PLAYING_KEY).remove(PLAYING_TIME_KEY).apply()
        }

        /** Nombres que tenian las demos antes de llamarse EmulaGames la app (antes fue EmulaNintendo y EmulaJuegos). */
        private val LEGACY_DEMO_PREFIXES = listOf("Demo EmulaJuegos", "Demo EmulaNintendo")

        /** Subir este numero cuando cambie alguna demo incluida en assets. */
        private const val DEMO_VERSION = 5

        /** Los .zip de MAME mas grandes que esto no se copian como «dependencia» (BIOS o padre) de otro juego. */
        private const val MAME_MAX_DEPENDENCY_BYTES = 250L * 1024 * 1024

        // Las demos son programas propios (tools/crear_demo_gb.py y crear_demo_gba.py), sin
        // derechos de nadie. La misma ROM de Game Boy vale para Game Boy Color (corre en modo
        // compatible).
        private val demos = listOf(
            DemoRom(Consoles.GB, "demo/demo-emulagames.gb", "$DEMO_PREFIX.gb"),
            DemoRom(Consoles.GBC, "demo/demo-emulagames.gb", "$DEMO_PREFIX.gbc"),
            DemoRom(Consoles.GBA, "demo/demo-emulagames.gba", "$DEMO_PREFIX.gba"),
        )
    }

    /**
     * Al cambiar el nombre de la app las demos pasaron a llamarse «Demo EmulaGames»: se quitan las
     * antiguas (y sus partidas de prueba) una sola vez para que no salgan repetidas en las listas.
     */
    private fun removeLegacyDemos() {
        if (prefs.getBoolean("demos_antiguas_quitadas_2", false)) return
        val editor = prefs.edit()
        val favorites = prefs.getStringSet("favoritos", emptySet())?.toMutableSet() ?: mutableSetOf()
        for (c in Consoles.all) {
            for (prefix in LEGACY_DEMO_PREFIXES) {
                val legacy = File(storage.romsDir(c), "$prefix.${c.extensions.first()}")
                if (!legacy.exists()) continue
                val id = "${c.id}/${legacy.name}"
                legacy.delete()
                GameSaves.deleteAllFor(context, id)
                editor.remove(playedKey(id))
                favorites.remove(id)
            }
        }
        editor.putStringSet("favoritos", favorites).putBoolean("demos_antiguas_quitadas_2", true).apply()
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
            lastFiles = result.files
            unknown = result.others.sortedBy { it.lowercase() }
            for (rom in result.roms) {
                val c = consoleOf(rom) ?: continue
                val g = linkedGame(c, rom)
                byId[g.id] = g
                if (!g.isSupportFile) found++
            }
        }

        val snapshot = LibrarySnapshot(
            games = orderGames(withBlocks(disambiguateMameTitles(byId.values.toList()))),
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

    /**
     * Lo que impide abrir un juego (falta una BIOS, no es un juego válido, no hay sitio...): [userMessage] es lo que
     * se le enseña al usuario.
     */
    open class CannotPlayException(val userMessage: String) : Exception(userMessage)

    /** No hay sitio en el móvil para copiar el juego a la caché de la app. */
    class NotEnoughSpaceException(neededMb: Long) :
        CannotPlayException("No hay sitio para copiar el juego: faltan unos $neededMb MB libres en el móvil")

    /** El juego está cortado (copia o descarga a medias): abrirlo haría caer el emulador entero. */
    class IncompleteGameException(title: String, missingMb: Long) : CannotPlayException(
        "«$title» está incompleto: le faltan unos $missingMb MB (la copia o la descarga se quedó a medias). " +
            "Vuelve a copiarlo entero.",
    )

    /** El archivo no es un juego de la consola (una imagen de PS2 entre los de PSP, un archivo estropeado...). */
    class NotAGameException(title: String, console: String, otherConsole: Boolean) : CannotPlayException(
        if (otherConsole) {
            "«$title» no es un juego de $console: parece de otra consola (PS1, PS2...)"
        } else {
            "«$title» no es una imagen de juego válida: puede estar estropeada o incompleta"
        },
    )

    // ---------------------------------------------------------------- mirar dentro de los archivos (sin copiarlos)

    /** Abre [uri] (o [file]) para mirar dentro sin copiarlo, y lo cierra al acabar; null si no se puede leer. */
    private fun <T> withSource(uri: Uri?, file: File?, block: (PspImage.Source) -> T): T? = try {
        when {
            uri != null -> context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { block(PspImage.ChannelSource(it.channel)) }
            }
            file != null -> FileInputStream(file).use { block(PspImage.ChannelSource(it.channel)) }
            else -> null
        }
    } catch (e: Exception) {
        null
    }

    /** Memoria de lo que ya se miró dentro de cada imagen de disco: cada una se lee una sola vez. */
    private val kinds = context.getSharedPreferences("tipos_de_disco", Context.MODE_PRIVATE)

    /**
     * La consola de un archivo de la carpeta: por su extensión si solo puede ser de una; las imágenes de disco
     * (.iso, .chd, .pbp, .cso), mirando dentro. Null si no se reconoce, es de una PlayStation 2 (que ya no se emula)
     * o no se puede leer ahora.
     */
    private fun consoleOf(rom: LinkedRom): ConsoleDef? {
        val ext = Names.extensionOf(rom.name)
        val candidates = Consoles.candidates(ext)
        // Las imágenes de disco se miran siempre: un .chd o .cso de PS2 no debe pasar por uno de PS1 o de PSP.
        if (candidates.size <= 1 && ext.lowercase() !in DiscSniffer.EXTENSIONS) return candidates.firstOrNull()
        val key = "${rom.uri}|${rom.size}|${rom.modified}"
        kinds.getString(key, null)?.let { id -> return candidates.firstOrNull { it.id == id } }
        val kind = withSource(rom.uri, null) { DiscSniffer.sniff(ext, it) } ?: return null // no se pudo leer: ya se probará
        val id = when (kind) {
            DiscSniffer.Kind.PSP -> Consoles.PSP.id
            DiscSniffer.Kind.PS1 -> Consoles.PS1.id
            DiscSniffer.Kind.PS2 -> "?" // la PlayStation 2 ya no se emula: no sale en ninguna lista
            DiscSniffer.Kind.UNKNOWN -> "?"
        }
        kinds.edit().putString(key, id).apply()
        return candidates.firstOrNull { it.id == id }
    }

    /**
     * El núcleo de la PSP no da error con un archivo que no es de PSP: se cae la app. Por eso se mira antes de
     * copiarlo (la imagen original, sin copiar) y se avisa.
     */
    private fun checkImage(game: Game) {
        if (game.console.id != Consoles.PSP.id) return
        val result = withSource(game.uri, game.file) { PspImage.check(it) } ?: PspImage.Result.NOT_AN_IMAGE
        if (result == PspImage.Result.INCOMPLETE) {
            val missing = withSource(game.uri, game.file) { PspImage.missingBytes(it) } ?: 0L
            throw IncompleteGameException(game.title, maxOf(1L, missing / (1024 * 1024)))
        }
        if (result != PspImage.Result.OK) {
            throw NotAGameException(game.title, game.console.name, result == PspImage.Result.NOT_PSP)
        }
    }

    // ---------------------------------------------------------------- BIOS de PlayStation

    private val systemDir: File get() = File(context.filesDir, "sistema")

    /**
     * Copia la BIOS de PlayStation de la carpeta elegida (si la hay) a la carpeta de sistema, que es donde la busca
     * el núcleo. Sin ella la PlayStation funciona igualmente, con una BIOS de emergencia.
     */
    private fun installBios() {
        for (f in lastFiles) {
            if (BiosFiles.kindOf(f.name, f.size) != BiosFiles.Kind.PS1) continue
            val target = File(systemDir, f.name.lowercase())
            if (target.isFile && target.length() == f.size) continue
            try {
                context.contentResolver.openInputStream(f.uri)?.use { writeAtomically(target, it) }
            } catch (e: Exception) {
                // si no se puede copiar, el juego funciona igualmente con la BIOS de emergencia
            }
        }
    }

    /**
     * Marca los juegos que no se pueden abrir todavía, para decirlo en la lista en vez de fallar al abrirlos: a los
     * de MAME les faltan .zip (su BIOS o su padre) o no existen en este MAME.
     */
    private fun withBlocks(games: List<Game>): List<Game> {
        val catalog = mame ?: return games
        val mameZips = games.filter { it.console.id == Consoles.MAME.id }.map { it.fileName.lowercase() }.toSet()
        return games.map { g ->
            if (g.isSupportFile || g.console.id != Consoles.MAME.id) return@map g
            val block = mameBlock(g, catalog, mameZips)
            if (block != null) g.copy(blockedBy = block) else g
        }
    }

    private fun mameBlock(game: Game, catalog: MameCatalog, present: Set<String>): GameBlock? {
        val set = MameSupport.setName(game.fileName)
        val message = { MameSupport.explain(game.title, game.fileName, catalog, emptyList(), present) }
        if (!catalog.knows(set)) return GameBlock("No existe en este MAME", message())
        val missing = catalog.chain(set).drop(1).filter { "$it.zip" !in present }
        return if (missing.isEmpty()) null else GameBlock("Falta ${missing.joinToString(", ") { "$it.zip" }}", message())
    }

    // ---------------------------------------------------------------- copia a la caché

    private fun materialize(game: Game): File {
        game.blockedBy?.let { throw CannotPlayException(it.message) }
        checkImage(game)
        if (game.console.id == Consoles.PS1.id) installBios()
        game.file?.let { return it }
        val companions = companionsOf(game)
        if (game.console.bigFiles) makeRoomFor(game, companions)
        val main = cacheCopy(game)
        for (c in companions) copyToCache(game.console, c.uri, c.name, c.size, c.modified)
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

    /**
     * Los archivos que lleva un .cue (sus .bin): el núcleo los busca junto a él, así que hay que copiarlos también
     * a la caché. Si falta alguno se avisa en vez de dejar que el núcleo falle.
     */
    private fun companionsOf(game: Game): List<LinkedRom> {
        if (game.console.id != Consoles.PS1.id || Names.extensionOf(game.fileName) != "cue") return emptyList()
        val uri = game.uri ?: return emptyList()
        val parent = lastFiles.firstOrNull { it.uri == uri }?.parentId ?: return emptyList()
        val text = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                String(bytes, 0, minOf(bytes.size, 262144), Charsets.ISO_8859_1)
            }
        } catch (e: Exception) {
            null
        } ?: return emptyList()
        val siblings = lastFiles.filter { it.parentId == parent }
        val found = ArrayList<LinkedRom>()
        val missing = ArrayList<String>()
        for (wanted in CueSheet.files(text)) {
            val file = siblings.firstOrNull { it.name.equals(wanted, ignoreCase = true) }
            if (file != null) found += file else missing += wanted
        }
        if (missing.isNotEmpty()) {
            throw CannotPlayException(
                "Faltan archivos de «${game.title}» junto a su .cue: ${missing.joinToString(", ")}. " +
                    "Tienen que estar en la misma carpeta.",
            )
        }
        return found
    }

    /**
     * Los juegos grandes (PSP y PlayStation) pesan cientos de MB: en la cache solo se guarda el que se
     * va a jugar (se borra la copia del anterior) y, si aun asi no cabe, se avisa en vez de dejar el movil sin espacio.
     */
    private fun makeRoomFor(game: Game, companions: List<LinkedRom>) {
        val dir = storage.romCacheDir(game.console).apply { mkdirs() }
        val keep = (listOf(game.fileName) + companions.map { it.name }).map { Names.safeFileName(it) }.toSet()
        dir.listFiles()?.forEach { if (it.name !in keep) it.delete() }
        val needed = game.sizeBytes + companions.sumOf { it.size }
        val alreadyThere = File(dir, Names.safeFileName(game.fileName)).let { it.isFile && it.length() == game.sizeBytes }
        val margin = 300L * 1024 * 1024
        if (!alreadyThere && dir.usableSpace < needed + margin) {
            throw NotEnoughSpaceException((needed + margin - dir.usableSpace) / (1024 * 1024) + 1)
        }
    }

    /** Copia un archivo de la carpeta elegida a la cache de la app (una sola vez) y devuelve la copia. */
    private fun copyToCache(console: ConsoleDef, source: Uri, fileName: String, size: Long, modified: Long): File {
        val dir = storage.romCacheDir(console).apply { mkdirs() }
        val target = File(dir, Names.safeFileName(fileName))
        val upToDate = target.isFile &&
            size > 0 && target.length() == size &&
            (modified <= 0 || abs(target.lastModified() - modified) < 2000)
        if (!upToDate) {
            val input = context.contentResolver.openInputStream(source)
                ?: error("no se pudo abrir $fileName")
            input.use { writeAtomically(target, it) }
            if (modified > 0) target.setLastModified(modified)
        }
        return target
    }

    /** Copia un juego de la carpeta elegida a la cache de la app (una sola vez) y devuelve la copia. */
    private fun cacheCopy(game: Game): File =
        copyToCache(game.console, game.uri ?: error("juego sin origen"), game.fileName, game.sizeBytes, game.modified)

    fun markPlayed(game: Game) {
        prefs.edit().putLong(playedKey(game.id), System.currentTimeMillis()).apply()
    }

    /**
     * Anota que se va a abrir un juego: si la app se cae mientras tanto (el núcleo falla), al volver se dice cuál fue.
     * Va con commit (síncrono) porque la caída llega a los pocos segundos.
     */
    fun markPlaying(gameId: String) {
        prefs.edit().putString(PLAYING_KEY, gameId).putLong(PLAYING_TIME_KEY, System.currentTimeMillis()).commit()
    }

    /** Un juego con el que se cayó la app: su consola y su nombre, para decirlo. */
    class CrashedGame(val id: String, val console: String, val title: String)

    /**
     * Si la última vez la app se cerró por una caída (Android la registra como caída nativa o de Java) mientras había un
     * juego abierto, devuelve cuál y borra la anotación. Con Android anterior a 11 no se puede saber: devuelve null.
     */
    fun takeCrashedGame(): CrashedGame? {
        val id = prefs.getString(PLAYING_KEY, null) ?: return null
        val since = prefs.getLong(PLAYING_TIME_KEY, 0L)
        clearPlaying(context)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val manager = context.getSystemService(ActivityManager::class.java) ?: return null
        val crashed = runCatching {
            manager.getHistoricalProcessExitReasons(context.packageName, 0, 5).any {
                (it.reason == ApplicationExitInfo.REASON_CRASH_NATIVE || it.reason == ApplicationExitInfo.REASON_CRASH) &&
                    it.timestamp >= since
            }
        }.getOrDefault(false)
        if (!crashed) return null
        prefs.edit().putBoolean(FAILED_PREFIX + id, true).apply() // desde ahora, en modo seguro
        val console = Consoles.byId(id.substringBefore('/'))?.name ?: return null
        return CrashedGame(id, console, Names.titleFromFileName(id.substringAfter('/')))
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
