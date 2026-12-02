package com.emulajuegos.app.player

import com.emulajuegos.app.data.ConsoleDef
import com.emulajuegos.app.data.PadStyle

/**
 * Qué botón del juego hace cada botón del mando físico, a gusto del jugador. Los botones del mando se nombran por el sitio
 * que ocupan, tal como los da [GamepadInput] (B es el de abajo, A el de la derecha...), así que lo elegido vale igual para
 * un Joy-Con tumbado, para el otro y para cualquier mando. Siempre es un intercambio: al darle a un botón del mando otra
 * función, el que la tenía se queda con la del elegido, y así ningún botón del juego se queda sin sitio. La cruceta y las
 * palancas no se cambian.
 */
data class ButtonMap(private val changes: Map<PadButton, PadButton> = emptyMap()) {

    /** Lo que hace en el juego el botón del mando [source]. */
    fun target(source: PadButton): PadButton = changes[source] ?: source

    /** El botón del mando que hace [target] en el juego. */
    fun source(target: PadButton): PadButton = changes.entries.firstOrNull { it.value == target }?.key ?: target

    /** Traduce lo pulsado en el mando a lo que le llega al juego. */
    fun apply(pressed: Set<PadButton>): Set<PadButton> = pressed.mapTo(HashSet()) { target(it) }

    /** El botón del mando [source] pasa a hacer [target]; el que lo hacía se queda con lo de [source]. */
    fun assign(target: PadButton, source: PadButton): ButtonMap {
        if (target !in REMAPPABLE || source !in REMAPPABLE) return this
        val previous = source(target)
        if (previous == source) return this
        val next = HashMap(changes)
        next[previous] = target(source)
        next[source] = target
        return ButtonMap(next.filter { (from, to) -> from != to })
    }

    /** Para guardarlo: «mando>juego» separados por comas; vacío si no se ha cambiado nada. */
    fun encode(): String = changes.entries.sortedBy { it.key.ordinal }.joinToString(",") { "${it.key.name}>${it.value.name}" }

    companion object {
        /** Los botones que se pueden cambiar (los de movimiento, no). */
        val REMAPPABLE: Set<PadButton> = setOf(
            PadButton.A, PadButton.B, PadButton.X, PadButton.Y, PadButton.L, PadButton.R, PadButton.L2, PadButton.R2,
            PadButton.START, PadButton.SELECT,
        )

        /** Lee lo guardado; si está estropeado (o no es un intercambio completo), los botones quedan como vienen. */
        fun decode(text: String?): ButtonMap {
            if (text.isNullOrBlank()) return ButtonMap()
            val changes = HashMap<PadButton, PadButton>()
            for (pair in text.split(',')) {
                val from = byName(pair.substringBefore('>'))
                val to = byName(pair.substringAfter('>', ""))
                if (from == null || to == null) return ButtonMap()
                changes[from] = to
            }
            // Los cambiados tienen que repartirse entre ellos mismos: si no, algún botón del juego se perdería.
            return if (changes.keys == changes.values.toSet()) ButtonMap(changes) else ButtonMap()
        }

        private fun byName(name: String): PadButton? = REMAPPABLE.firstOrNull { it.name == name }
    }
}

/** El mando físico que hay conectado, para llamar a sus botones por su nombre. */
enum class PadKind { NONE, GAMEPAD, JOYCON_SIDEWAYS, JOYCON_UPRIGHT }

/** Los nombres que se enseñan en el panel «Botones del mando». */
object ButtonNames {

    /** Los botones del juego que se pueden elegir en cada consola, con el nombre que tienen en ella. */
    fun gameButtons(console: ConsoleDef): List<Pair<PadButton, String>> = when (console.padStyle) {
        PadStyle.GAMEBOY -> listOf(PadButton.A to "A", PadButton.B to "B") + startSelect
        PadStyle.GAMEBOY_ADVANCE ->
            listOf(PadButton.A to "A", PadButton.B to "B", PadButton.L to "L", PadButton.R to "R") + startSelect
        PadStyle.PLAYSTATION -> faces +
            listOf(PadButton.L to "L1", PadButton.R to "R1", PadButton.L2 to "L2", PadButton.R2 to "R2") + startSelect
        PadStyle.PSP -> faces + listOf(PadButton.L to "L", PadButton.R to "R") + startSelect
        PadStyle.ARCADE -> listOf(
            PadButton.B to "Botón 1", PadButton.A to "Botón 2", PadButton.Y to "Botón 3",
            PadButton.X to "Botón 4", PadButton.L to "Botón 5", PadButton.R to "Botón 6",
            PadButton.SELECT to "Moneda", PadButton.START to "Start",
        )
    }

    private val faces = listOf(
        PadButton.B to "✕ Equis", PadButton.A to "○ Círculo", PadButton.Y to "□ Cuadrado", PadButton.X to "△ Triángulo",
    )
    private val startSelect = listOf(PadButton.START to "Start", PadButton.SELECT to "Select")

    /** Cómo se llama, en el mando que se tiene en la mano, el botón que ocupa el sitio [source]. */
    fun onPad(source: PadButton, kind: PadKind): String {
        val sideways = kind == PadKind.JOYCON_SIDEWAYS
        val upright = kind == PadKind.JOYCON_UPRIGHT
        return when (source) {
            PadButton.X -> "Botón de arriba"
            PadButton.A -> "Botón de la derecha"
            PadButton.B -> "Botón de abajo"
            PadButton.Y -> "Botón de la izquierda"
            PadButton.L -> if (sideways) "SL" else if (upright) "L" else "L1"
            PadButton.R -> if (sideways) "SR" else if (upright) "R" else "R1"
            PadButton.L2 -> if (sideways) "Gatillo L o R" else if (upright) "ZL" else "L2"
            PadButton.R2 -> if (sideways) "Gatillo ZL o ZR" else if (upright) "ZR" else "R2"
            PadButton.START -> if (sideways) "− o +" else if (upright) "+" else "Start"
            PadButton.SELECT -> if (sideways) "Captura o casita" else if (upright) "−" else "Select"
            PadButton.UP -> "Cruceta arriba"
            PadButton.DOWN -> "Cruceta abajo"
            PadButton.LEFT -> "Cruceta izquierda"
            PadButton.RIGHT -> "Cruceta derecha"
        }
    }
}
