package com.emulajuegos.app.player

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import kotlin.math.max

/**
 * Un mando físico (Bluetooth o USB): traduce sus botones y ejes a los del mando de la app. Los cuatro botones de la
 * derecha se traducen POR POSICIÓN, como el RetroPad de libretro: el de abajo es B (la ✕ de PlayStation), el de la
 * derecha A (○), el de la izquierda Y (□) y el de arriba X (△). Android los llama A, B, X e Y en un mando tipo Xbox
 * (el A es el de abajo), así que hay que cruzarlos; en las consolas de Nintendo también queda como el original
 * (la A está a la derecha de la B).
 */
object GamepadInput {

    /**
     * Lo que dice un movimiento del mando: cruceta y gatillos como botones, y las dos palancas (de -1 a 1, Y hacia abajo).
     * [stickAsDpad]: la palanca izquierda hace además de cruceta (un Joy-Con en horizontal no tiene otra).
     */
    class State(val buttons: Set<PadButton>, val left: Offset, val right: Offset, val stickAsDpad: Boolean = false)

    /** Los dos Joy-Con de la Switch, que Android ve como dos mandos distintos. */
    enum class JoyCon { LEFT, RIGHT }

    /** ¿Viene la tecla de un mando (y no del teclado ni de la pantalla)? */
    fun isGamepad(event: KeyEvent): Boolean =
        event.isFromSource(InputDevice.SOURCE_GAMEPAD) || event.isFromSource(InputDevice.SOURCE_JOYSTICK)

    /** ¿Viene el movimiento de las palancas de un mando? */
    fun isGamepad(event: MotionEvent): Boolean =
        event.isFromSource(InputDevice.SOURCE_JOYSTICK) || event.isFromSource(InputDevice.SOURCE_GAMEPAD)

    /** El botón de la app que corresponde a una tecla de mando; null si no se usa (L3, R3, el botón central...). */
    fun buttonFor(keyCode: Int): PadButton? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> PadButton.B // el de abajo
        KeyEvent.KEYCODE_BUTTON_B -> PadButton.A // el de la derecha
        KeyEvent.KEYCODE_BUTTON_X -> PadButton.Y // el de la izquierda
        KeyEvent.KEYCODE_BUTTON_Y -> PadButton.X // el de arriba
        KeyEvent.KEYCODE_BUTTON_L1 -> PadButton.L
        KeyEvent.KEYCODE_BUTTON_R1 -> PadButton.R
        KeyEvent.KEYCODE_BUTTON_L2 -> PadButton.L2
        KeyEvent.KEYCODE_BUTTON_R2 -> PadButton.R2
        KeyEvent.KEYCODE_BUTTON_START -> PadButton.START
        KeyEvent.KEYCODE_BUTTON_SELECT -> PadButton.SELECT
        KeyEvent.KEYCODE_DPAD_UP -> PadButton.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> PadButton.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> PadButton.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> PadButton.RIGHT
        else -> null
    }

    private const val NINTENDO = 0x057e
    private const val JOYCON_LEFT = 0x2006
    private const val JOYCON_RIGHT = 0x2007

    /** Cuál de los dos Joy-Con es el aparato; null si no es un Joy-Con. */
    fun joyCon(vendorId: Int, productId: Int): JoyCon? = when {
        vendorId != NINTENDO -> null
        productId == JOYCON_LEFT -> JoyCon.LEFT
        productId == JOYCON_RIGHT -> JoyCon.RIGHT
        else -> null
    }

    /**
     * Como el anterior, sabiendo además de qué aparato viene la tecla: los Joy-Con necesitan su propia traducción.
     * Android no trae su distribución de botones (solo la del mando Pro), así que se mira el código que manda el
     * controlador de Linux (hid-nintendo). [sideways]: cada Joy-Con en horizontal, con la palanca a la izquierda y SL y
     * SR arriba; si no, los dos en vertical, como las dos mitades de un mando.
     */
    fun buttonFor(keyCode: Int, scanCode: Int, vendorId: Int, productId: Int, sideways: Boolean): PadButton? {
        val joyCon = joyCon(vendorId, productId) ?: return buttonFor(keyCode)
        return if (sideways) sidewaysButton(joyCon, scanCode) else uprightButton(scanCode) ?: buttonFor(keyCode)
    }

    /** En vertical solo hay que corregir lo que la distribución genérica de Android hace mal. */
    private fun uprightButton(scanCode: Int): PadButton? = when (scanCode) {
        0x133 -> PadButton.X // la X del derecho es la de arriba (Android la cambia por la Y)
        0x134 -> PadButton.Y // la Y, la de la izquierda
        0x220 -> PadButton.UP // las flechas del izquierdo (a Android le llegan como tecla desconocida)
        0x221 -> PadButton.DOWN
        0x222 -> PadButton.LEFT
        0x223 -> PadButton.RIGHT
        else -> null
    }

    /**
     * En horizontal cada Joy-Con es un mando pequeño entero: sus cuatro botones de la derecha valen por el sitio que
     * ocupan así tumbado, SL y SR son L y R, − (o +) es Start y el de captura (o el de la casita) es Select. Los dos
     * gatillos grandes quedan como L2 y R2.
     */
    private fun sidewaysButton(joyCon: JoyCon, scanCode: Int): PadButton? = when (joyCon) {
        JoyCon.LEFT -> when (scanCode) {
            0x223 -> PadButton.X // la flecha ▶ queda arriba
            0x221 -> PadButton.A // la ▼, a la derecha
            0x222 -> PadButton.B // la ◀, abajo
            0x220 -> PadButton.Y // la ▲, a la izquierda
            0x137 -> PadButton.L // SL
            0x139 -> PadButton.R // SR
            0x136 -> PadButton.L2 // L
            0x138 -> PadButton.R2 // ZL
            0x13a -> PadButton.START // −
            0x135 -> PadButton.SELECT // captura
            else -> null
        }
        JoyCon.RIGHT -> when (scanCode) {
            0x134 -> PadButton.X // la Y queda arriba
            0x133 -> PadButton.A // la X, a la derecha
            0x131 -> PadButton.B // la A, abajo
            0x130 -> PadButton.Y // la B, a la izquierda
            0x136 -> PadButton.L // SL
            0x138 -> PadButton.R // SR
            0x137 -> PadButton.L2 // R
            0x139 -> PadButton.R2 // ZR
            0x13b -> PadButton.START // +
            0x13c -> PadButton.SELECT // la casita
            else -> null
        }
    }

    /**
     * El movimiento de un Joy-Con en horizontal: su palanca está girada un cuarto de vuelta (cada uno hacia un lado),
     * pasa a ser la palanca izquierda del juego y hace además de cruceta.
     */
    fun sideways(state: State, joyCon: JoyCon): State {
        val stick = when (joyCon) {
            JoyCon.LEFT -> Offset(state.left.y, -state.left.x)
            JoyCon.RIGHT -> Offset(-state.right.y, state.right.x)
        }
        return State(state.buttons, stick, Offset.Zero, stickAsDpad = true)
    }

    /** Los ejes que valen como botones: la cruceta de algunos mandos (HAT) y los gatillos analógicos. */
    fun axisButtons(hatX: Float, hatY: Float, l2: Float, r2: Float): Set<PadButton> {
        val out = HashSet<PadButton>(4)
        if (hatX < -0.5f) out += PadButton.LEFT else if (hatX > 0.5f) out += PadButton.RIGHT
        if (hatY < -0.5f) out += PadButton.UP else if (hatY > 0.5f) out += PadButton.DOWN
        if (l2 > 0.5f) out += PadButton.L2
        if (r2 > 0.5f) out += PadButton.R2
        return out
    }

    /**
     * Lee un movimiento del mando. Palanca izquierda: X e Y. Derecha: Z y RZ (mandos tipo Xbox y DualShock), o RX y
     * RY si el mando no tiene Z. Gatillos: LTRIGGER/BRAKE y RTRIGGER/GAS. Un mando raro puede no encajar del todo.
     */
    fun read(e: MotionEvent): State {
        val l2 = max(e.getAxisValue(MotionEvent.AXIS_LTRIGGER), e.getAxisValue(MotionEvent.AXIS_BRAKE))
        val r2 = max(e.getAxisValue(MotionEvent.AXIS_RTRIGGER), e.getAxisValue(MotionEvent.AXIS_GAS))
        val buttons = axisButtons(e.getAxisValue(MotionEvent.AXIS_HAT_X), e.getAxisValue(MotionEvent.AXIS_HAT_Y), l2, r2)
        val hasZ = e.device?.getMotionRange(MotionEvent.AXIS_Z, e.source) != null
        val rx = e.getAxisValue(if (hasZ) MotionEvent.AXIS_Z else MotionEvent.AXIS_RX)
        val ry = e.getAxisValue(if (hasZ) MotionEvent.AXIS_RZ else MotionEvent.AXIS_RY)
        return State(
            buttons = buttons,
            left = Offset(e.getAxisValue(MotionEvent.AXIS_X), e.getAxisValue(MotionEvent.AXIS_Y)),
            right = Offset(rx, ry),
        )
    }
}
