package com.emulajuegos.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emulajuegos.app.data.ConsoleDef
import com.emulajuegos.app.data.Game
import com.emulajuegos.app.ui.theme.Pal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale("es", "ES"))

/** Lo que hay que mantener pulsado un juego para marcarlo (o desmarcarlo) como favorito. */
private const val HOLD_MS = 3000L

private val StarColor = Color(0xFFFFC857)

// Ámbar de los juegos que no se pueden abrir todavía (les falta una BIOS...).
private val BlockedColor = Color(0xFFFFB74D)

/**
 * Lista de juegos de una consola. Los juegos salen solos de la carpeta que se eligió en la pantalla
 * principal (la app los reconoce por la extensión del archivo); aquí no hay que añadir nada.
 * Manteniendo pulsado un juego 3 segundos se marca como favorito y pasa al principio de la lista;
 * al repetirlo se desmarca y vuelve a su sitio alfabético.
 */
@Composable
fun GameListScreen(
    console: ConsoleDef,
    games: List<Game>,
    folderLinked: Boolean,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onPlay: (Game) -> Unit,
    onOpenFolder: () -> Unit,
    onToggleFavorite: (Game) -> Unit,
    onDelete: (Game) -> Unit,
    /** Aún no ha acabado la primera lectura de la carpeta: se dice «Buscando juegos…» en vez de «no hay juegos». */
    scanning: Boolean = false,
) {
    var toDelete by remember { mutableStateOf<Game?>(null) }
    // Juego que no se puede abrir (le falta una BIOS...): al tocarlo se explica por qué en vez de intentar abrirlo.
    var blocked by remember { mutableStateOf<Game?>(null) }
    val open: (Game) -> Unit = { g -> if (g.blockedBy != null) blocked = g else onPlay(g) }
    val listState = rememberLazyListState()
    // Juego que acaba de marcarse/desmarcarse: cuando llega la lista reordenada se desplaza hasta el
    // para que el usuario lo vea en su nuevo sitio (si no, la lista se queda anclada al que estaba arriba).
    var pendingScroll by remember { mutableStateOf<String?>(null) }

    val favorites = games.filter { it.favorite }
    val others = games.filterNot { it.favorite }

    LaunchedEffect(games) {
        val id = pendingScroll ?: return@LaunchedEffect
        pendingScroll = null
        val keys = buildList {
            if (favorites.isNotEmpty()) {
                add("cabecera-favoritos")
                addAll(favorites.map { it.id })
                if (others.isNotEmpty()) add("cabecera-resto")
            }
            addAll(others.map { it.id })
        }
        val index = keys.indexOf(id)
        if (index >= 0) {
            val isFavorite = favorites.any { it.id == id }
            listState.animateScrollToItem(if (isFavorite) 0 else maxOf(0, index - 1))
        }
    }

    Scaffold(
        containerColor = Pal.Bg,
        contentWindowInsets = WindowInsets.systemBars,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            TopRow(console, games.size, onBack, onOpenFolder)
            if (games.isEmpty()) {
                EmptyState(console, folderLinked, scanning)
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (favorites.isNotEmpty()) {
                        item(key = "cabecera-favoritos") { SectionLabel("Favoritos", star = true) }
                        items(favorites, key = { it.id }) { g ->
                            GameRow(
                                g,
                                onPlay = { open(g) },
                                onToggleFavorite = { pendingScroll = g.id; onToggleFavorite(g) },
                                onDelete = if (g.isLinked) null else ({ toDelete = g }),
                            )
                        }
                        if (others.isNotEmpty()) item(key = "cabecera-resto") { SectionLabel("Todos los juegos") }
                    }
                    items(others, key = { it.id }) { g ->
                        // Los juegos de la carpeta elegida se gestionan en esa carpeta: aqui no se borran.
                        GameRow(
                            g,
                            onPlay = { open(g) },
                            onToggleFavorite = { pendingScroll = g.id; onToggleFavorite(g) },
                            onDelete = if (g.isLinked) null else ({ toDelete = g }),
                        )
                    }
                    item(key = "pista") {
                        Text(
                            "Mantén pulsado un juego 3 segundos para marcarlo como favorito (o quitarlo). " +
                                "Los favoritos salen los primeros de la lista.",
                            fontSize = 12.sp, lineHeight = 17.sp, color = Pal.TextDim,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }

    blocked?.let { g ->
        AlertDialog(
            onDismissRequest = { blocked = null },
            containerColor = Pal.SurfaceHigh,
            title = { Text("«${g.title}» no se puede jugar todavía") },
            text = {
                Text(
                    g.blockedBy?.message.orEmpty(),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = { blocked = null }) { Text("Entendido") } },
        )
    }

    toDelete?.let { g ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = Pal.SurfaceHigh,
            title = { Text("¿Eliminar «${g.title}»?") },
            text = {
                Text(
                    "Se borrará el juego y también sus partidas guardadas. " +
                        "Esta acción no se puede deshacer.",
                )
            },
            confirmButton = {
                TextButton(onClick = { onDelete(g); toDelete = null }) { Text("Eliminar", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun TopRow(console: ConsoleDef, count: Int, onBack: () -> Unit, onOpenFolder: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver", tint = Pal.Text)
        }
        Column(Modifier.weight(1f)) {
            Text(console.name, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Pal.Text)
            Text(
                if (count == 1) "1 juego" else "$count juegos",
                fontSize = 13.sp,
                color = Pal.TextDim,
            )
        }
        IconButton(onClick = onOpenFolder) {
            Icon(Icons.Rounded.FolderOpen, "Abrir carpeta de juegos", tint = Pal.Text)
        }
    }
}

@Composable
private fun SectionLabel(text: String, star: Boolean = false) {
    Row(
        Modifier.padding(start = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (star) {
            Icon(Icons.Rounded.Star, null, tint = StarColor, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text.uppercase(),
            fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = Pal.TextDim,
        )
    }
}

@Composable
private fun EmptyState(console: ConsoleDef, folderLinked: Boolean, scanning: Boolean) {
    if (scanning) {
        // Tras abrir la app (o volver de un cierre) la carpeta se lee de nuevo; con muchos archivos grandes tarda.
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 36.dp)
                .padding(bottom = 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(color = console.colorStart, modifier = Modifier.size(48.dp))
            Spacer(Modifier.size(16.dp))
            Text(
                "Buscando juegos de ${console.name}…",
                fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Pal.Text, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.size(8.dp))
            Text(
                "Con muchos archivos grandes puede tardar un poco.",
                fontSize = 14.sp, color = Pal.TextDim, textAlign = TextAlign.Center,
            )
        }
        return
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp)
            .padding(bottom = 80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Rounded.SportsEsports, null,
            tint = console.colorStart.copy(alpha = 0.7f),
            modifier = Modifier.size(72.dp),
        )
        Spacer(Modifier.size(16.dp))
        Text(
            "Aún no hay juegos de ${console.name}",
            fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Pal.Text, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(8.dp))
        Text(
            if (folderLinked) {
                "En la carpeta que elegiste no hay ningún archivo .${console.extensions.first()}. " +
                    "Cópialos ahí y vuelve a la app: aparecerán solos."
            } else {
                "Elige la carpeta de tus juegos en la pantalla principal: los archivos " +
                    ".${console.extensions.first()} aparecerán aquí solos."
            },
            fontSize = 14.sp, color = Pal.TextDim, textAlign = TextAlign.Center,
        )
    }
}

/**
 * Una fila de juego.
 *  - Un toque normal abre el juego.
 *  - Mantenerla pulsada 3 segundos marca (o desmarca) el juego como favorito. Mientras se mantiene,
 *    una barra de color va llenando la fila para que se vea que está contando; al llegar a los 3 s
 *    vibra una vez y se cambia el favorito. Si se suelta antes, se trata como un toque normal; si el
 *    dedo se desliza (para desplazar la lista) no pasa nada.
 */
@Composable
private fun GameRow(
    game: Game,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(22.dp)
    val haptics = LocalHapticFeedback.current
    val currentPlay by rememberUpdatedState(onPlay)
    val currentToggle by rememberUpdatedState(onToggleFavorite)
    var holding by remember { mutableStateOf(false) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(holding) {
        if (holding) {
            progress.animateTo(1f, tween(HOLD_MS.toInt(), easing = LinearEasing))
        } else {
            progress.snapTo(0f)
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Pal.Surface)
            .drawBehind {
                val p = progress.value
                if (p > 0f) drawRect(Pal.Accent.copy(alpha = 0.28f), size = Size(size.width * p, size.height))
            }
            .border(1.dp, if (game.favorite) StarColor.copy(alpha = 0.55f) else Pal.Outline, shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    // Ignora los toques que ya se ha quedado un boton de la fila (jugar, borrar).
                    awaitFirstDown()
                    holding = true
                    try {
                        val up = withTimeout(HOLD_MS) { waitForUpOrCancellation() }
                        holding = false
                        if (up != null) {
                            up.consume()
                            currentPlay()
                        }
                    } catch (e: PointerEventTimeoutCancellationException) {
                        holding = false
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentToggle()
                        waitForUpOrCancellation() // el dedo sigue puesto: se espera a que lo levante
                    }
                }
            }
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cartridge(game)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (game.favorite) {
                    Icon(Icons.Rounded.Star, "Favorito", tint = StarColor, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    game.title,
                    fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = Pal.Text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            val played = game.lastPlayed?.let { "Jugado el ${dateFormat.format(Date(it))}" } ?: "Sin jugar aún"
            val blockedBy = game.blockedBy
            if (blockedBy != null) {
                // En ámbar y sin la fecha: lo importante es qué le falta, y se ve sin tener que abrirlo.
                Text(
                    "${formatSize(game.sizeBytes)} · ${blockedBy.short}",
                    fontSize = 12.sp, lineHeight = 16.sp, color = BlockedColor, fontWeight = FontWeight.SemiBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    (if (game.isDemo) "DEMO · " else "") + "${formatSize(game.sizeBytes)} · $played",
                    fontSize = 12.sp, lineHeight = 16.sp, color = Pal.TextDim,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, "Eliminar", tint = Pal.TextDim)
            }
        }
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    if (game.blockedBy != null) {
                        Brush.linearGradient(listOf(Pal.SurfaceHigh, Pal.SurfaceHigh))
                    } else {
                        Brush.linearGradient(listOf(game.console.colorStart, game.console.colorEnd))
                    },
                )
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center,
        ) {
            if (game.blockedBy != null) {
                Icon(Icons.Rounded.Warning, "No se puede jugar todavía", tint = BlockedColor, modifier = Modifier.size(24.dp))
            } else {
                Icon(Icons.Rounded.PlayArrow, "Jugar", tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
    }
}

/** "Cartucho" con las iniciales del juego, en los colores de la consola. */
@Composable
private fun Cartridge(game: Game) {
    val initials = game.title
        .split(' ', '-', ':')
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }
    Box(
        Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(game.console.colorStart, game.console.colorEnd))),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White.copy(alpha = 0.95f))
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale("es", "ES"), "%.1f MB", bytes / 1048576.0)
    else -> "${(bytes + 1023) / 1024} KB"
}
