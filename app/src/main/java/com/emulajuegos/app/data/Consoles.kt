package com.emulajuegos.app.data

import androidx.compose.ui.graphics.Color

/** Dibujo del mando en pantalla. */
enum class PadStyle { GAMEBOY, GAMEBOY_ADVANCE, ARCADE, PSP, PLAYSTATION }

/** Forma del icono que se dibuja en la tarjeta de cada consola. */
enum class GlyphKind { HANDHELD_PORTRAIT, HANDHELD_LANDSCAPE, ARCADE, PSP, PS1, PS2 }

/**
 * Una consola: la familia Game Boy, las de Sony (PSP, PlayStation y PlayStation 2) o la maquina recreativa de MAME.
 * Las versiones "gemelas"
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
    /**
     * Los juegos son archivos de cientos de MB (la PSP): al jugar se copian a la cache de la app de uno en
     * uno (se borra la copia del anterior para no llenar el movil).
     */
    val bigFiles: Boolean = false,
    /** Tiene palancas analogicas en el mando de la pantalla (PSP, PlayStation y PlayStation 2). */
    val analog: Boolean = false,
    /** Con dos palancas (la izquierda y la derecha): PlayStation y PlayStation 2; la PSP solo tiene una. */
    val twoSticks: Boolean = false,
    /** No arranca sin una BIOS de la consola (la PS2); la PS1 funciona sin ella, con una de emergencia. */
    val needsBios: Boolean = false,
) {
    /** Se juega con el movil de lado (Game Boy Advance, PSP y MAME); Game Boy y Color, en vertical. */
    val landscape: Boolean get() = padStyle != PadStyle.GAMEBOY

    /** Es una recreativa: no guarda nada y cada vez empieza desde el principio. */
    val arcade: Boolean get() = padStyle == PadStyle.ARCADE
}

object Consoles {

    // mGBA cubre Game Boy, Game Boy Color y Game Boy Advance con un solo nucleo.
    private const val MGBA = "libmgba_libretro_android.so"

    // MAME 2003-Plus: el MAME que mejor va en moviles (recreativas de los 80 y 90).
    private const val MAME_CORE = "libmame2003_plus_libretro_android.so"

    // PPSSPP: el emulador de PSP (libretro). Necesita sus archivos de sistema (ver PspAssets).
    private const val PSP_CORE = "libppsspp_libretro_android.so"

    // PCSX ReARMed (PlayStation) y ARMSX2 (PlayStation 2, de la familia de PCSX2 y pensado para moviles ARM).
    private const val PS1_CORE = "libpcsx_rearmed_libretro_android.so"
    private const val PS2_CORE = "libarmsx2_libretro_android.so"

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
     * PSP (PPSSPP): los juegos son imagenes .iso, .cso o .pbp, de cientos de MB. Se pinta con OpenGL ES (LibretroDroid
     * no tiene Vulkan). Sin autoguardado del momento exacto: un estado de la PSP pesa decenas de MB; las partidas
     * se guardan con el menu del propio juego, en la «memory stick» de la app.
     */
    val PSP = ConsoleDef(
        id = "psp", name = "PSP", maker = "Sony", year = 2004,
        family = "PlayStation Portable",
        extensions = listOf("iso", "cso", "pbp"),
        coreLib = PSP_CORE,
        screenAspect = 16f / 9f,
        padStyle = PadStyle.PSP,
        glyph = GlyphKind.PSP,
        colorStart = Color(0xFF3D8BFF), colorEnd = Color(0xFF0B2A66),
        coreOptions = listOf(
            "ppsspp_backend" to "opengl", // el nucleo elegiria Vulkan solo; LibretroDroid pinta con OpenGL ES
        ),
        tagline = "Sony · 2004 · .iso .cso .pbp",
        resumable = false,
        bigFiles = true,
        analog = true,
    )

    /**
     * PlayStation (PCSX ReARMed): discos en .cue (con su .bin), .chd, .iso o .pbp (los juegos de PS1 «de la tienda
     * de PSP»). Funciona sin BIOS (con una de emergencia); con la BIOS de la consola va mejor. Se pinta por
     * software, como una Game Boy Advance: el autoguardado y la tarjeta de memoria funcionan igual.
     */
    val PS1 = ConsoleDef(
        id = "ps1", name = "PlayStation", maker = "Sony", year = 1994,
        family = "PS1",
        extensions = listOf("cue", "chd", "pbp", "iso"),
        coreLib = PS1_CORE,
        screenAspect = 4f / 3f,
        padStyle = PadStyle.PLAYSTATION,
        glyph = GlyphKind.PS1,
        colorStart = Color(0xFFB4B9CC), colorEnd = Color(0xFF353B52),
        tagline = "Sony · 1994 · Discos .cue .chd .pbp",
        bigFiles = true,
        analog = true,
        twoSticks = true,
    )

    /**
     * PlayStation 2 (ARMSX2, de la familia de PCSX2): discos en .iso, .chd o .cso. Necesita una BIOS de PS2 de
     * la propia consola del usuario (no se puede incluir ni bajar). Se pinta con OpenGL ES. Es una consola muy
     * pesada: en un movil de gama media muchos juegos irán lentos. Sin autoguardado del momento exacto.
     */
    val PS2 = ConsoleDef(
        id = "ps2", name = "PlayStation 2", maker = "Sony", year = 2000,
        family = "PS2",
        extensions = listOf("iso", "chd", "cso"),
        coreLib = PS2_CORE,
        screenAspect = 4f / 3f,
        padStyle = PadStyle.PLAYSTATION,
        glyph = GlyphKind.PS2,
        colorStart = Color(0xFF4F7BFF), colorEnd = Color(0xFF10163A),
        coreOptions = listOf(
            "armsx2_renderer" to "OpenGL", // el nucleo usaria Vulkan solo; LibretroDroid pinta con OpenGL ES
        ),
        tagline = "Sony · 2000 · Discos .iso .chd",
        resumable = false,
        bigFiles = true,
        analog = true,
        twoSticks = true,
        needsBios = true,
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

    val all: List<ConsoleDef> = listOf(GB, GBC, GBA, PS1, PS2, PSP, MAME)

    fun byId(id: String): ConsoleDef? = all.firstOrNull { it.id == id }

    /**
     * Las consolas a las que puede pertenecer un archivo por su extension. Casi siempre es una sola; las imagenes de
     * disco (.iso, .chd, .pbp, .cso) pueden ser de PSP, PlayStation o PlayStation 2: ahi hay que mirar dentro del
     * archivo (ver DiscSniffer).
     */
    fun candidates(ext: String): List<ConsoleDef> {
        val e = ext.lowercase()
        return all.filter { e in it.extensions }
    }

    /** La consola de una extension que solo pertenece a una; null si no es de ninguna o si hay que mirar dentro. */
    fun byExtension(ext: String): ConsoleDef? = candidates(ext).singleOrNull()
}
