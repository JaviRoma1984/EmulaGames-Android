package com.emulajuegos.app.player

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun `la cruceta de eje y los gatillos analogicos valen como botones`() {
        assertEquals(setOf(PadButton.LEFT), GamepadInput.axisButtons(-1f, 0f, 0f, 0f))
        assertEquals(setOf(PadButton.DOWN, PadButton.L2), GamepadInput.axisButtons(0f, 1f, 0.9f, 0f))
        assertEquals(setOf(PadButton.R2), GamepadInput.axisButtons(0.3f, -0.3f, 0.2f, 0.6f)) // hat a medias: no cuenta
        assertEquals(emptySet<PadButton>(), GamepadInput.axisButtons(0f, 0f, 0f, 0f))
    }
}
