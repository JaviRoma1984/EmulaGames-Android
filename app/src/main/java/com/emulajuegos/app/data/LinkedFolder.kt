package com.emulajuegos.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract

/** Un juego encontrado dentro de la carpeta elegida. */
class LinkedRom(val uri: Uri, val name: String, val size: Long, val modified: Long)

class ScanResult(
    val roms: List<LinkedRom>,
    /** Archivos de la carpeta que no son de Game Boy / Color / Advance (se ignoran). */
    val others: List<String>,
    /** false si no se pudo leer la carpeta (permiso perdido, tarjeta de memoria quitada...). */
    val readable: Boolean,
)

/**
 * La carpeta de juegos que el usuario elige UNA vez con el selector de carpetas del sistema.
 * Android entrega a la app un permiso persistente sobre esa carpeta (y sus subcarpetas), sin
 * hacer falta ningún permiso especial de almacenamiento; sirve también para la tarjeta de memoria.
 */
class LinkedFolder(private val context: Context) {

    private val prefs = context.getSharedPreferences("carpeta", Context.MODE_PRIVATE)

    val uri: Uri? get() = prefs.getString("uri", null)?.let { Uri.parse(it) }

    val isLinked: Boolean get() = uri != null

    /** Nombre de la carpeta para enseñarlo ("JuegosNintendo"). */
    val name: String?
        get() {
            val u = uri ?: return null
            val id = runCatching { DocumentsContract.getTreeDocumentId(u) }.getOrNull() ?: return null
            return id.substringAfter(':').substringAfterLast('/').ifBlank { "Almacenamiento" }
        }

    /** Guarda la carpeta elegida y conserva el permiso para leerla aunque se cierre la app. */
    fun link(tree: Uri) {
        unlink()
        runCatching {
            context.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        prefs.edit().putString("uri", tree.toString()).apply()
    }

    fun unlink() {
        uri?.let {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        prefs.edit().remove("uri").apply()
    }

    private fun children(tree: Uri, parentDocId: String): Uri =
        DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentDocId)

    /**
     * Recorre la carpeta (y hasta 4 niveles de subcarpetas) y devuelve las ROM que reconoce por
     * su extensión. Una sola consulta por carpeta: es rápido aunque haya muchos juegos.
     */
    fun scan(): ScanResult {
        val tree = uri ?: return ScanResult(emptyList(), emptyList(), true)
        val known = Consoles.all.flatMap { it.extensions }.toSet()
        val roms = mutableListOf<LinkedRom>()
        val others = mutableListOf<String>()
        var readable = true

        fun walk(parentDocId: String, depth: Int) {
            val cursor = try {
                context.contentResolver.query(
                    children(tree, parentDocId),
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                        DocumentsContract.Document.COLUMN_SIZE,
                        DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    ),
                    null, null, null,
                )
            } catch (e: Exception) {
                null
            }
            if (cursor == null) {
                if (depth == 0) readable = false
                return
            }
            cursor.use { c ->
                while (c.moveToNext()) {
                    val docId = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (depth < 4) walk(docId, depth + 1)
                    } else if (Names.extensionOf(name) in known) {
                        roms += LinkedRom(
                            uri = DocumentsContract.buildDocumentUriUsingTree(tree, docId),
                            name = name,
                            size = if (c.isNull(3)) 0L else c.getLong(3),
                            modified = if (c.isNull(4)) 0L else c.getLong(4),
                        )
                    } else {
                        others += name
                    }
                }
            }
        }

        val rootId = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull()
        if (rootId == null) return ScanResult(emptyList(), emptyList(), false)
        // Si el permiso ya no vale, la consulta falla o no devuelve nada: se avisa en la pantalla.
        val granted = context.contentResolver.persistedUriPermissions.any { it.uri == tree && it.isReadPermission }
        if (!granted) return ScanResult(emptyList(), emptyList(), false)
        walk(rootId, 0)
        return ScanResult(roms, others, readable)
    }
}
