package com.emulajuegos.app.ui

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.emulajuegos.app.data.Consoles
import com.emulajuegos.app.data.FolderOpener
import com.emulajuegos.app.data.Game
import com.emulajuegos.app.data.GameLibrary
import com.emulajuegos.app.data.LibrarySnapshot
import com.emulajuegos.app.ui.theme.Pal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Navegación de la pantalla principal: consolas -> lista de juegos de esa consola. La carpeta de
 * juegos se elige en el menú de tres puntos de la cabecera; los juegos salen de esa carpeta,
 * repartidos solos por su extensión (.gb, .gbc, .gba).
 */
@Composable
fun HomeHost(library: GameLibrary, onPlay: (Game) -> Unit) {
    val context = LocalContext.current
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf<LibrarySnapshot>(library.last) }
    // Hasta que acaba la primera lectura de la carpeta en este arranque, las listas dicen «Buscando juegos…».
    var scanned by remember { mutableStateOf(library.last !== LibrarySnapshot.Empty) }
    var folderHelp by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Cada vez que se vuelve a la app (o se pide) se vuelve a leer la carpeta: puede haber juegos
    // nuevos copiados desde el ordenador, o haber cambiado las fechas de «jugado».
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    LaunchedEffect(refresh) {
        snapshot = withContext(Dispatchers.IO) { library.scan() }
        scanned = true
    }

    // Si la última vez el núcleo se cayó al abrir un juego y arrastró a la app, se dice cuál fue.
    var crashed by remember { mutableStateOf<GameLibrary.CrashedGame?>(null) }
    LaunchedEffect(Unit) { crashed = withContext(Dispatchers.IO) { library.takeCrashedGame() } }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            library.folder.link(uri)
            scope.launch {
                val result = withContext(Dispatchers.IO) { library.scan() }
                snapshot = result
                val message = when {
                    !result.folderReadable -> "No se pudo leer la carpeta elegida"
                    result.foundInFolder == 0 -> "Carpeta elegida, pero no hay juegos de ninguna consola dentro"
                    else -> "Carpeta enlazada: ${result.foundInFolder} juegos reconocidos"
                }
                snackbar.showSnackbar(message, duration = SnackbarDuration.Long)
            }
        }
    }

    fun pickFolder() = folderPicker.launch(initialFolderHint(context))

    fun openFolder() {
        val tree = library.folder.uri
        if (tree == null) {
            pickFolder()
        } else if (!FolderOpener.openTree(context, tree)) {
            folderHelp = library.folder.name ?: "la carpeta que elegiste"
        }
    }

    // Sin carpeta de juegos seleccionada (y legible) los emuladores estan bloqueados.
    val unlocked = library.folder.isLinked && snapshot.folderReadable
    val console = selectedId?.takeIf { unlocked }?.let { Consoles.byId(it) }
    BackHandler(enabled = console != null) { selectedId = null }

    AnimatedContent(
        targetState = console,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
        label = "pantallas",
    ) { c ->
        if (c == null) {
            ConsoleListScreen(
                counts = Consoles.all.associate { it.id to snapshot.of(it).size },
                folder = FolderState(
                    linked = library.folder.isLinked,
                    name = library.folder.name,
                    readable = snapshot.folderReadable,
                    found = snapshot.foundInFolder,
                    unknown = snapshot.unknownFiles.size,
                ),
                snackbar = snackbar,
                onOpen = { selectedId = it.id },
                // Sin carpeta no hay consolas: el aviso dice dónde se elige (menú de tres puntos) y
                // ofrece abrir el selector directamente.
                onLockedTap = {
                    scope.launch {
                        snackbar.currentSnackbarData?.dismiss()
                        val answer = snackbar.showSnackbar(
                            message = "Primero elige tu carpeta de juegos, en el menú de tres puntos",
                            actionLabel = "Elegir",
                            duration = SnackbarDuration.Long,
                        )
                        if (answer == SnackbarResult.ActionPerformed) pickFolder()
                    }
                },
                onPickFolder = ::pickFolder,
                onOpenFolder = ::openFolder,
            )
        } else {
            GameListScreen(
                console = c,
                games = snapshot.of(c),
                scanning = !scanned,
                folderLinked = library.folder.isLinked,
                snackbar = snackbar,
                onBack = { selectedId = null },
                onPlay = onPlay,
                onOpenFolder = ::openFolder,
                onToggleFavorite = { g ->
                    val nowFavorite = library.toggleFavorite(g.id)
                    refresh++
                    scope.launch {
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar(
                            if (nowFavorite) "«${g.title}» es ahora favorito: sube al principio"
                            else "«${g.title}» ya no es favorito: vuelve a su sitio",
                        )
                    }
                },
                onDelete = { g ->
                    library.delete(g)
                    refresh++
                },
            )
        }
    }

    folderHelp?.let { name ->
        AlertDialog(
            onDismissRequest = { folderHelp = null },
            containerColor = Pal.SurfaceHigh,
            title = { Text("No se pudo abrir el explorador") },
            text = {
                Text(
                    "Tu teléfono no abre la carpeta directamente. Ábrela tú desde la app de archivos: " +
                        "es la carpeta «$name».",
                )
            },
            confirmButton = { TextButton(onClick = { folderHelp = null }) { Text("Entendido") } },
        )
    }

    crashed?.let { game ->
        AlertDialog(
            onDismissRequest = { crashed = null },
            containerColor = Pal.SurfaceHigh,
            title = { Text("La app se cerró al abrir un juego") },
            text = {
                Text(
                    "«${game.title}» hizo que el emulador de ${game.console} se cayera y arrastró a la app. Desde ahora " +
                        "se abrirá en modo seguro (más lento, pero sin lo que más suele fallar). Si aun así se cierra, " +
                        "es que este emulador no se lleva bien con él (o el archivo está dañado).",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = game.id
                        crashed = null
                        scope.launch {
                            val retry = withContext(Dispatchers.IO) { library.find(id) }
                            if (retry != null) onPlay(retry)
                        }
                    },
                ) { Text("Reintentar ahora") }
            },
            dismissButton = { TextButton(onClick = { crashed = null }) { Text("Entendido") } },
        )
    }
}

/**
 * Si el teléfono tiene tarjeta de memoria, el selector de carpetas se abre ya en la carpeta
 * «JuegosNintendo» de la tarjeta (es solo una pista de dónde empezar; se puede elegir cualquier otra).
 */
private fun initialFolderHint(context: Context): Uri? {
    val card = context.getExternalFilesDirs(null).drop(1)
        .mapNotNull { it?.absolutePath }
        .firstOrNull { it.startsWith("/storage/") }
        ?.removePrefix("/storage/")
        ?.substringBefore('/')
        ?: return null
    return DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "$card:JuegosNintendo")
}
