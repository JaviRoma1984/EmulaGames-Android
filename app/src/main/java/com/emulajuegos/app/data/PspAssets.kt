package com.emulajuegos.app.data

import android.content.Context
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Los archivos de sistema que necesita el núcleo de la PSP (PPSSPP): el atlas de la interfaz, las fuentes y
 * demás, en una carpeta «PPSSPP» dentro del directorio de sistema del emulador. Vienen de libretro
 * (`assets/psp/PPSSPP.zip`, dentro de la app) y se descomprimen la primera vez que se abre un juego de PSP.
 */
object PspAssets {
    private const val ASSET = "psp/PPSSPP.zip"

    /** Dentro de PPSSPP/: guarda qué versión del zip se descomprimió, para repetirlo si cambia. */
    private const val MARKER = ".emulanintendo"

    /** Subir este número cuando se cambie el zip de `assets/psp`. */
    private const val VERSION = 1

    /**
     * Deja lista la carpeta PPSSPP dentro de [systemDir]. Devuelve false si no se ha podido (entonces no hay
     * forma de jugar). Lee y escribe cientos de archivos: llamar fuera del hilo principal.
     */
    fun ensure(context: Context, systemDir: File): Boolean {
        val target = File(systemDir, "PPSSPP")
        val marker = File(target, MARKER)
        val ready = marker.isFile &&
            runCatching { marker.readText().trim() }.getOrNull() == VERSION.toString() &&
            File(target, "ppge_atlas.zim").isFile
        if (ready) return true
        return try {
            systemDir.mkdirs()
            context.assets.open(ASSET).use { unzip(it, systemDir) }
            File(target, MARKER).writeText(VERSION.toString())
            File(target, "ppge_atlas.zim").isFile
        } catch (e: Exception) {
            false
        }
    }

    /** Descomprime [input] dentro de [dest], sin dejar salir ningún archivo de esa carpeta. */
    internal fun unzip(input: InputStream, dest: File) {
        val root = dest.canonicalFile
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val out = File(dest, entry.name).canonicalFile
                if (!out.path.startsWith(root.path + File.separator)) continue // ruta con «..»: se ignora
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { zip.copyTo(it) }
                }
            }
        }
    }
}
