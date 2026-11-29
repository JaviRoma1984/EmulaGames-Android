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

    /** Lo que dice un movimiento del mando: cruceta y gatillos como botones, y las dos palancas (de -1 a 1, Y hacia abajo). */
    class State(val buttons: Set<PadButton>, val left: Offset, val right: Offset)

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
