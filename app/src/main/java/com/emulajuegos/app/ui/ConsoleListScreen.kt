package com.emulajuegos.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emulajuegos.app.data.ConsoleDef
import com.emulajuegos.app.data.Consoles
import com.emulajuegos.app.ui.components.ConsoleGlyph
import com.emulajuegos.app.ui.theme.Pal

/** Lo que enseña la tarjeta de la carpeta de juegos. */
data class FolderCardState(
    val linked: Boolean,
    val name: String?,
    /** false si la carpeta elegida no se puede leer ahora (tarjeta quitada, permiso perdido...). */
    val readable: Boolean,
    val found: Int,
    val unknown: Int,
) {
    /** El paso de la carpeta está hecho: hay carpeta elegida y se puede leer. */
    val done: Boolean get() = linked && readable
}

// Alturas fijas de la parte de arriba: sirven para repartir el resto entre las 3 consolas.
private val HeaderHeight = 50.dp
private val FolderHeight = 72.dp

/**
 * Pantalla inicial: la carpeta de juegos (se selecciona una vez, tarjeta compacta de una fila) y
 * las 3 consolas, todo en pantalla sin hacer scroll y repartido en vertical con el MISMO hueco
 * entre elementos y respecto al borde de arriba y al de abajo. Hasta que la carpeta esté
 * seleccionada las consolas salen bloqueadas.
 */
@Composable
fun ConsoleListScreen(
    counts: Map<String, Int>,
    folder: FolderCardState,
    snackbar: SnackbarHostState,
    onOpen: (ConsoleDef) -> Unit,
    onLockedTap: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenFolder: () -> Unit,
) {
    val bars = WindowInsets.systemBars.asPaddingValues()
    val unlocked = folder.done

    Box(
        Modifier
            .fillMaxSize()
            .background(Pal.Bg),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val top = bars.calculateTopPadding()
            val bottom = bars.calculateBottomPadding()
            // Alto util: entre la barra de estado y la de navegacion.
            val usable = maxHeight - top - bottom
            // Las tarjetas ocupan ~78 % del alto que queda tras la cabecera y la carpeta; el resto se
            // reparte en huecos iguales. Minimo legible: si el movil es muy bajo, la pantalla se desplaza.
            val free = usable - HeaderHeight - FolderHeight
            val cardHeight: Dp = (free * 0.78f / Consoles.all.size).coerceIn(100.dp, 150.dp)

            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = top, bottom = bottom),
            ) {
                // SpaceEvenly: el mismo hueco entre cabecera, carpeta y consolas, y entre los de los
                // extremos y el borde de arriba y el de abajo. Todo equidistante.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = usable),
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Header(unlocked)
                    FolderCard(folder, onPickFolder, onOpenFolder)
                    Consoles.all.forEach { c ->
                        ConsoleCard(
                            console = c,
                            count = counts[c.id] ?: 0,
                            locked = !unlocked,
                            height = cardHeight,
                            onClick = { if (unlocked) onOpen(c) else onLockedTap() },
                        )
                    }
                }
            }
        }
        SnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bars.calculateBottomPadding() + 16.dp),
        )
    }
}

@Composable
private fun Header(unlocked: Boolean) {
    // Sin margenes propios: lo que se ve de la cabecera es justo su caja, asi los huecos que reparte
    // la pantalla (SpaceEvenly) se ven iguales de verdad.
    Row(
        Modifier
            .fillMaxWidth()
            .height(HeaderHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF7C6CFF), Color(0xFF4B2BD6)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.SportsEsports, null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text("EmulaNintendo", fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, color = Pal.Text)
            Text(
                if (unlocked) "Elige tu Game Boy" else "Elige tu carpeta de juegos",
                fontSize = 14.sp, lineHeight = 18.sp, color = Pal.TextDim,
            )
        }
    }
}

/**
 * Paso de la carpeta, en una sola fila baja y sin descripciones:
 *  - pendiente: un botón «Selecciona tu carpeta de juegos»;
 *  - hecho: marca verde, nombre de la carpeta, cuántos juegos reconoce, abrir y cambiar.
 */
@Composable
private fun FolderCard(state: FolderCardState, onPick: () -> Unit, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)

    if (state.done) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(FolderHeight)
                .clip(shape)
                .background(Pal.SurfaceHigh)
                .background(Pal.Good.copy(alpha = 0.10f))
                .border(1.5.dp, Pal.Good.copy(alpha = 0.8f), shape)
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.CheckCircle, "Hecho", tint = Pal.Good, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    state.name ?: "Carpeta de juegos",
                    fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold, color = Pal.Text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val resumen = when (state.found) {
                    0 -> "Sin juegos todavía"
                    1 -> "1 juego"
                    else -> "${state.found} juegos"
                }
                Text(
                    resumen,
                    fontSize = 12.sp, lineHeight = 16.sp, color = Pal.TextDim,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onOpen) {
                Icon(Icons.Rounded.FolderOpen, "Abrir carpeta", tint = Pal.Text)
            }
            TextButton(onClick = onPick) { Text("Cambiar", fontWeight = FontWeight.SemiBold) }
        }
    } else {
        val warn = state.linked && !state.readable
        val color = if (warn) Color(0xFFFFB74D) else Pal.Accent
        Button(
            onClick = onPick,
            modifier = Modifier
                .fillMaxWidth()
                .height(FolderHeight),
            shape = shape,
            contentPadding = PaddingValues(horizontal = 16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = color,
                contentColor = if (warn) Color(0xFF2A1B00) else Color.White,
            ),
        ) {
            Icon(if (warn) Icons.Rounded.Warning else Icons.Rounded.FolderOpen, null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Selecciona tu carpeta de juegos", fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
                if (warn) {
                    Text(
                        "No puedo leer «${state.name ?: "la carpeta"}»",
                        fontSize = 12.sp, lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}

/** Una consola. Bloqueada (apagada y con candado) hasta que la carpeta esté seleccionada. */
@Composable
private fun ConsoleCard(console: ConsoleDef, count: Int, locked: Boolean, height: Dp, onClick: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(Pal.Surface)
            .background(
                Brush.horizontalGradient(
                    listOf(console.colorStart.copy(alpha = if (locked) 0.10f else 0.50f), Color.Transparent),
                ),
            )
            .border(1.dp, if (locked) Pal.Outline else console.colorStart.copy(alpha = 0.40f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ConsoleGlyph(console, Modifier.size(72.dp), dim = locked)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    console.name,
                    fontSize = 20.sp,
                    lineHeight = 25.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (locked) Pal.TextDim else Pal.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${console.maker} · ${console.year} · ${console.family.removePrefix("Incluye ")}",
                    fontSize = 12.sp, lineHeight = 16.sp, color = Pal.TextDim,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                if (locked) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, null, tint = Pal.TextDim, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bloqueado", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Pal.TextDim)
                    }
                } else {
                    Chip(if (count == 1) "1 juego" else "$count juegos", console.colorStart)
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String, color: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.25f))
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Pal.Text)
    }
}
