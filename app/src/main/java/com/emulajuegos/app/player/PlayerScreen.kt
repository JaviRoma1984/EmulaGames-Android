package com.emulajuegos.app.player

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.emulajuegos.app.data.Consoles
import com.emulajuegos.app.data.GbPalettes
import com.emulajuegos.app.data.ScreenFilter
import com.emulajuegos.app.ui.theme.Pal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pantalla de juego. Game Boy y Game Boy Color, en vertical, como la consola:
 *   barra superior  ->  pantalla cuadrada  ->  mandos.
 * Game Boy Advance y MAME, con el móvil de lado ([LandscapePlayer]): cruceta, pantalla y botones en fila.
 *
 * No hay botones de Guardar ni Cargar: al salir (o al irse la app a segundo plano) la partida se guarda
 * sola y, al volver a abrir el juego, continúa justo donde se dejó (ver [EmulatorSession]). Lo que el propio
 * juego guarda con su menú (la «pila» del cartucho) se conserva aparte, como en la consola original.
 */
@Composable
fun PlayerScreen(session: EmulatorSession, onExit: () -> Unit) {
    val scope = rememberCoroutineScope()
    val console = session.console

    var menuOpen by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var exiting by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var showDisplay by remember { mutableStateOf(false) }
    var showTv by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    // Con cualquier menu o aviso abierto el juego queda en pausa.
    val overlayOpen = menuOpen || confirmExit || exiting || confirmReset || showDisplay || showTv ||
        session.configuringButtons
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

    BackHandler { confirmExit = true }

    // La Game Boy Advance y MAME se juegan con el movil de lado (GameActivity gira la pantalla).
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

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
        if (console.arcade) {
            DropdownMenuItem(
                text = { Text(if (session.arcadeSix) "Solo 3 botones (más grandes)" else "Usar los 6 botones") },
                leadingIcon = { Icon(Icons.Rounded.SportsEsports, null) },
                onClick = { menuOpen = false; session.applyArcadeSix(!session.arcadeSix) },
                colors = menuColors(),
            )
        }
        DropdownMenuItem(
            text = { Text("Configurar botones del mando") },
            leadingIcon = { Icon(Icons.Rounded.Tune, null) },
            onClick = { menuOpen = false; session.openButtonConfig() },
            colors = menuColors(),
        )
        if (session.joyConConnected()) {
            DropdownMenuItem(
                text = { Text(if (session.joyConSideways) "Joy-Con en vertical (los dos juntos)" else "Joy-Con en horizontal") },
                leadingIcon = { Icon(Icons.Rounded.SportsEsports, null) },
                onClick = { menuOpen = false; session.applyJoyConSideways(!session.joyConSideways) },
                colors = menuColors(),
            )
        }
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
            onClick = { menuOpen = false; confirmExit = true },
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
                onBack = { confirmExit = true },
                menuOpen = menuOpen,
                onMenuOpen = { menuOpen = it },
                menuContent = menuContent,
            )
        }
        if (!landscape) Column(Modifier.fillMaxSize()) {
            TopBar(
                title = session.game.title,
                subtitle = console.name,
                onBack = { confirmExit = true },
                menuOpen = menuOpen,
                onMenuOpen = { menuOpen = it },
                menuContent = menuContent,
            )

            ScreenFrame(session, Modifier.padding(horizontal = 4.dp).fillMaxWidth())

            Spacer(Modifier.height(14.dp))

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

        if (session.configuringButtons) ButtonConfigPanel(session)
    }

    // ------------------------------------------------------------- avisos
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            containerColor = Pal.SurfaceHigh,
            title = { Text("¿Salir de la partida?") },
            text = {
                Text(
                    when {
                        console.resumable ->
                            "La partida se guarda sola: al volver a abrir el juego continuarás justo donde lo dejas. " +
                                "Lo que guardes con el menú del propio juego se conserva aparte, como en el cartucho."
                        console.arcade -> "Las recreativas no guardan la partida: se perderá lo que lleves."
                        else -> "Esta consola no guarda sola el momento exacto: se perderá lo que no hayas guardado " +
                            "con el menú del propio juego."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    // El juego sigue en pausa (exiting) mientras se hace el autoguardado.
                    exiting = true
                    confirmExit = false
                    scope.launch {
                        withContext(Dispatchers.IO) { session.autoSave() }
                        onExit()
                    }
                }) { Text("Salir") }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) { Text("Seguir jugando") }
            },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Pal.SurfaceHigh,
            title = { Text("¿Reiniciar el juego?") },
            text = {
                Text(
                    if (console.resumable || !console.arcade) {
                        "Volverás a la pantalla de inicio del juego. Lo que hayas guardado con el menú del " +
                            "propio juego se conserva."
                    } else {
                        "Volverás al principio. Se perderá lo que lleves."
                    },
                )
            },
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

// ====================================================================== horizontal (Game Boy Advance y MAME)

// Lo que el marco fino (sin piloto ni rótulo) añade a la imagen del juego en horizontal: bisel y márgenes.
private val FrameOverheadV = 28.dp
private val FrameOverheadH = 20.dp

// Alto de la barra de arriba en horizontal (solo lleva el botón de salir y el menú, en las esquinas).
private val BarHeight = 48.dp

/**
 * Game Boy Advance y MAME con el móvil de lado, como la consola original: la cruceta a la izquierda, la
 * pantalla en el medio y los botones a la derecha (en la Advance, con L y R arriba). La barra de arriba solo
 * lleva el botón de salir y el menú, en las esquinas, y va encima de todo: así la pantalla del juego usa
 * todo el alto.
 */
@Composable
private fun LandscapePlayer(
    session: EmulatorSession,
    onBack: () -> Unit,
    menuOpen: Boolean,
    onMenuOpen: (Boolean) -> Unit,
    menuContent: @Composable () -> Unit,
) {
    val console = session.console
    // Cada mitad del mando avisa de lo suyo; al juego le llega siempre el conjunto completo.
    val left = remember { mutableStateOf(emptySet<PadButton>()) }
    val right = remember { mutableStateOf(emptySet<PadButton>()) }

    Box(Modifier.fillMaxSize().displayCutoutPadding()) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF171A27), Color(0xFF10121B)))),
        ) {
            // La pantalla ocupa todo el alto que hay (con su marco fino) y, como mucho, ~60 % del ancho;
            // el resto del ancho se reparte a partes iguales entre la cruceta y los botones.
            val aspect = console.screenAspect
            val screenH = minOf(maxHeight - FrameOverheadV, (maxWidth * 0.62f - FrameOverheadH) / aspect)
                .coerceAtLeast(80.dp)
            val frameW = screenH * aspect + FrameOverheadH
            val panelW = (maxWidth - frameW) / 2

            // Las mitades del mando bajan lo que mide la barra para no quedar bajo sus botones.
            Row(Modifier.fillMaxSize()) {
                GamePadSide(
                    side = PadSide.LEFT,
                    style = console.padStyle,
                    onButtons = {
                        left.value = it
                        session.setPressed(it + right.value)
                    },
                    modifier = Modifier.width(panelW).fillMaxHeight().padding(top = BarHeight),
                    onStick = if (console.analog) session::setStick else null,
                    arcadeSix = session.arcadeSix,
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
                    modifier = Modifier.width(panelW).fillMaxHeight().padding(top = BarHeight),
                    arcadeSix = session.arcadeSix,
                )
            }
        }
        LandscapeTopBar(onBack, menuOpen, onMenuOpen, menuContent)
    }
}

/** Barra de arriba, encima de todo: solo el botón de salir y el menú de tres puntos, en las esquinas. */
@Composable
private fun LandscapeTopBar(
    onBack: () -> Unit,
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
        Spacer(Modifier.weight(1f))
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
    val bodyRadius = 26.dp
    val bodyShape = RoundedCornerShape(bodyRadius)
    val bodyTop = lerp(Color(0xFF3C4160), tint, 0.16f)
    val bodyBottom = lerp(Color(0xFF191C2B), tint, 0.08f)
    // Marco fino (horizontal): sin piloto ni rótulo y con márgenes pequeños, para dejar más sitio a la pantalla.
    val edge = if (slim) 4.dp else 6.dp
    val bezelPad = 4.dp
    // Esquinas concéntricas: cada capa por dentro tiene el radio de la de fuera menos lo que se mete. Así la imagen, que
    // es un rectángulo, no pisa las curvas del marco (antes: bisel de 12 dp y pantalla cuadrada a 8 dp del borde).
    val bezelRadius = bodyRadius - edge
    val screenRadius = bezelRadius - bezelPad
    val bezelShape = RoundedCornerShape(bezelRadius)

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
                    .padding(bezelPad),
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
                    ScreenCornerMask(screenRadius, bezelPad)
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
                        "EMULAGAMES",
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
 * Redondea las esquinas de la pantalla con el color del bisel. La imagen del juego va en una SurfaceView, que no se puede
 * recortar con esquinas redondeadas, así que se tapan por encima las cuatro esquinas (el cuadrado menos el cuarto de círculo)
 * con el mismo degradado del bisel. [radius] es el del hueco del bisel; [pad] lo que se mete la pantalla en él.
 */
@Composable
private fun ScreenCornerMask(radius: Dp, pad: Dp) {
    Canvas(Modifier.fillMaxSize()) {
        val r = radius.toPx()
        val p = pad.toPx()
        val whole = Rect(Offset.Zero, size)
        val outside = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(whole)
            addRoundRect(RoundRect(whole, CornerRadius(r)))
        }
        // el degradado del bisel (de arriba abajo) ocupa la pantalla más el relleno de cada lado
        drawPath(
            outside,
            Brush.verticalGradient(listOf(Color(0xFF05060A), Color(0xFF10121C)), startY = -p, endY = size.height + p),
        )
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
