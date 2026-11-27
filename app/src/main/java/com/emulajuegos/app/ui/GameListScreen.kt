package com.emulajuegos.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

/**
 * Lista de juegos de una consola. Los juegos salen solos de la carpeta que se eligió en la pantalla
 * principal (la app los reconoce por la extensión del archivo); aquí no hay que añadir nada.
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
    onDelete: (Game) -> Unit,
) {
    var toDelete by remember { mutableStateOf<Game?>(null) }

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
                EmptyState(console, folderLinked)
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(games, key = { it.id }) { g ->
                        // Los juegos de la carpeta elegida se gestionan en esa carpeta: aqui no se borran.
                        GameRow(g, onPlay = { onPlay(g) }, onDelete = if (g.isLinked) null else ({ toDelete = g }))
                    }
                }
            }
        }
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
private fun EmptyState(console: ConsoleDef, folderLinked: Boolean) {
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

@Composable
private fun GameRow(game: Game, onPlay: () -> Unit, onDelete: (() -> Unit)?) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Pal.Surface)
            .border(1.dp, Pal.Outline, shape)
            .clickable(onClick = onPlay)
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cartridge(game)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                game.title,
                fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = Pal.Text,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val played = game.lastPlayed?.let { "Jugado el ${dateFormat.format(Date(it))}" } ?: "Sin jugar aún"
            Text(
                (if (game.isDemo) "DEMO · " else "") + "${formatSize(game.sizeBytes)} · $played",
                fontSize = 12.sp, lineHeight = 16.sp, color = Pal.TextDim,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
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
                .background(Brush.linearGradient(listOf(game.console.colorStart, game.console.colorEnd)))
                .clickable(onClick = onPlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, "Jugar", tint = Color.White, modifier = Modifier.size(26.dp))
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
