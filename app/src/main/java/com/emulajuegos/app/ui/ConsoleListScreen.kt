package com.emulajuegos.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emulajuegos.app.data.ConsoleDef
import com.emulajuegos.app.data.Consoles
import com.emulajuegos.app.ui.components.ConsoleGlyph
import com.emulajuegos.app.ui.theme.Pal

/** Estado de la carpeta de juegos elegida: lo que enseña el menú de configuración. */
data class FolderState(
    val linked: Boolean,
    val name: String?,
    /** false si la carpeta elegida no se puede leer ahora (tarjeta quitada, permiso perdido...). */
    val readable: Boolean,
    val found: Int,
    val unknown: Int,
) {
    /** El paso de la carpeta está hecho: hay carpeta elegida y se puede leer. */
    val done: Boolean get() = linked && readable

    /** Hay carpeta elegida pero ahora no se puede leer: hay que elegirla otra vez. */
    val broken: Boolean get() = linked && !readable
}

// Alto fijo de la cabecera: sirve para repartir el resto entre las 3 consolas.
private val HeaderHeight = 50.dp

// Ámbar de aviso (carpeta que ya no se puede leer) y su texto oscuro.
private val Warn = Color(0xFFFFB74D)
private val OnWarn = Color(0xFF2A1B00)

/**
 * Pantalla inicial: cabecera con el menú de tres puntos (configuración, donde está la selección de
 * la carpeta de juegos) y las 3 consolas, todo en pantalla sin hacer scroll y repartido en vertical
 * con el MISMO hueco entre elementos y respecto al borde de arriba y al de abajo. Hasta que la
 * carpeta esté seleccionada las consolas salen bloqueadas.
 */
@Composable
fun ConsoleListScreen(
    counts: Map<String, Int>,
    folder: FolderState,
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
            // Las tarjetas ocupan ~80 % del alto que queda tras la cabecera; el resto se reparte en
            // huecos iguales. Con muchas consolas (más de 5) las tarjetas son más bajas y llevan el número de
            // juegos a la derecha, para que quepan todas sin hacer scroll. Minimo legible: si el movil es muy
            // bajo, la pantalla se desplaza.
            val free = usable - HeaderHeight
            val compact = Consoles.all.size > 5
            val cardHeight: Dp = (free * 0.80f / Consoles.all.size)
                .coerceIn(if (compact) 78.dp else 100.dp, 168.dp)

            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = top, bottom = bottom),
            ) {
                // SpaceEvenly: el mismo hueco entre la cabecera y las consolas, y entre los de los
                // extremos y el borde de arriba y el de abajo. Todo equidistante.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = usable),
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Header(folder, onPickFolder, onOpenFolder)
                    Consoles.all.forEach { c ->
                        ConsoleCard(
                            console = c,
                            count = counts[c.id] ?: 0,
                            locked = !unlocked,
                            height = cardHeight,
                            compact = compact,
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
private fun Header(folder: FolderState, onPickFolder: () -> Unit, onOpenFolder: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }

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
        Column(Modifier.weight(1f)) {
            Text("EmulaNintendo", fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, color = Pal.Text)
            Subtitle(folder)
        }

        // Boton de tres puntos. Mientras la carpeta no esta elegida (o no se puede leer) se pinta de
        // color para que se vea que ahi hay que ir; con la carpeta lista queda discreto.
        val (container, content) = when {
            folder.done -> Pal.SurfaceHigh to Pal.Text
            folder.broken -> Warn to OnWarn
            else -> Pal.Accent to Color.White
        }
        Box {
            IconButton(
                onClick = { menuOpen = true },
                // El circulo (40 dp) queda alineado con el borde derecho de las tarjetas.
                modifier = Modifier.offset(x = 4.dp),
                colors = IconButtonDefaults.iconButtonColors(containerColor = container, contentColor = content),
            ) {
                Icon(Icons.Rounded.MoreVert, "Configuración")
            }
            SettingsMenu(
                expanded = menuOpen,
                folder = folder,
                onDismiss = { menuOpen = false },
                onPickFolder = onPickFolder,
                onOpenFolder = onOpenFolder,
            )
        }
    }
}

/** Línea de debajo del título: dice qué toca hacer ahora y, si falta la carpeta, dónde se elige. */
@Composable
private fun Subtitle(folder: FolderState) {
    if (folder.done) {
        Text("Elige tu Game Boy", fontSize = 14.sp, lineHeight = 18.sp, color = Pal.TextDim)
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (folder.broken) "Revisa tu carpeta en" else "Elige tu carpeta en",
                fontSize = 14.sp, lineHeight = 18.sp, color = Pal.TextDim,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(2.dp))
            Icon(Icons.Rounded.MoreVert, "tres puntos", tint = Pal.TextDim, modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * Menú de configuración (tres puntos):
 *  - «Selecciona tu carpeta de juegos»: pendiente (icono de carpeta), hecho (marca verde, con el
 *    nombre de la carpeta y cuántos juegos reconoce) o con aviso si la carpeta ya no se puede leer;
 *  - «Abrir carpeta de juegos» en el explorador de archivos (solo con la carpeta lista).
 */
@Composable
private fun SettingsMenu(
    expanded: Boolean,
    folder: FolderState,
    onDismiss: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenFolder: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(min = 270.dp),
        shape = RoundedCornerShape(20.dp),
        containerColor = Pal.SurfaceHigh,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, Pal.Outline),
    ) {
        Text(
            "Configuración",
            fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, color = Pal.TextDim,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 4.dp),
        )

        DropdownMenuItem(
            leadingIcon = {
                when {
                    folder.done -> Icon(Icons.Rounded.CheckCircle, "Hecho", tint = Pal.Good)
                    folder.broken -> Icon(Icons.Rounded.Warning, null, tint = Warn)
                    else -> Icon(Icons.Rounded.FolderOpen, null, tint = Pal.Accent)
                }
            },
            text = {
                Column {
                    Text(
                        "Selecciona tu carpeta de juegos",
                        fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = Pal.Text,
                    )
                    val detail = when {
                        folder.done -> {
                            val games = when (folder.found) {
                                0 -> "sin juegos todavía"
                                1 -> "1 juego"
                                else -> "${folder.found} juegos"
                            }
                            "${folder.name ?: "Carpeta de juegos"} · $games"
                        }
                        folder.broken -> "No puedo leer «${folder.name ?: "la carpeta"}»"
                        else -> null
                    }
                    if (detail != null) {
                        Text(
                            detail,
                            fontSize = 12.sp, lineHeight = 16.sp,
                            color = if (folder.broken) Warn else Pal.TextDim,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            onClick = {
                onDismiss()
                onPickFolder()
            },
        )

        if (folder.done) {
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Rounded.FolderOpen, null, tint = Pal.Text) },
                text = { Text("Abrir carpeta de juegos", fontSize = 15.sp, lineHeight = 20.sp, color = Pal.Text) },
                onClick = {
                    onDismiss()
                    onOpenFolder()
                },
            )
        }
    }
}

/** Una consola. Bloqueada (apagada y con candado) hasta que la carpeta esté seleccionada. */
@Composable
private fun ConsoleCard(console: ConsoleDef, count: Int, locked: Boolean, height: Dp, compact: Boolean, onClick: () -> Unit) {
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
            // 72 dp fijos: con mas, el texto de «Game Boy Color» ya no cabe entero.
            ConsoleGlyph(console, Modifier.size(if (compact) 52.dp else 72.dp), dim = locked)
            Spacer(Modifier.width(if (compact) 12.dp else 16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    console.name,
                    fontSize = if (compact) 17.sp else 20.sp,
                    lineHeight = if (compact) 21.sp else 25.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (locked) Pal.TextDim else Pal.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    console.tagline ?: "${console.maker} · ${console.year} · ${console.family.removePrefix("Incluye ")}",
                    fontSize = if (compact) 11.sp else 12.sp, lineHeight = 16.sp, color = Pal.TextDim,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (!compact) {
                    Spacer(Modifier.height(8.dp))
                    ConsoleStatus(console, count, locked, compact)
                }
            }
            if (compact) {
                Spacer(Modifier.width(8.dp))
                ConsoleStatus(console, count, locked, compact)
            }
        }
    }
}

/** Lo que dice cada tarjeta de su consola: «Bloqueado» con candado, o cuántos juegos hay. */
@Composable
private fun ConsoleStatus(console: ConsoleDef, count: Int, locked: Boolean, compact: Boolean) {
    if (locked) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, null, tint = Pal.TextDim, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Bloqueado", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Pal.TextDim)
        }
    } else {
        Chip(if (count == 1) "1 juego" else "$count juegos", console.colorStart, small = compact)
    }
}

@Composable
private fun Chip(text: String, color: Color, small: Boolean = false) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.25f))
            .padding(horizontal = if (small) 9.dp else 12.dp, vertical = if (small) 4.dp else 5.dp),
    ) {
        Text(text, fontSize = if (small) 11.sp else 12.sp, fontWeight = FontWeight.SemiBold, color = Pal.Text, maxLines = 1)
    }
}
