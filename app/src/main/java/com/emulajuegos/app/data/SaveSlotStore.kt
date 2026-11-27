package com.emulajuegos.app.data

import android.content.Context
import android.graphics.Bitmap
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** Una ranura de guardado. [savedAt] == null significa que esta vacia. */
data class SlotInfo(
    /** 1..3 para las ranuras de jugador; 0 para el autoguardado. */
    val index: Int,
    val name: String,
    val savedAt: Long?,
    val thumb: File?,
) {
    val isEmpty: Boolean get() = savedAt == null
}

/**
 * Partidas guardadas de UN juego, en <raiz>/Partidas/<juego>/ (ver [AppStorage]):
 *  - ranuraN.estado  -> estado completo del emulador (gzip): vale para volver
 *                       exactamente al punto donde se guardo.
 *  - ranuraN.png     -> captura de pantalla en miniatura.
 *  - ranuraN.json    -> nombre del jugador y fecha.
 *  - auto.*          -> autoguardado al salir (no cuenta como ranura).
 *  - bateria.sram    -> la "memoria de pilas" del cartucho (las partidas que el
 *                       propio juego guarda con su menu).
 */
class SaveSlotStore(context: Context, game: Game) {

    companion object {
        const val SLOT_COUNT = 3
        private const val AUTO_KEY = "auto"

        fun gameDir(context: Context, gameId: String): File = AppStorage(context).savesDir(gameId)

        fun deleteAllFor(context: Context, gameId: String) {
            gameDir(context, gameId).deleteRecursively()
        }
    }

    private val dir = gameDir(context, game.id).apply { mkdirs() }

    // ---------- ranuras de jugador ----------

    fun slots(): List<SlotInfo> = (1..SLOT_COUNT).map { readInfo(it, "ranura$it", "Jugador $it") }

    fun saveSlot(index: Int, state: ByteArray, thumb: Bitmap?) {
        require(index in 1..SLOT_COUNT)
        write("ranura$index", state, thumb, keepName = true)
    }

    fun loadSlot(index: Int): ByteArray? = if (index in 1..SLOT_COUNT) readState("ranura$index") else null

    fun renameSlot(index: Int, name: String) {
        require(index in 1..SLOT_COUNT)
        val key = "ranura$index"
        val meta = readMeta(key)
        meta.put("name", name.trim().take(16))
        writeMeta(key, meta)
    }

    fun deleteSlot(index: Int) {
        val key = "ranura$index"
        stateFile(key).delete()
        thumbFile(key).delete()
        // El nombre elegido se conserva; solo se pierde la fecha.
        val meta = readMeta(key)
        meta.remove("savedAt")
        writeMeta(key, meta)
    }

    // ---------- autoguardado ----------

    fun autoInfo(): SlotInfo? = readInfo(0, AUTO_KEY, "Autoguardado").takeIf { !it.isEmpty }

    fun saveAuto(state: ByteArray, thumb: Bitmap?) = write(AUTO_KEY, state, thumb, keepName = false)

    fun loadAuto(): ByteArray? = readState(AUTO_KEY)

    // ---------- bateria del cartucho ----------

    fun readSram(): ByteArray? = sramFile().takeIf { it.isFile && it.length() > 0 }?.readBytes()

    fun writeSram(data: ByteArray) = writeAtomically(sramFile()) { it.write(data) }

    // ---------- internos ----------

    private fun stateFile(key: String) = File(dir, "$key.estado")
    private fun thumbFile(key: String) = File(dir, "$key.png")
    private fun metaFile(key: String) = File(dir, "$key.json")
    private fun sramFile() = File(dir, "bateria.sram")

    private fun readInfo(index: Int, key: String, defaultName: String): SlotInfo {
        val meta = readMeta(key)
        val hasState = stateFile(key).isFile
        val savedAt = if (hasState) meta.optLong("savedAt", stateFile(key).lastModified()) else null
        val name = meta.optString("name", "").ifBlank { defaultName }
        val thumb = thumbFile(key).takeIf { hasState && it.isFile }
        return SlotInfo(index, name, savedAt, thumb)
    }

    private fun write(key: String, state: ByteArray, thumb: Bitmap?, keepName: Boolean) {
        writeAtomically(stateFile(key)) { out ->
            // finish() vuelca los datos comprimidos SIN cerrar el archivo: writeAtomically
            // todavia tiene que forzar la escritura a disco (sync) y cerrarlo el.
            GZIPOutputStream(out).apply {
                write(state)
                finish()
            }
        }
        if (thumb != null) {
            writeAtomically(thumbFile(key)) { thumb.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val meta = if (keepName) readMeta(key) else JSONObject()
        meta.put("savedAt", System.currentTimeMillis())
        writeMeta(key, meta)
    }

    private fun readState(key: String): ByteArray? {
        val f = stateFile(key)
        if (!f.isFile) return null
        return try {
            GZIPInputStream(FileInputStream(f)).use { it.readBytes() }
        } catch (e: Exception) {
            null
        }
    }

    private fun readMeta(key: String): JSONObject = try {
        val f = metaFile(key)
        if (f.isFile) JSONObject(f.readText()) else JSONObject()
    } catch (e: Exception) {
        JSONObject()
    }

    private fun writeMeta(key: String, meta: JSONObject) {
        writeAtomically(metaFile(key)) { it.write(meta.toString().toByteArray()) }
    }

    /** Escribe a un temporal y lo renombra: si se corta a medias no se pierde la partida anterior. */
    private fun writeAtomically(target: File, write: (OutputStream) -> Unit) {
        dir.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        FileOutputStream(tmp).use { fos ->
            write(fos)
            fos.flush()
            fos.fd.sync()
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.delete()
            error("no se pudo guardar ${target.name}")
        }
    }
}
