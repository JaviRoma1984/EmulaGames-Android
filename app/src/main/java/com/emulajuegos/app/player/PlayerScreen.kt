package com.emulajuegos.app.player

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.emulajuegos.app.data.Consoles
import com.emulajuegos.app.data.GbPalettes
import com.emulajuegos.app.data.SlotInfo
import com.emulajuegos.app.data.ScreenFilter
import com.emulajuegos.app.ui.theme.Pal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SheetMode { SAVE, LOAD }

private val dateTimeFormat = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale("es", "ES"))

/**
 * Pantalla de juego. Game Boy y Game Boy Color, en vertical, como la consola:
 *   barra superior  ->  pantalla cuadrada  ->  Guardar / Cargar  ->  mandos.
 * Game Boy Advance, con el movil de lado ([LandscapePlayer]): cruceta, pantalla y botones en fila.
 */
@Composable
fun PlayerScreen(session: EmulatorSession, onExit: () -> Unit) {
    val scope = rememberCoroutineScope()
    val console = session.console

    var sheet by remember { mutableStateOf<SheetMode?>(null) }
    var snapshot by remember { mutableStateOf<Snapshot?>(null) }
    var slotsVersion by remember { mutableIntStateOf(0) }
    var overwrite by remember { mutableStateOf<SlotInfo?>(null) }
    var renaming by remember { mutableStateOf<SlotInfo?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var exiting by remember { mutableStateOf(false) }
    var exitThumb by remember { mutableStateOf<Bitmap?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var showDisplay by remember { mutableStateOf(false) }
    var showTv by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    // Con cualquier menu, hoja o aviso abierto el juego queda en pausa.
    val overlayOpen = sheet != null || menuOpen || confirmExit || exiting || confirmReset ||
        showDisplay || showTv || overwrite != null
    LaunchedEffect(overlayOpen) { session.applyUserPaused(overlayOpen) }
    LaunchedEffect(message) {
        if (message != null) {
            delay(2400)
            message = null
        }
    }
    // Si el envio a la tele falla con el dialogo cerrado, se avisa con el mensajito de arriba.
    LaunchedEffect(session.tv.error) {
        session.tv.error?.let { message = it }
    }

    /** Pide salir: primero se hace una captura (con el juego aun en marcha) para el autoguardado. */
    fun requestExit() {
        if (busy) return
        busy = true
        scope.launch {
            exitThumb = session.captureThumbnail()
            busy = false
            confirmExit = true
        }
    }

    BackHandler { requestExit() }

    // La Game Boy Advance se juega con el movil de lado (GameActivity gira la pantalla).
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    /** Guardar: se captura el estado ahora mismo y se abre la hoja de ranuras. */
    fun doSave() {
        if (busy) return
        busy = true
        scope.launch {
            val snap = session.takeSnapshot()
            busy = false
            if (snap == null) {
                message = "No se pudo guardar ahora mismo"
            } else {
                snapshot = snap
                sheet = SheetMode.SAVE
            }
        }
    }

    fun doLoad() {
        sheet = SheetMode.LOAD
    }

    // Opciones del menu de tres puntos: las mismas en vertical y en horizontal.
    val menuContent: @Composable () -> Unit = {
        DropdownMenuItem(
            text = { Text("Reiniciar juego") },
            leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
            onClick = { menuOpen = false; confirmReset = true },
            colors = menuColors(),
        )
        DropdownMenuItem(
            text = { Text("Imagen y colores") },
            leadingIcon = { Icon(Icons.Rounded.Palette, null) },
            onClick = { menuOpen = false; showDisplay = true },
            colors = menuColors(),
        )
        DropdownMenuItem(
            text = { Text(if (session.tv.active) "Enviando a la tele…" else "Enviar a la tele") },
            leadingIcon = {
                Icon(
                    if (session.tv.active) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                    null,
                    tint = if (session.tv.active) Pal.Good else Pal.TextDim,
                )
            },
            onClick = { menuOpen = false; showTv = true },
            colors = menuColors(),
        )
        DropdownMenuItem(
            text = { Text(if (session.muted) "Activar sonido" else "Silenciar") },
            leadingIcon = {
                Icon(
                    if (session.muted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    null,
                )
            },
            onClick = { menuOpen = false; session.applyMuted(!session.muted) },
            colors = menuColors(),
        )
        DropdownMenuItem(
            text = { Text(if (session.fast) "Velocidad normal" else "Avance rápido x2") },
            leadingIcon = { Icon(Icons.Rounded.Speed, null) },
            onClick = { menuOpen = false; session.applyFast(!session.fast) },
            colors = menuColors(),
        )
        DropdownMenuItem(
            text = { Text("Salir del juego") },
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ExitToApp, null) },
            onClick = { menuOpen = false; requestExit() },
            colors = menuColors(),
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Pal.Bg),
    ) {
        if (landscape) {
            LandscapePlayer(
                session = session,
                onBack = { requestExit() },
                menuOpen = menuOpen,
                onMenuOpen = { menuOpen = it },
                onSave = ::doSave,
                onLoad = ::doLoad,
                menuContent = menuContent,
            )
        }
        if (!landscape) Column(Modifier.fillMaxSize()) {
            TopBar(
                title = session.game.title,
                subtitle = console.name,
                onBack = { requestExit() },
                menuOpen = menuOpen,
                onMenuOpen = { menuOpen = it },
                menuContent = menuContent,
            )

            ScreenFrame(session, Modifier.padding(horizontal = 4.dp).fillMaxWidth())

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActionButton(
                    label = "Guardar",
                    icon = { Icon(Icons.Rounded.Save, null) },
                    accent = console.colorStart,
                    modifier = Modifier.weight(1f),
                ) { doSave() }
                ActionButton(
                    label = "Cargar",
                    icon = { Icon(Icons.Rounded.FolderOpen, null) },
                    accent = console.colorStart,
                    modifier = Modifier.weight(1f),
                ) { doLoad() }
            }

            // Cuerpo de la consola: aqui van los mandos.
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF171A27), Color(0xFF10121B))))
                    .navigationBarsPadding(),
            ) {
                GamePad(
                    style = console.padStyle,
                    onButtons = session::setPressed,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        MessagePill(
            message,
            Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        )
    }

    // ------------------------------------------------------------- hoja de ranuras
    sheet?.let { mode ->
        val store = session.store
        val slots = remember(mode, slotsVersion) { store.slots() }
        val auto = remember(mode, slotsVersion) { store.autoInfo() }
        SlotsSheet(
            mode = mode,
            slots = slots,
            auto = if (mode == SheetMode.LOAD) auto else null,
            aspect = console.screenAspect,
            accent = console.colorStart,
            onPick = { slot ->
                if (mode == SheetMode.SAVE) {
                    if (slot.isEmpty) {
                        scope.launch {
                            val ok = saveInto(session, slot, snapshot)
                            message = if (ok) "Partida guardada en «${slot.name}»" else "No se pudo guardar la partida"
                            snapshot = null
                            sheet = null
                        }
                    } else {
                        overwrite = slot
                    }
                } else {
                    scope.launch {
                        val bytes = withContext(Dispatchers.IO) {
                            if (slot.index == 0) store.loadAuto() else store.loadSlot(slot.index)
                        }
                        val ok = bytes != null && session.restore(bytes)
                        message = if (ok) "Partida cargada: ${slot.name}" else "No se pudo cargar esa partida"
                        sheet = null
                    }
                }
            },
            onRename = { renaming = it },
            onDismiss = {
                snapshot = null
                sheet = null
            },
        )
    }

    overwrite?.let { slot ->
        AlertDialog(
            onDismissRequest = { overwrite = null },
            containerColor = Pal.SurfaceHigh,
            title = { Text("¿Sobrescribir la partida de «${slot.name}»?") },
            text = { Text("La partida anterior de esa ranura se perderá.") },
            confirmButton = {
                TextButton(onClick = {
                    overwrite = null
                    scope.launch {
                        val ok = saveInto(session, slot, snapshot)
                        message = if (ok) "Partida guardada en «${slot.name}»" else "No se pudo guardar la partida"
                        snapshot = null
                        sheet = null
                    }
                }) { Text("Sobrescribir", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { overwrite = null }) { Text("Cancelar") } },
        )
    }

    renaming?.let { slot ->
        RenameDialog(
            initial = slot.name,
            onConfirm = { name ->
                session.store.renameSlot(slot.index, name)
                slotsVersion++
                renaming = null
            },
            onDismiss = { renaming = null },
        )
    }

    // ------------------------------------------------------------- avisos
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false; exitThumb = null },
            containerColor = Pal.SurfaceHigh,
            title = { Text("¿Salir de la partida?") },
            text = {
                Text(
                    if (console.saveSlots) {
                        "Se hará un autoguardado de este momento (lo verás en «Cargar»). " +
                            "Si quieres conservar la partida para un jugador concreto, usa antes «Guardar»."
                    } else {
                        "Las recreativas no guardan la partida: se perderá lo que lleves."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    // El juego sigue en pausa (exiting) mientras se hace el autoguardado.
                    exiting = true
                    confirmExit = false
                    scope.launch {
                        withContext(Dispatchers.IO) { session.autoSave(exitThumb) }
                        onExit()
                    }
                }) { Text("Salir") }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false; exitThumb = null }) { Text("Seguir jugando") }
            },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Pal.SurfaceHigh,
            title = { Text("¿Reiniciar el juego?") },
            text = { Text("Volverás al principio. Lo que no hayas guardado se perderá.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    session.reset()
                    message = "Juego reiniciado"
                }) { Text("Reiniciar", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancelar") } },
        )
    }

    if (showDisplay) DisplayDialog(session, onDismiss = { showDisplay = false })

    if (showTv) {
        TvDialog(
            sender = session.tv,
            lastTv = session.lastTv,
            onConnect = { target ->
                session.rememberTv(target)
                session.tv.start(target)
                showTv = false
                message = "Enviando a «${target.name}»"
            },
            onStop = {
                session.tv.stop()
                showTv = false
                message = "Envío a la tele parado"
            },
            onDismiss = { showTv = false },
        )
    }

    session.errorCode?.let { code ->
        // En MAME el emulador solo dice «error 1»: se mira dentro del .zip y de la carpeta para decir qué
        // falta (la BIOS de Neo Geo, el juego «padre»...). Se lee fuera del hilo principal.
        val hint by produceState<String?>(initialValue = null, key1 = code) {
            value = withContext(Dispatchers.IO) { session.explainLoadFailure() }
        }
        AlertDialog(
            onDismissRequest = onExit,
            containerColor = Pal.SurfaceHigh,
            title = { Text("No se pudo abrir el juego") },
            text = {
                // Con el móvil de lado hay poco alto: si el texto no cabe, se desplaza.
                Text(
                    hint?.let { "$it\n\n(Código de error del emulador: $code)" }
                        ?: ("El emulador devolvió el error $code. Comprueba que el archivo es un juego " +
                            "válido de ${console.name}."),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = onExit) { Text("Volver") } },
        )
    }
}

/** Guarda la instantanea en la ranura. Devuelve false (sin cerrar la app) si el disco falla. */
private suspend fun saveInto(session: EmulatorSession, slot: SlotInfo, snap: Snapshot?): Boolean {
    if (snap == null) return false
    return withContext(Dispatchers.IO) {
        runCatching { session.store.saveSlot(slot.index, snap.state, snap.thumb) }.isSuccess
    }
}

// ====================================================================== horizontal (Game Boy Advance)

// Lo que el marco fino (sin piloto ni rótulo) añade a la imagen del juego en horizontal: bisel y márgenes.
private val FrameOverheadV = 28.dp
private val FrameOverheadH = 20.dp

// Alto de la barra de arriba en horizontal.
private val BarHeight = 48.dp

/**
 * Game Boy Advance con el móvil de lado, como la consola original: la cruceta a la izquierda, la
 * pantalla en el medio y los botones (A, B, Select y Start) a la derecha, con L y R arriba.
 * Guardar y Cargar siguen siempre a la vista, en la barra de arriba.
 */
@Composable
private fun LandscapePlayer(
    session: EmulatorSession,
    onBack: () -> Unit,
    menuOpen: Boolean,
    onMenuOpen: (Boolean) -> Unit,
    onSave: () -> Unit,
    onLoad: () -> Unit,
    menuContent: @Composable () -> Unit,
) {
    val console = session.console
    // Cada mitad del mando avisa de lo suyo; al juego le llega siempre el conjunto completo.
    val left = remember { mutableStateOf(emptySet<PadButton>()) }
    val right = remember { mutableStateOf(emptySet<PadButton>()) }

    // Sin Guardar ni Cargar (MAME) la barra de arriba solo lleva el botón de salir y el menú, en las
    // esquinas: se dibuja encima y la pantalla aprovecha también esa franja para salir más grande.
    val overlayBar = !console.saveSlots

    Box(Modifier.fillMaxSize().displayCutoutPadding()) {
        Column(Modifier.fillMaxSize()) {
            if (!overlayBar) {
                LandscapeTopBar(
                    title = session.game.title,
                    subtitle = console.name,
                    accent = console.colorStart,
                    showSaveLoad = console.saveSlots,
                    onBack = onBack,
                    onSave = onSave,
                    onLoad = onLoad,
                    menuOpen = menuOpen,
                    onMenuOpen = onMenuOpen,
                    menuContent = menuContent,
                )
            }
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xFF171A27), Color(0xFF10121B)))),
            ) {
                // La pantalla ocupa todo el alto que hay (con su marco fino) y, como mucho, ~60 % del ancho;
                // el resto del ancho se reparte a partes iguales entre la cruceta y los botones.
                val aspect = console.screenAspect
                val screenH = minOf(maxHeight - FrameOverheadV, (maxWidth * 0.62f - FrameOverheadH) / aspect)
                    .coerceAtLeast(80.dp)
                val frameW = screenH * aspect + FrameOverheadH
                val panelW = (maxWidth - frameW) / 2
                // Con la barra encima, las mitades del mando bajan para no quedar bajo sus botones.
                val padTop = if (overlayBar) BarHeight else 0.dp

                Row(Modifier.fillMaxSize()) {
                    GamePadSide(
                        side = PadSide.LEFT,
                        style = console.padStyle,
                        onButtons = {
                            left.value = it
                            session.setPressed(it + right.value)
                        },
                        modifier = Modifier.width(panelW).fillMaxHeight().padding(top = padTop),
                    )
                    Box(Modifier.width(frameW).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        ScreenFrame(session, Modifier.fillMaxWidth(), slim = true)
                    }
                    GamePadSide(
                        side = PadSide.RIGHT,
                        style = console.padStyle,
                        onButtons = {
                            right.value = it
                            session.setPressed(left.value + it)
                        },
                        modifier = Modifier.width(panelW).fillMaxHeight().padding(top = padTop),
                    )
                }
            }
        }
        if (overlayBar) {
            LandscapeTopBar(
                title = session.game.title,
                subtitle = console.name,
                accent = console.colorStart,
                showSaveLoad = false,
                onBack = onBack,
                onSave = onSave,
                onLoad = onLoad,
                menuOpen = menuOpen,
                onMenuOpen = onMenuOpen,
                menuContent = menuContent,
            )
        }
    }
}

/**
 * Barra de arriba, más baja, con Guardar y Cargar siempre a mano junto al menú de tres puntos. Sin ellos
 * (recreativas) queda solo el botón de salir y el menú, en las esquinas, y sin título.
 */
@Composable
private fun LandscapeTopBar(
    title: String,
    subtitle: String,
    accent: Color,
    /** false en las recreativas (MAME): no hay Guardar ni Cargar. */
    showSaveLoad: Boolean,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onLoad: () -> Unit,
    menuOpen: Boolean,
    onMenuOpen: (Boolean) -> Unit,
    menuContent: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(BarHeight)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Salir", tint = Pal.Text)
        }
        if (showSaveLoad) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Pal.Text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(subtitle, fontSize = 11.sp, color = Pal.TextDim)
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (showSaveLoad) {
            CompactAction("Guardar", Icons.Rounded.Save, accent, onSave)
            Spacer(Modifier.width(8.dp))
            CompactAction("Cargar", Icons.Rounded.FolderOpen, accent, onLoad)
        }
        Box {
            IconButton(onClick = { onMenuOpen(true) }) {
                Icon(Icons.Rounded.MoreVert, "Menú", tint = Pal.Text)
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { onMenuOpen(false) },
                containerColor = Pal.SurfaceHigh,
            ) { menuContent() }
        }
    }
}

@Composable
private fun CompactAction(label: String, icon: ImageVector, accent: Color, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.height(38.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = accent.copy(alpha = 0.22f),
            contentColor = Pal.Text,
        ),
    ) {
        Icon(icon, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

// ====================================================================== barra superior

@Composable
private fun menuColors() = MenuDefaults.itemColors(
    textColor = Pal.Text,
    leadingIconColor = Pal.TextDim,
)

@Composable
private fun TopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    menuOpen: Boolean,
    onMenuOpen: (Boolean) -> Unit,
    menuContent: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Salir", tint = Pal.Text)
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Pal.Text,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(subtitle, fontSize = 12.sp, color = Pal.TextDim)
        }
        Box {
            IconButton(onClick = { onMenuOpen(true) }) {
                Icon(Icons.Rounded.MoreVert, "Menú", tint = Pal.Text)
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { onMenuOpen(false) },
                containerColor = Pal.SurfaceHigh,
            ) { menuContent() }
        }
    }
}

// ====================================================================== pantalla

/**
 * Marco de la pantalla, como el frontal de una consola: cuerpo con degradado del color de la
 * consola y un borde con brillo, un piloto de «batería» (se enciende con el juego en marcha),
 * el bisel negro con la pantalla hundida (sombra interior y un reflejo suave) y el rótulo
 * debajo. El marco ocupa casi todo el ancho del teléfono (márgenes mínimos) para que la pantalla
 * del juego salga lo más grande posible: la Game Boy queda casi cuadrada y la Advance, apaisada.
 * La imagen conserva su proporción.
 */
@Composable
private fun ScreenFrame(session: EmulatorSession, modifier: Modifier = Modifier, slim: Boolean = false) {
    val console = session.console
    val tint = console.colorStart
    val bodyShape = RoundedCornerShape(26.dp)
    val bodyTop = lerp(Color(0xFF3C4160), tint, 0.16f)
    val bodyBottom = lerp(Color(0xFF191C2B), tint, 0.08f)
    val bezelShape = RoundedCornerShape(12.dp)
    // Marco fino (horizontal): sin piloto ni rótulo y con márgenes pequeños, para dejar más sitio a la pantalla.
    val edge = if (slim) 4.dp else 6.dp

    Box(
        modifier
            .shadow(16.dp, bodyShape, ambientColor = tint, spotColor = tint)
            .clip(bodyShape)
            .background(Brush.verticalGradient(listOf(bodyTop, bodyBottom)))
            .border(
                1.2.dp,
                Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color(0x10FFFFFF), Color(0x40000000))),
                bodyShape,
            ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = edge, end = edge, top = edge, bottom = 4.dp),
        ) {
            if (!slim) {
                // Piloto y nombre de la consola.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .height(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PowerLed(on = session.started && !session.userPaused, modifier = Modifier.size(10.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "BATERÍA",
                        fontSize = 8.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.6.sp,
                        color = Color(0x99C5CAE6),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        console.name.uppercase(),
                        fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.6.sp,
                        color = tint.copy(alpha = 0.95f),
                    )
                }
            }

            // Bisel negro y, hundida en él, la pantalla.
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(bezelShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF05060A), Color(0xFF10121C))))
                    .border(1.dp, Color(0x22FFFFFF), bezelShape)
                    .padding(4.dp),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(console.screenAspect),
                ) {
                    AndroidView(factory = { session.retroView }, modifier = Modifier.fillMaxSize())

                    if (!session.started && session.errorCode == null) {
                        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                            Text("Cargando…", color = Pal.TextDim, fontSize = 14.sp)
                        }
                    }
                    if (session.userPaused) {
                        Box(
                            Modifier.fillMaxSize().background(Color(0x99000000)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "PAUSA",
                                color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 4.sp,
                            )
                        }
                    }
                    GlassOverlay()
                }
            }

            if (!slim) {
                // Rótulo bajo la pantalla, como el de la consola original.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "EMULANINTENDO",
                        color = tint.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 3.sp,
                    )
                }
            }
        }
    }
}

/** Piloto rojo de la esquina: encendido con el juego en marcha, apagado en pausa. */
@Composable
private fun PowerLed(on: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2f
        if (on) drawCircle(Color(0x66FF4D5E), radius = r * 1.9f)
        drawCircle(if (on) Color(0xFFFF4D5E) else Color(0xFF4A2B33), radius = r * 0.8f)
        drawCircle(Color(0x66FFFFFF), radius = r * 0.25f, center = center - Offset(r * 0.25f, r * 0.25f))
    }
}

/**
 * «Cristal» sobre la pantalla: sombra en los bordes (la pantalla queda hundida en el bisel) y
 * un reflejo muy suave en la esquina de arriba. Es discreto para no tapar la imagen.
 */
@Composable
private fun GlassOverlay() {
    Canvas(Modifier.fillMaxSize()) {
        val edge = 9.dp.toPx()
        val shade = Color(0x55000000)
        val none = Color.Transparent
        drawRect(
            Brush.verticalGradient(listOf(shade, none), startY = 0f, endY = edge),
            topLeft = Offset.Zero, size = Size(size.width, edge),
        )
        drawRect(
            Brush.verticalGradient(listOf(none, shade), startY = size.height - edge, endY = size.height),
            topLeft = Offset(0f, size.height - edge), size = Size(size.width, edge),
        )
        drawRect(
            Brush.horizontalGradient(listOf(shade, none), startX = 0f, endX = edge),
            topLeft = Offset.Zero, size = Size(edge, size.height),
        )
        drawRect(
            Brush.horizontalGradient(listOf(none, shade), startX = size.width - edge, endX = size.width),
            topLeft = Offset(size.width - edge, 0f), size = Size(edge, size.height),
        )
        drawRect(
            Brush.linearGradient(
                listOf(Color(0x18FFFFFF), none),
                start = Offset.Zero,
                end = Offset(size.width * 0.55f, size.height * 0.55f),
            ),
        )
    }
}

@Composable
private fun ActionButton(
    label: String,
    icon: @Composable () -> Unit,
    accent: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = accent.copy(alpha = 0.22f),
            contentColor = Pal.Text,
        ),
    ) {
        icon()
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MessagePill(text: String?, modifier: Modifier) {
    var last by remember { mutableStateOf("") }
    if (text != null) last = text
    AnimatedVisibility(
        visible = text != null,
        modifier = modifier,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut(),
    ) {
        val shape = RoundedCornerShape(50)
        Box(
            Modifier
                .clip(shape)
                .background(Color(0xF21F2338))
                .border(1.dp, Pal.Outline, shape)
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Text(last, color = Pal.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// ====================================================================== ranuras

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SlotsSheet(
    mode: SheetMode,
    slots: List<SlotInfo>,
    auto: SlotInfo?,
    aspect: Float,
    accent: Color,
    onPick: (SlotInfo) -> Unit,
    onRename: (SlotInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Pal.Surface,
        contentColor = Pal.Text,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (mode == SheetMode.SAVE) "Guardar partida" else "Cargar partida",
                fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
            )
            Text(
                if (mode == SheetMode.SAVE) {
                    "Elige en qué ranura guardar. Cada jugador puede usar la suya."
                } else {
                    "Elige la partida que quieres recuperar."
                },
                fontSize = 14.sp, color = Pal.TextDim,
            )
            slots.forEach { slot ->
                SlotRow(slot, mode, aspect, accent, onClick = { onPick(slot) }, onRename = { onRename(slot) })
            }
            if (auto != null) {
                SlotRow(auto, mode, aspect, accent, onClick = { onPick(auto) }, onRename = null)
            }
        }
    }
}

@Composable
private fun SlotRow(
    slot: SlotInfo,
    mode: SheetMode,
    aspect: Float,
    accent: Color,
    onClick: () -> Unit,
    onRename: (() -> Unit)?,
) {
    val enabled = mode == SheetMode.SAVE || !slot.isEmpty
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .alpha(if (enabled) 1f else 0.45f)
            .fillMaxWidth()
            .clip(shape)
            .background(Pal.SurfaceHigh)
            .border(1.dp, Pal.Outline, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SlotThumb(slot.thumb, aspect, Modifier.width(96.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(slot.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Pal.Text, maxLines = 1)
            Text(
                slot.savedAt?.let { dateTimeFormat.format(Date(it)) } ?: "Vacía",
                fontSize = 13.sp, color = Pal.TextDim,
            )
            val hint = when {
                mode == SheetMode.LOAD -> if (slot.isEmpty) "" else "Toca para cargar"
                slot.isEmpty -> "Toca para guardar aquí"
                else -> "Toca para sobrescribir"
            }
            if (hint.isNotEmpty()) {
                Text(hint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = accent)
            }
        }
        if (onRename != null) {
            IconButton(onClick = onRename) {
                Icon(Icons.Rounded.Edit, "Cambiar nombre", tint = Pal.TextDim)
            }
        }
    }
}

@Composable
private fun SlotThumb(file: File?, aspect: Float, modifier: Modifier) {
    val bitmap = remember(file?.path, file?.lastModified()) {
        file?.let { runCatching { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }.getOrNull() }
    }
    Box(
        modifier
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0B0C12)),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Rounded.SportsEsports, null, tint = Pal.TextDim.copy(alpha = 0.5f), modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun RenameDialog(initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Pal.SurfaceHigh,
        title = { Text("Nombre del jugador") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(16) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

// ====================================================================== imagen

@Composable
private fun DisplayDialog(session: EmulatorSession, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Pal.SurfaceHigh,
        title = { Text("Imagen y colores") },
        text = {
            Column {
                if (session.console.id == Consoles.GB.id) {
                    Text("Colores de la pantalla", fontSize = 13.sp, color = Pal.TextDim)
                    GbPalettes.all.forEach { (label, value) ->
                        RadioRow(label, session.palette == value) { session.applyPalette(value) }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Text("Filtro de imagen", fontSize = 13.sp, color = Pal.TextDim)
                ScreenFilter.entries.forEach { f ->
                    RadioRow(f.label, session.filter == f) { session.applyFilter(f) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Listo") } },
    )
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(10.dp))
        Text(label, color = Pal.Text)
    }
}
