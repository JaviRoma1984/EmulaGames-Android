package com.emulajuegos.app.player

import androidx.compose.ui.geometry.Offset

/**
 * Lo que está pulsado en los mandos físicos, aparato por aparato. Dos Joy-Con son dos aparatos distintos que juegan
 * juntos: lo que cuente uno (por ejemplo, al mover su palanca) no puede soltar lo del otro.
 */
class PhysicalPads {
    private val keys = HashMap<Int, Set<PadButton>>() // aparato -> botones que llegan como teclas
    private val moves = HashMap<Int, GamepadInput.State>() // aparato -> su último movimiento (ejes)

    fun key(device: Int, button: PadButton, down: Boolean) {
        val now = keys[device].orEmpty()
        keys[device] = if (down) now + button else now - button
    }

    fun move(device: Int, state: GamepadInput.State) {
        moves[device] = state
    }

    /** El mando se ha apagado o desconectado: se olvida todo lo suyo. */
    fun remove(device: Int) {
        keys.remove(device)
        moves.remove(device)
    }

    fun clear() {
        keys.clear()
        moves.clear()
    }

    /** Los botones que llegan como teclas, de todos los mandos. */
    fun keyButtons(): Set<PadButton> = keys.values.flatMapTo(HashSet()) { it }

    /** La cruceta de eje y los gatillos, de todos los mandos. */
    fun axisButtons(): Set<PadButton> = moves.values.flatMapTo(HashSet()) { it.buttons }

    /** La palanca izquierda: la más movida de todos los mandos (la que está quieta, o no existe, no manda). */
    fun left(): Offset = moves.values.map { it.left }.maxByOrNull { it.getDistance() } ?: Offset.Zero

    /** La palanca derecha, con el mismo criterio. */
    fun right(): Offset = moves.values.map { it.right }.maxByOrNull { it.getDistance() } ?: Offset.Zero

    /** La más movida de las palancas que hacen además de cruceta (las de los Joy-Con en horizontal). */
    fun dpadStick(): Offset =
        moves.values.filter { it.stickAsDpad }.map { it.left }.maxByOrNull { it.getDistance() } ?: Offset.Zero
}
