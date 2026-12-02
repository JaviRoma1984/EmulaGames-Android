package com.emulajuegos.app.data

import android.content.Context

/** Paletas de la pantalla de la Game Boy original (nombres tal como los entiende el nucleo mGBA). */
object GbPalettes {
    const val DEFAULT = "DMG Green"
    val all: List<Pair<String, String>> = listOf(
        "Verde clásico" to "DMG Green",
        "Pocket (gris)" to "GB Pocket",
        "Light (luz de fondo)" to "GB Light",
        "Grises" to "Grayscale",
    )
}

/** Filtros de imagen. */
enum class ScreenFilter(val id: String, val label: String) {
    SHARP("nitida", "Nítida"),
    SMOOTH("suave", "Suave"),
    LCD("lcd", "Rejilla LCD");

    companion object {
        fun fromId(id: String?): ScreenFilter = entries.firstOrNull { it.id == id } ?: SHARP
    }
}

/** Ajustes sencillos que se recuerdan entre partidas. */
class Settings(context: Context) {

    private val p = context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    var muted: Boolean
        get() = p.getBoolean("silencio", false)
        set(v) = p.edit().putBoolean("silencio", v).apply()

    /** Recreativas (MAME): los 6 botones (true) o solo 3, más grandes (false). */
    var arcadeSix: Boolean
        get() = p.getBoolean("recreativa_6_botones", true)
        set(v) = p.edit().putBoolean("recreativa_6_botones", v).apply()

    /** Joy-Con: cada uno en horizontal, con la palanca a la izquierda (true), o los dos en vertical como un mando. */
    var joyConSideways: Boolean
        get() = p.getBoolean("joycon_horizontal", true)
        set(v) = p.edit().putBoolean("joycon_horizontal", v).apply()

    /** Botones del mando físico cambiados a gusto del jugador, por consola (ver `ButtonMap`). */
    fun buttonMap(console: ConsoleDef): String? = p.getString("botones_${console.id}", null)

    fun setButtonMap(console: ConsoleDef, value: String) =
        p.edit().putString("botones_${console.id}", value).apply()

    var filter: ScreenFilter
        get() = ScreenFilter.fromId(p.getString("filtro", null))
        set(v) = p.edit().putString("filtro", v.id).apply()

    /** Última tele a la que se mandó el juego («nombre», IP y puerto), para ofrecerla otra vez. */
    var lastTv: String?
        get() = p.getString("tele", null)
        set(v) = p.edit().putString("tele", v).apply()

    fun palette(console: ConsoleDef): String =
        p.getString("paleta_${console.id}", null) ?: GbPalettes.DEFAULT

    fun setPalette(console: ConsoleDef, value: String) =
        p.edit().putString("paleta_${console.id}", value).apply()
}
