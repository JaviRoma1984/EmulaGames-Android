package com.emulajuegos.app.data

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Lo que la app guarda de UN juego, en <raiz>/Partidas/<juego>/ (ver [AppStorage]):
 *  - auto.estado  -> estado completo del emulador (gzip), hecho solo al salir o al irse la app a segundo
 *                    plano: al volver a abrir el juego continua justo donde se dejo.
 *  - bateria.sram -> la "memoria de pilas" del cartucho (las partidas que el propio juego guarda con su
 *                    menu), como en la consola original.
 *
 * No hay botones de Guardar ni Cargar. Las versiones anteriores tambien guardaban ranuras de jugador
 * (ranuraN.*) y miniaturas (*.png, *.json): esos archivos viejos se dejan donde estan, sin usarse.
 */
class GameSaves(context: Context, game: Game) {

    companion object {
        private const val AUTO_KEY = "auto"

        fun gameDir(context: Context, gameId: String): File = AppStorage(context).savesDir(gameId)

        fun deleteAllFor(context: Context, gameId: String) {
            gameDir(context, gameId).deleteRecursively()
        }
    }

    private val dir = gameDir(context, game.id).apply { mkdirs() }

    // ---------- autoguardado ----------

    /**
     * ¿Hay una partida autoguardada que valga para continuar? No vale si el cartucho se guardó DESPUÉS (se
     * volvió a jugar y a guardar con el menú del propio juego sin que llegara a hacerse otro autoguardado):
     * continuar ahí sería volver atrás. Al pausar, primero se vuelca la pila y luego se autoguarda, así que
     * en una sesión normal el autoguardado nunca es más viejo que la pila.
     */
    fun canResume(): Boolean {
        val auto = stateFile(AUTO_KEY)
        if (!auto.isFile) return false
        val sram = sramFile()
        return !sram.isFile || sram.lastModified() <= auto.lastModified() + 2000
    }

    fun saveAuto(state: ByteArray) {
        writeAtomically(stateFile(AUTO_KEY)) { out ->
            // finish() vuelca los datos comprimidos SIN cerrar el archivo: writeAtomically
            // todavia tiene que forzar la escritura a disco (sync) y cerrarlo el.
            GZIPOutputStream(out).apply {
                write(state)
                finish()
            }
        }
    }

    /** El estado autoguardado, o null si no hay o esta estropeado. */
    fun loadAuto(): ByteArray? {
        val f = stateFile(AUTO_KEY)
        if (!f.isFile) return null
        return try {
            GZIPInputStream(FileInputStream(f)).use { it.readBytes() }
        } catch (e: Exception) {
            null
        }
    }

    // ---------- bateria del cartucho ----------

    fun readSram(): ByteArray? = sramFile().takeIf { it.isFile && it.length() > 0 }?.readBytes()

    fun writeSram(data: ByteArray) = writeAtomically(sramFile()) { it.write(data) }

    // ---------- internos ----------

    private fun stateFile(key: String) = File(dir, "$key.estado")
    private fun sramFile() = File(dir, "bateria.sram")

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
