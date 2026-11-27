package com.emulajuegos.app.data

import android.content.Context
import java.io.File

/** Rutas del almacenamiento privado de la app (biblioteca interna, partidas y copias temporales). */
class AppStorage(private val context: Context) {

    /** Biblioteca interna por consola: solo las demos propias de la app. */
    fun romsDir(console: ConsoleDef): File = File(context.filesDir, "roms/${console.id}")

    /** Partidas guardadas de un juego (ranuras, autoguardado y «pila» del cartucho). */
    fun savesDir(gameId: String): File = File(context.filesDir, "partidas/${Names.safeKey(gameId)}")

    /**
     * Copias temporales de los juegos de la carpeta elegida por el usuario: el núcleo de
     * emulación necesita un archivo de verdad, y la carpeta elegida solo se puede leer como flujo.
     */
    fun romCacheDir(console: ConsoleDef): File = File(context.cacheDir, "juegos/${console.id}")
}
