package com.emulajuegos.app.data

import androidx.compose.ui.graphics.Color

/** Dibujo del mando en pantalla. */
enum class PadStyle { GAMEBOY, GAMEBOY_ADVANCE, ARCADE }

/** Forma del icono que se dibuja en la tarjeta de cada consola. */
enum class GlyphKind { HANDHELD_PORTRAIT, HANDHELD_LANDSCAPE, ARCADE }

/**
 * Una consola de la familia Game Boy (o la maquina recreativa de MAME). Las versiones "gemelas"
 * (Pocket, Light, SP, Micro...) usan exactamente los mismos juegos que su familia, asi que comparten
 * entrada: lo unico que cambia entre ellas es el aspecto de la pantalla (paleta).
 */
data class ConsoleDef(
    val id: String,
    val name: String,
    val maker: String,
    val year: Int,
    /** Versiones de la familia que usan los mismos juegos. */
    val family: String,
    /** Extensiones de archivo (minusculas) que pertenecen a esta consola. */
    val extensions: List<String>,
    /** Libreria nativa del nucleo libretro (jniLibs/arm64-v8a). */
    val coreLib: String,
    /** Ancho/alto de la imagen del juego (160/144 = Game Boy). */
    val screenAspect: Float,
    val padStyle: PadStyle,
    val glyph: GlyphKind,
    val colorStart: Color,
    val colorEnd: Color,
    /** Opciones del nucleo (clave, valor) que se aplican al arrancar un juego. */
    val coreOptions: List<Pair<String, String>> = emptyList(),
    /** Texto de la tarjeta de la pantalla principal; si falta se usa «fabricante · año · familia». */
    val tagline: String? = null,
    /**
     * La partida se guarda sola al salir y el juego continua donde se dejo al volver a abrirlo. Las
     * recreativas no se guardan: empiezan siempre desde el principio.
     */
    val resumable: Boolean = true,
) {
    /** Se juega con el movil de lado (Game Boy Advance y MAME); Game Boy y Color, en vertical. */
    val landscape: Boolean get() = padStyle != PadStyle.GAMEBOY
}

object Consoles {

    // mGBA cubre Game Boy, Game Boy Color y Game Boy Advance con un solo nucleo.
    private const val MGBA = "libmgba_libretro_android.so"

    // MAME 2003-Plus: el MAME que mejor va en moviles (recreativas de los 80 y 90).
    private const val MAME_CORE = "libmame2003_plus_libretro_android.so"

    val GB = ConsoleDef(
        id = "gb", name = "Game Boy", maker = "Nintendo", year = 1989,
        family = "Incluye Pocket y Light",
        extensions = listOf("gb"),
        coreLib = MGBA,
        screenAspect = 160f / 144f,
        padStyle = PadStyle.GAMEBOY,
        glyph = GlyphKind.HANDHELD_PORTRAIT,
        colorStart = Color(0xFF8BAC0F), colorEnd = Color(0xFF306230),
        coreOptions = listOf(
            "mgba_gb_model" to "Game Boy",       // aspecto original, sin colorear
            "mgba_gb_colors" to "DMG Green",     // el verde de la pantalla clasica
            "mgba_sgb_borders" to "OFF",         // sin marco de Super Game Boy (cambia el tamano)
        ),
    )

    val GBC = ConsoleDef(
        id = "gbc", name = "Game Boy Color", maker = "Nintendo", year = 1998,
        family = "Juegos en color",
        extensions = listOf("gbc"),
        coreLib = MGBA,
        screenAspect = 160f / 144f,
        padStyle = PadStyle.GAMEBOY,
        glyph = GlyphKind.HANDHELD_PORTRAIT,
        colorStart = Color(0xFF9B59D0), colorEnd = Color(0xFF3B1F5E),
        coreOptions = listOf(
            "mgba_gb_model" to "Game Boy Color",
            "mgba_sgb_borders" to "OFF",
        ),
    )

    val GBA = ConsoleDef(
        id = "gba", name = "Game Boy Advance", maker = "Nintendo", year = 2001,
        family = "Incluye SP y Micro",
        extensions = listOf("gba"),
        coreLib = MGBA,
        screenAspect = 240f / 160f,
        padStyle = PadStyle.GAMEBOY_ADVANCE,
        glyph = GlyphKind.HANDHELD_LANDSCAPE,
        colorStart = Color(0xFF6C63FF), colorEnd = Color(0xFF2A2A7A),
    )

    /**
     * MAME: los juegos son los .zip de cada recreativa (pacman.zip, sf2.zip...). Los que son clones
     * necesitan el .zip de su «padre» y algunos la BIOS (neogeo.zip...), que tienen que estar en la misma
     * carpeta: la app copia todos los .zip de MAME al jugar.
     */
    val MAME = ConsoleDef(
        id = "mame", name = "MAME", maker = "Recreativas", year = 1980,
        family = "Máquinas arcade",
        extensions = listOf("zip"),
        coreLib = MAME_CORE,
        screenAspect = 4f / 3f,
        padStyle = PadStyle.ARCADE,
        glyph = GlyphKind.ARCADE,
        colorStart = Color(0xFFFF8A3D), colorEnd = Color(0xFF7A2E00),
        coreOptions = listOf(
            "mame2003-plus_skip_disclaimer" to "enabled",   // entrar directo al juego, sin las pantallas de aviso
            "mame2003-plus_skip_warnings" to "enabled",
            "mame2003-plus_input_interface" to "retropad",  // el mando de la pantalla, no el teclado
        ),
        tagline = "Recreativas · juegos .zip",
        resumable = false, // en una recreativa no se guarda la partida
    )

    val all: List<ConsoleDef> = listOf(GB, GBC, GBA, MAME)

    fun byId(id: String): ConsoleDef? = all.firstOrNull { it.id == id }

    fun byExtension(ext: String): ConsoleDef? {
        val e = ext.lowercase()
        return all.firstOrNull { e in it.extensions }
    }
}
