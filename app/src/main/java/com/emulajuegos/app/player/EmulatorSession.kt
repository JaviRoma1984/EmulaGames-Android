package com.emulajuegos.app.player

import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.PixelCopy
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.lifecycleScope
import com.emulajuegos.app.data.ConsoleDef
import com.emulajuegos.app.data.Consoles
import com.emulajuegos.app.data.Game
import com.emulajuegos.app.data.GameLibrary
import com.emulajuegos.app.data.GameSaves
import com.emulajuegos.app.data.MameCatalog
import com.emulajuegos.app.data.MameSupport
import com.emulajuegos.app.data.ScreenFilter
import com.emulajuegos.app.data.Settings
import com.emulajuegos.app.tv.TvSender
import com.emulajuegos.app.tv.TvTarget
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.ShaderConfig
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile
import kotlin.coroutines.resume

fun ScreenFilter.toShader(): ShaderConfig = when (this) {
    ScreenFilter.SHARP -> ShaderConfig.Sharp
    ScreenFilter.SMOOTH -> ShaderConfig.Default
    ScreenFilter.LCD -> ShaderConfig.LCD
}

/**
 * Una partida en marcha: crea la vista del emulador (LibretroDroid), la pausa y
 * reanuda, guarda el estado al salir, lo recupera al abrir el juego (continua donde se dejo) y
 * vuelca la "bateria" del cartucho a disco.
 *
 * Es su propio [LifecycleOwner] (no el de la Activity) para poder pausar el juego
 * mientras el usuario abre un menu, sin que la Activity se entere:
 * LibretroDroid pausa video y audio cuando su ciclo de vida baja a STARTED.
 */
class EmulatorSession(
    private val activity: ComponentActivity,
    val game: Game,
    /** Archivo de la ROM que leera el nucleo (para los juegos de la carpeta elegida, una copia en cache). */
    private val romFile: File,
) : LifecycleOwner {

    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry

    val console: ConsoleDef = game.console
    val store = GameSaves(activity, game)
    private val settings = Settings(activity)

    // ---- estado que observa la interfaz ----
    /** Ya se ha pintado el primer fotograma. */
    var started by mutableStateOf(false)
        private set
    var errorCode by mutableStateOf<Int?>(null)
        private set
    /** El usuario tiene un menu/hoja abierto: el juego esta en pausa. */
    var userPaused by mutableStateOf(false)
        private set
    var muted by mutableStateOf(settings.muted)
        private set
    /** Recreativas: se ven los 6 botones (true) o solo 3 grandes (false). */
    var arcadeSix by mutableStateOf(settings.arcadeSix)
        private set
    /** Joy-Con: cada uno en horizontal (true) o los dos en vertical como un solo mando (false). */
    var joyConSideways by mutableStateOf(settings.joyConSideways)
        private set
    /** Qué hace cada botón del mando físico en los juegos de esta consola (ver [ButtonMap]). */
    var buttonMap by mutableStateOf(ButtonMap.decode(settings.buttonMap(console)))
        private set
    /** El panel «Botones del mando» está abierto: el mando no mueve el juego. */
    var configuringButtons by mutableStateOf(false)
        private set
    /** El botón del juego al que se le está eligiendo botón del mando; null si no se espera ninguno. */
    var capturing by mutableStateOf<PadButton?>(null)
        private set
    /** Lo que se tiene pulsado en el mando con el panel abierto (se ilumina su fila). */
    var heldWhileConfiguring by mutableStateOf(emptySet<PadButton>())
        private set
    /** Cambia cada vez que se conecta o desconecta un mando, para que el panel se entere. */
    var padsRevision by mutableStateOf(0)
        private set
    var fast by mutableStateOf(false)
        private set
    var palette by mutableStateOf(settings.palette(console))
        private set
    var filter by mutableStateOf(settings.filter)
        private set

    // ---- estado interno ----
    /** El nucleo ya cargo el juego: a partir de aqui se puede serializar. */
    @Volatile private var ready = false
    @Volatile private var destroyed = false
    private var activityResumed = false
    private var interacted = false
    /** Hay una partida autoguardada que recuperar cuando el juego pinte su primer fotograma. */
    private var pendingResume = console.resumable && store.canResume()
    /** Mientras se recupera la partida el juego se queda en pausa (sin enseñar «PAUSA»). */
    private var resuming = false
    /** Lo que se le ha mandado ya al juego: la suma de todo lo de abajo. */
    private var pressed: Set<PadButton> = emptySet()
    private var touchPressed: Set<PadButton> = emptySet() // botones del mando de la pantalla
    private val pads = PhysicalPads() // lo pulsado en los mandos físicos, aparato por aparato
    private var padStickDirs: Set<PadButton> = emptySet() // su palanca izquierda como cruceta, en consolas sin palanca
    private var stickX = 0f // palanca del mando de la pantalla
    private var stickY = 0f
    private var padLeft = Offset.Zero // palancas de los mandos físicos
    private var padRight = Offset.Zero
    private var sentLeft = Offset.Zero // lo último que se mandó al juego
    private var sentRight = Offset.Zero
    private var lastSram: ByteArray?
    private var flusher: Job? = null

    val retroView: GLRetroView

    init {
        val sram = store.readSram()
        lastSram = sram
        // MAME guarda aqui sus cosas (nvram, puntuaciones...); mejor que la carpeta ya exista.
        if (console.id == Consoles.MAME.id) File(activity.filesDir, "sistema/mame2003-plus").mkdirs()
        val data = GLRetroViewData(activity).apply {
            coreFilePath = console.coreLib
            gameFilePath = romFile.absolutePath
            systemDirectory = File(activity.filesDir, "sistema").apply { mkdirs() }.absolutePath
            savesDirectory = File(activity.filesDir, "nucleo").apply { mkdirs() }.absolutePath
            variables = buildVariables()
            saveRAMState = sram
            shader = filter.toShader()
            rumbleEventsEnabled = false
            preferLowLatencyAudio = true
        }
        retroView = GLRetroView(activity, data)
        registry.addObserver(retroView)
        // CREATED -> LibretroDroid carga el nucleo. Aun no se reanuda: eso lo decide la Activity.
        registry.currentState = Lifecycle.State.CREATED
        if (muted) retroView.audioEnabled = false
        collectEvents()
    }

    // ---- envio de la imagen a la tele (wifi) ----
    // Las copias de pantalla se piden desde un hilo propio, para no cargar el principal ~30 veces por segundo.
    private val copyThread = HandlerThread("emulagames-copia").apply { start() }
    private val copyHandler = Handler(copyThread.looper)

    /** Manda la pantalla del juego a la app de la tele; ver [TvSender]. */
    val tv = TvSender(
        scope = activity.lifecycleScope,
        title = game.title,
        consoleId = console.id,
        viewSize = { if (retroView.width > 0 && retroView.height > 0) retroView.width to retroView.height else null },
        grab = ::grabFrame,
    )

    /** La última tele a la que se envió el juego (para ofrecerla otra vez). */
    val lastTv: TvTarget? get() = TvTarget.fromPref(settings.lastTv)

    fun rememberTv(target: TvTarget) {
        settings.lastTv = target.toPref()
    }

    /**
     * Por qué no se pudo abrir el juego, si se puede saber mirando sus archivos (solo MAME: el emulador
     * solo dice «error 1», pero casi siempre es que falta la BIOS o que el .zip es de otra versión).
     * Lee el .zip y la carpeta: llamar fuera del hilo principal.
     */
    fun explainLoadFailure(): String? {
        if (console.id != Consoles.MAME.id) return null
        val entries = runCatching {
            ZipFile(romFile).use { zip -> zip.entries().asSequence().map { it.name }.toList() }
        }.getOrDefault(emptyList())
        val folder = romFile.parentFile?.list()?.toList().orEmpty()
        return MameSupport.explain(game.title, game.fileName, MameCatalog.get(activity), entries, folder)
    }

    private fun buildVariables(): Array<Variable> {
        val list = console.coreOptions.map { (k, v) -> Variable(k, v) }.toMutableList()
        if (console.id == Consoles.GB.id) {
            list.removeAll { it.key == "mgba_gb_colors" }
            list += Variable("mgba_gb_colors", palette)
        }
        if (console.id == Consoles.PSP.id && GameLibrary.hasFailed(activity, game.id)) {
            // Un juego que ya tumbó la app: «modo seguro», con la CPU interpretada (sin JIT) y sin memoria rápida.
            // Va más lento, pero evita lo que más suele fallar.
            list.removeAll { it.key == "ppsspp_cpu_core" || it.key == "ppsspp_fast_memory" }
            list += Variable("ppsspp_cpu_core", "Interpreter")
            list += Variable("ppsspp_fast_memory", "disabled")
        }
        return list.toTypedArray()
    }

    private fun collectEvents() {
        activity.lifecycleScope.launch {
            retroView.getGLRetroEvents().collect { event ->
                if (!ready) {
                    ready = true // la superficie se crea cuando el juego ya esta cargado
                    if (console.analog) selectAnalogController()
                }
                if (!started && !resuming && event is GLRetroView.GLRetroEvents.FrameRendered) {
                    if (pendingResume) {
                        pendingResume = false
                        resumeFromAutosave()
                    } else {
                        started = true
                    }
                }
            }
        }
        activity.lifecycleScope.launch {
            retroView.getGLRetroErrors().collect { errorCode = it }
        }
    }

    // ---------------------------------------------------------------- ciclo de vida

    fun onActivityResume() {
        activityResumed = true
        pressed = emptySet() // LibretroDroid recrea su estado de entrada al reanudar
        touchPressed = emptySet()
        pads.clear()
        padStickDirs = emptySet()
        stickX = 0f
        stickY = 0f
        padLeft = Offset.Zero
        padRight = Offset.Zero
        sentLeft = Offset.Zero
        sentRight = Offset.Zero
        updateLifecycle()
        flusher?.cancel()
        flusher = activity.lifecycleScope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(15_000)
                if (activityResumed) flushSram()
            }
        }
    }

    fun onActivityPause() {
        activityResumed = false
        pressed = emptySet()
        updateLifecycle()
        flusher?.cancel()
        // Todo lo que no se guarda ahora se pierde si el movil mata la app en segundo plano.
        flushSram()
        autoSave()
    }

    fun release() {
        destroyed = true
        tv.stop()
        copyThread.quitSafely()
        flusher?.cancel()
        registry.currentState = Lifecycle.State.DESTROYED
    }

    fun applyUserPaused(paused: Boolean) {
        if (userPaused == paused) return
        userPaused = paused
        updateLifecycle()
    }

    private fun updateLifecycle() {
        if (registry.currentState == Lifecycle.State.DESTROYED) return
        registry.currentState =
            if (activityResumed && !userPaused && !resuming) Lifecycle.State.RESUMED else Lifecycle.State.STARTED
    }

    /**
     * El juego sigue donde se dejo: con el juego en pausa (se ve «Cargando…») se devuelve el emulador al
     * estado autoguardado al salir y se reanuda. Si no se puede (archivo estropeado...), empieza normal.
     * La interfaz da el juego por arrancado con el primer fotograma de DESPUES, para no enseñar el titulo un instante.
     */
    private fun resumeFromAutosave() {
        resuming = true
        updateLifecycle()
        activity.lifecycleScope.launch {
            val state = withContext(Dispatchers.IO) { store.loadAuto() }
            if (state != null && !destroyed) {
                withContext(Dispatchers.Default) { runCatching { retroView.unserializeState(state) } }
            }
            resuming = false
            updateLifecycle()
        }
    }

    // ---------------------------------------------------------------- mando

    /** Los botones del mando de la pantalla (los dedos). */
    fun setPressed(buttons: Set<PadButton>) {
        touchPressed = buttons
        applyPressed()
    }

    /** Suma el mando de la pantalla y el de un mando físico y manda al juego solo lo que cambia. */
    private fun applyPressed() {
        // Los botones del mando físico pasan por lo que haya elegido el jugador; con el panel abierto no llegan al juego.
        val onPad = if (configuringButtons) emptySet() else buttonMap.apply(pads.keyButtons() + pads.axisButtons())
        val buttons = touchPressed + onPad + padStickDirs
        if (buttons == pressed) return
        val old = pressed
        for (b in old - buttons) retroView.sendKeyEvent(KeyEvent.ACTION_UP, b.keyCode)
        for (b in buttons - old) retroView.sendKeyEvent(KeyEvent.ACTION_DOWN, b.keyCode)
        pressed = buttons
        if (buttons.isNotEmpty()) interacted = true
    }

    /**
     * Los núcleos de PlayStation arrancan con el mando «normal» (solo botones): para que la palanca valga hay
     * que pedirles un mando con palancas (DualShock o analógico) de los que ofrecen.
     */
    private fun selectAnalogController() {
        runCatching {
            val options = retroView.getControllers().getOrNull(0) ?: return
            val pick = options.firstOrNull { it.description?.contains("dualshock", ignoreCase = true) == true }
                ?: options.firstOrNull { it.description?.contains("analog", ignoreCase = true) == true }
                ?: return
            retroView.setControllerType(0, pick.id)
        }
    }

    /** Palanca analógica izquierda (PSP y PlayStation): [x] e [y] de -1 a 1, con Y positivo hacia abajo; (0, 0) = suelta. */
    fun setStick(x: Float, y: Float) {
        if (x == stickX && y == stickY) return
        stickX = x
        stickY = y
        applySticks()
    }

    /** Palanca izquierda: manda la que esté más movida, la de la pantalla o la del mando físico. La derecha, solo la del mando. */
    private fun applySticks() {
        val touch = Offset(stickX, stickY)
        val left = if (padLeft.getDistance() > touch.getDistance()) padLeft else touch
        if (left != sentLeft) {
            sentLeft = left
            retroView.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_LEFT, left.x, left.y)
            if (left != Offset.Zero) interacted = true
        }
        if (padRight != sentRight) {
            sentRight = padRight
            retroView.sendMotionEvent(GLRetroView.MOTION_SOURCE_ANALOG_RIGHT, padRight.x, padRight.y)
            if (padRight != Offset.Zero) interacted = true
        }
    }

    // ---------------------------------------------------------------- mando físico (Bluetooth o USB)

    /** Una tecla de un mando físico. Devuelve true si la usa el juego (para que el sistema no la tome como «Atrás»...). */
    fun onGamepadKey(event: KeyEvent): Boolean {
        if (!GamepadInput.isGamepad(event)) return false
        val device = event.device
        val button = GamepadInput.buttonFor(
            event.keyCode, event.scanCode, device?.vendorId ?: 0, device?.productId ?: 0, joyConSideways,
        ) ?: return configuringButtons // con el panel de botones abierto, el mando no hace nada más
        when (event.action) {
            KeyEvent.ACTION_DOWN -> pads.key(event.deviceId, button, down = true)
            KeyEvent.ACTION_UP -> pads.key(event.deviceId, button, down = false)
        }
        if (configuringButtons) readConfigPresses()
        applyPressed()
        return true
    }

    /** Los ejes de un mando físico: cruceta (HAT), gatillos y las dos palancas. */
    fun onGamepadMotion(event: MotionEvent): Boolean {
        if (!GamepadInput.isGamepad(event) || event.action != MotionEvent.ACTION_MOVE) return false
        val joyCon = event.device?.let { GamepadInput.joyCon(it.vendorId, it.productId) }
        val state = GamepadInput.read(event)
        pads.move(event.deviceId, if (joyCon != null && joyConSideways) GamepadInput.sideways(state, joyCon) else state)
        if (configuringButtons) readConfigPresses()
        applyPads()
        return true
    }

    /** ¿Hay algún Joy-Con conectado? Entonces el menú ofrece cómo se sujetan. */
    fun joyConConnected(): Boolean = InputDevice.getDeviceIds().any { id ->
        InputDevice.getDevice(id)?.let { GamepadInput.joyCon(it.vendorId, it.productId) } != null
    }

    fun applyJoyConSideways(value: Boolean) {
        joyConSideways = value
        settings.joyConSideways = value
        pads.clear() // lo que estuviera pulsado se traducía de la otra manera
        applyPads()
    }

    /** Se ha conectado un mando. */
    fun onGamepadAdded() {
        padsRevision++
    }

    /** Un mando se ha apagado o desconectado: se suelta lo que tuviera pulsado. */
    fun onGamepadRemoved(deviceId: Int) {
        pads.remove(deviceId)
        if (configuringButtons) readConfigPresses()
        applyPads()
        padsRevision++
    }

    /** Manda al juego lo que suman los mandos físicos: botones y palancas. */
    private fun applyPads() {
        if (configuringButtons) {
            padLeft = Offset.Zero
            padRight = Offset.Zero
            padStickDirs = emptySet()
        } else if (console.analog) {
            padLeft = StickMath.analog(pads.left())
            padRight = StickMath.analog(pads.right())
            // Un Joy-Con en horizontal no tiene cruceta: su palanca la hace además, como la de la pantalla.
            padStickDirs = StickMath.directions(pads.dpadStick(), padStickDirs)
        } else {
            // Game Boy, Advance y recreativas no tienen palanca: la izquierda del mando hace de cruceta.
            padLeft = Offset.Zero
            padRight = Offset.Zero
            padStickDirs = StickMath.directions(pads.left(), padStickDirs)
        }
        applyPressed()
        applySticks()
    }

    // ---------------------------------------------------------------- botones del mando a gusto del jugador

    fun openButtonConfig() = setConfiguring(true)

    fun closeButtonConfig() = setConfiguring(false)

    private fun setConfiguring(value: Boolean) {
        configuringButtons = value
        capturing = null
        heldWhileConfiguring = emptySet()
        pads.clear() // nada de lo que hubiera pulsado pasa de un lado al otro
        applyPads()
    }

    /** Espera el siguiente botón del mando para el botón [target] del juego; tocarlo otra vez (o null) lo deja. */
    fun capture(target: PadButton?) {
        capturing = if (capturing == target) null else target
    }

    /** Los botones vuelven a hacer lo que hacían de fábrica. */
    fun resetButtons() {
        capturing = null
        saveButtonMap(ButtonMap())
    }

    private fun saveButtonMap(map: ButtonMap) {
        buttonMap = map
        settings.setButtonMap(console, map.encode())
    }

    /** Con el panel abierto: si se estaba esperando un botón, el que se acaba de pulsar en el mando se queda con él. */
    private fun readConfigPresses() {
        val held = pads.keyButtons() + pads.axisButtons()
        val fresh = held - heldWhileConfiguring
        heldWhileConfiguring = held
        val target = capturing ?: return
        val source = fresh.firstOrNull { it in ButtonMap.REMAPPABLE } ?: return
        saveButtonMap(buttonMap.assign(target, source))
        capturing = null
    }

    /** Qué mando físico hay conectado, para llamar a sus botones por su nombre. */
    fun padKind(): PadKind = when {
        joyConConnected() -> if (joyConSideways) PadKind.JOYCON_SIDEWAYS else PadKind.JOYCON_UPRIGHT
        InputDevice.getDeviceIds().any { id ->
            val device = InputDevice.getDevice(id)
            device != null && !device.isVirtual && (device.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        } -> PadKind.GAMEPAD
        else -> PadKind.NONE
    }

    // ---------------------------------------------------------------- guardado

    /**
     * Copia la pantalla del juego en [dest] (para mandarla a la tele). Devuelve false si ahora no se
     * puede: el juego no ha arrancado, la app esta en segundo plano...
     */
    suspend fun grabFrame(dest: Bitmap): Boolean = suspendCancellableCoroutine { cont ->
        val v = retroView
        if (!ready || destroyed || !activityResumed || v.width <= 0 || v.height <= 0) {
            cont.resume(false)
            return@suspendCancellableCoroutine
        }
        try {
            PixelCopy.request(v, dest, { result ->
                if (cont.isActive) cont.resume(result == PixelCopy.SUCCESS)
            }, copyHandler)
        } catch (e: Exception) {
            if (cont.isActive) cont.resume(false)
        }
    }

    /** Guarda en disco las partidas "de cartucho" (las que hace el propio juego con su menu). */
    @Synchronized
    fun flushSram() {
        if (!ready || destroyed) return
        val sram = runCatching { retroView.serializeSRAM() }.getOrNull() ?: return
        if (sram.isEmpty()) return
        if (lastSram?.contentEquals(sram) == true) return
        runCatching { store.writeSram(sram) }.onSuccess { lastSram = sram }
    }

    /**
     * Autoguardado al salir o al irse la app a segundo plano: al volver a abrir el juego continua justo
     * ahi (ver [resumeFromAutosave]). Solo si el usuario llego a tocar algun boton, para no pisar un buen
     * autoguardado con la pantalla de titulo.
     */
    fun autoSave() {
        if (!ready || destroyed || !interacted || !console.resumable) return // las recreativas no se guardan
        val state = runCatching { retroView.serializeState() }.getOrNull() ?: return
        if (state.isNotEmpty()) runCatching { store.saveAuto(state) }
    }

    // ---------------------------------------------------------------- opciones

    fun reset() {
        if (!ready || destroyed) return
        retroView.reset()
        // Al salir se guarda este principio (no el momento anterior): al volver empieza de cero.
        interacted = true
    }

    // (Se llaman "apply..." porque "setX" chocaria con el setter privado que Kotlin genera.)
    fun applyMuted(value: Boolean) {
        muted = value
        settings.muted = value
        retroView.audioEnabled = !value
    }

    fun applyArcadeSix(value: Boolean) {
        arcadeSix = value
        settings.arcadeSix = value
    }

    fun applyFast(value: Boolean) {
        fast = value
        retroView.frameSpeed = if (value) 2 else 1
    }

    fun applyPalette(value: String) {
        palette = value
        settings.setPalette(console, value)
        retroView.updateVariables(Variable("mgba_gb_colors", value))
        nudge()
    }

    fun applyFilter(value: ScreenFilter) {
        filter = value
        settings.filter = value
        retroView.shader = value.toShader()
        nudge()
    }

    /**
     * Con el juego en pausa (el cuadro de «Imagen y colores» esta abierto) deja correr unos
     * fotogramas para que el cambio de colores o de filtro se vea al momento.
     */
    private fun nudge() {
        if (!userPaused || !activityResumed || destroyed) return
        registry.currentState = Lifecycle.State.RESUMED
        activity.lifecycleScope.launch {
            delay(160)
            updateLifecycle() // vuelve a STARTED si sigue en pausa
        }
    }
}
