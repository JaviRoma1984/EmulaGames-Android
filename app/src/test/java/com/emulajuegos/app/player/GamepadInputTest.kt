package com.emulajuegos.app.player

import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GamepadInputTest {

    @Test
    fun `los cuatro botones de la derecha se cruzan por posicion`() {
        // Android llama A al de abajo, pero el RetroPad llama B al de abajo (la X de PlayStation)
        assertEquals(PadButton.B, GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_A))
        assertEquals(PadButton.A, GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_B))
        assertEquals(PadButton.Y, GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_X))
        assertEquals(PadButton.X, GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_Y))
    }

    @Test
    fun `hombros, gatillos, start, select y cruceta`() {
        assertEquals(PadButton.L, GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_L1))
        assertEquals(PadButton.R, GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_R1))
        assertEquals(PadButton.L2, GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_L2))
        assertEquals(PadButton.R2, GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_R2))
        assertEquals(PadButton.START, GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_START))
        assertEquals(PadButton.SELECT, GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_SELECT))
        assertEquals(PadButton.UP, GamepadInput.buttonFor(KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(PadButton.DOWN, GamepadInput.buttonFor(KeyEvent.KEYCODE_DPAD_DOWN))
        assertEquals(PadButton.LEFT, GamepadInput.buttonFor(KeyEvent.KEYCODE_DPAD_LEFT))
        assertEquals(PadButton.RIGHT, GamepadInput.buttonFor(KeyEvent.KEYCODE_DPAD_RIGHT))
    }

    @Test
    fun `lo que no se usa no se traduce`() {
        assertNull(GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_THUMBL))
        assertNull(GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_MODE))
        assertNull(GamepadInput.buttonFor(KeyEvent.KEYCODE_BACK))
    }

    @Test
    fun `en el Joy-Con derecho la X y la Y quedan en su sitio aunque Android las cambie`() {
        // con la distribución genérica la X (la de arriba) llega como BUTTON_X y la Y (la izquierda) como BUTTON_Y
        assertEquals(PadButton.X, joyConRight(KeyEvent.KEYCODE_BUTTON_X, 0x133))
        assertEquals(PadButton.Y, joyConRight(KeyEvent.KEYCODE_BUTTON_Y, 0x134))
        assertEquals(PadButton.B, joyConRight(KeyEvent.KEYCODE_BUTTON_A, 0x130)) // la B, abajo
        assertEquals(PadButton.A, joyConRight(KeyEvent.KEYCODE_BUTTON_B, 0x131)) // la A, a la derecha
        assertEquals(PadButton.START, joyConRight(KeyEvent.KEYCODE_BUTTON_START, 0x13b))
    }

    @Test
    fun `las flechas del Joy-Con izquierdo llegan como tecla desconocida y se reconocen`() {
        assertEquals(PadButton.UP, joyConLeft(KeyEvent.KEYCODE_UNKNOWN, 0x220))
        assertEquals(PadButton.DOWN, joyConLeft(KeyEvent.KEYCODE_UNKNOWN, 0x221))
        assertEquals(PadButton.LEFT, joyConLeft(KeyEvent.KEYCODE_UNKNOWN, 0x222))
        assertEquals(PadButton.RIGHT, joyConLeft(KeyEvent.KEYCODE_UNKNOWN, 0x223))
        assertEquals(PadButton.L2, joyConLeft(KeyEvent.KEYCODE_BUTTON_L2, 0x138))
        assertNull(joyConLeft(KeyEvent.KEYCODE_BUTTON_Z, 0x135)) // el botón de captura no se usa
    }

    @Test
    fun `a los demas mandos no se les cambia nada`() {
        // el mando Pro de la Switch (2009) ya trae en Android su distribución: la X de arriba llega como BUTTON_Y
        assertEquals(PadButton.X, GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_Y, 0x133, 0x057e, 0x2009, true))
        // otro fabricante con el mismo código de tecla
        assertEquals(PadButton.Y, GamepadInput.buttonFor(KeyEvent.KEYCODE_BUTTON_X, 0x133, 0x045e, 0x02fd, true))
        assertNull(GamepadInput.buttonFor(KeyEvent.KEYCODE_UNKNOWN, 0x220, 0x045e, 0x02fd, true))
    }

    @Test
    fun `Joy-Con izquierdo en horizontal - los botones valen por el sitio que ocupan tumbado`() {
        // con la palanca a la izquierda, la flecha de la derecha queda arriba y la de abajo, a la derecha
        assertEquals(PadButton.X, sidewaysLeft(0x223))
        assertEquals(PadButton.A, sidewaysLeft(0x221))
        assertEquals(PadButton.B, sidewaysLeft(0x222))
        assertEquals(PadButton.Y, sidewaysLeft(0x220))
        assertEquals(PadButton.L, sidewaysLeft(0x137)) // SL
        assertEquals(PadButton.R, sidewaysLeft(0x139)) // SR
        assertEquals(PadButton.START, sidewaysLeft(0x13a)) // −
        assertEquals(PadButton.SELECT, sidewaysLeft(0x135)) // captura
        assertNull(sidewaysLeft(0x13d)) // pulsar la palanca no hace nada
    }

    @Test
    fun `Joy-Con derecho en horizontal - los botones valen por el sitio que ocupan tumbado`() {
        // con la palanca a la izquierda, la Y queda arriba, la X a la derecha, la A abajo y la B a la izquierda
        assertEquals(PadButton.X, sidewaysRight(0x134))
        assertEquals(PadButton.A, sidewaysRight(0x133))
        assertEquals(PadButton.B, sidewaysRight(0x131))
        assertEquals(PadButton.Y, sidewaysRight(0x130))
        assertEquals(PadButton.L, sidewaysRight(0x136)) // SL
        assertEquals(PadButton.R, sidewaysRight(0x138)) // SR
        assertEquals(PadButton.START, sidewaysRight(0x13b)) // +
        assertEquals(PadButton.SELECT, sidewaysRight(0x13c)) // la casita
    }

    @Test
    fun `la palanca de un Joy-Con tumbado se gira un cuarto de vuelta y hace tambien de cruceta`() {
        // izquierdo: empujar hacia arriba, tumbado, es empujar hacia su derecha; hacia la derecha, hacia su base
        assertStick(0f, -1f, GamepadInput.JoyCon.LEFT, left = Offset(1f, 0f))
        assertStick(1f, 0f, GamepadInput.JoyCon.LEFT, left = Offset(0f, 1f))
        // derecho (girado al otro lado): su palanca llega por los ejes de la palanca derecha
        assertStick(0f, -1f, GamepadInput.JoyCon.RIGHT, right = Offset(-1f, 0f))
        assertStick(1f, 0f, GamepadInput.JoyCon.RIGHT, right = Offset(0f, -1f))
    }

    private fun assertStick(
        x: Float,
        y: Float,
        joyCon: GamepadInput.JoyCon,
        left: Offset = Offset.Zero,
        right: Offset = Offset.Zero,
    ) {
        val out = GamepadInput.sideways(GamepadInput.State(emptySet(), left, right), joyCon)
        assertEquals(x, out.left.x, 0.001f)
        assertEquals(y, out.left.y, 0.001f)
        assertEquals(Offset.Zero, out.right)
        assertTrue(out.stickAsDpad)
    }

    private fun joyConLeft(keyCode: Int, scanCode: Int) = GamepadInput.buttonFor(keyCode, scanCode, 0x057e, 0x2006, false)

    private fun joyConRight(keyCode: Int, scanCode: Int) = GamepadInput.buttonFor(keyCode, scanCode, 0x057e, 0x2007, false)

    private fun sidewaysLeft(scanCode: Int) = GamepadInput.buttonFor(KeyEvent.KEYCODE_UNKNOWN, scanCode, 0x057e, 0x2006, true)

    private fun sidewaysRight(scanCode: Int) = GamepadInput.buttonFor(KeyEvent.KEYCODE_UNKNOWN, scanCode, 0x057e, 0x2007, true)

    @Test
    fun `la cruceta de eje y los gatillos analogicos valen como botones`() {
        assertEquals(setOf(PadButton.LEFT), GamepadInput.axisButtons(-1f, 0f, 0f, 0f))
        assertEquals(setOf(PadButton.DOWN, PadButton.L2), GamepadInput.axisButtons(0f, 1f, 0.9f, 0f))
        assertEquals(setOf(PadButton.R2), GamepadInput.axisButtons(0.3f, -0.3f, 0.2f, 0.6f)) // hat a medias: no cuenta
        assertEquals(emptySet<PadButton>(), GamepadInput.axisButtons(0f, 0f, 0f, 0f))
    }
}
