package com.emulajuegos.app.data

/**
 * Mira DENTRO de una imagen de disco para saber de qué consola es. Las extensiones .iso, .chd, .pbp y .cso las
 * usan la PSP, la PlayStation y la PlayStation 2 (esta ya no se emula, pero sus discos se reconocen para no
 * confundirlos con los de las otras), así que el nombre no basta:
 *  - `.iso`: ISO 9660. La PSP lleva la carpeta «PSP_GAME»; PlayStation y PlayStation 2 llevan «SYSTEM.CNF»,
 *    donde PS2 dice «BOOT2» y PS1 dice «BOOT».
 *  - `.chd`: cabecera de MAME. Los CD (PlayStation) guardan sectores de 2448 bytes y los DVD (PlayStation 2),
 *    de 2048.
 *  - `.pbp`: de PSP, o un juego de PS1 «de la tienda de PSP» (lleva dentro «PSISOIMG» o «PSTITLEIMG»).
 *  - `.cso`: de PSP, salvo que ocupe más de lo que cabe en un UMD (entonces es un DVD de PS2).
 *  - `.cue`: PlayStation.
 */
object DiscSniffer {

    enum class Kind { PSP, PS1, PS2, UNKNOWN }

    /** Las extensiones de imagen de disco: se mira dentro siempre, aunque solo una consola las use (para apartar las de PS2). */
    val EXTENSIONS = setOf("iso", "chd", "pbp", "cso")

    /** Un disco de PSP (UMD) no llega a 2 GB: un .cso más grande es un DVD de PS2. */
    private const val UMD_MAX_BYTES = 2_000_000_000L

    fun sniff(extension: String, source: PspImage.Source): Kind = when (extension.lowercase()) {
        "cue" -> Kind.PS1
        "pbp" -> sniffPbp(source)
        "chd" -> sniffChd(source)
        "cso" -> sniffCso(source)
        "iso" -> sniffIso(source)
        else -> Kind.UNKNOWN
    }

    private fun sniffPbp(source: PspImage.Source): Kind = when (PspImage.check(source)) {
        PspImage.Result.OK -> Kind.PSP
        PspImage.Result.NOT_PSP -> Kind.PS1 // el único motivo por el que un .pbp «no es de PSP» es que sea de PS1
        PspImage.Result.NOT_AN_IMAGE, PspImage.Result.INCOMPLETE -> Kind.UNKNOWN // INCOMPLETE solo sale en los .iso
    }

    private fun sniffChd(source: PspImage.Source): Kind {
        val header = source.read(0, 124) ?: return Kind.UNKNOWN
        if (String(header, 0, 8, Charsets.ISO_8859_1) != "MComprHD") return Kind.UNKNOWN
        if (be32(header, 12) != 5L) return Kind.UNKNOWN // las versiones viejas del formato no se miran
        return when (be32(header, 60)) { // bytes por unidad
            2448L -> Kind.PS1
            2048L -> Kind.PS2
            else -> Kind.UNKNOWN
        }
    }

    private fun sniffCso(source: PspImage.Source): Kind {
        val header = source.read(0, 16) ?: return Kind.UNKNOWN
        if (String(header, 0, 4, Charsets.ISO_8859_1) != "CISO") return Kind.UNKNOWN
        var total = 0L
        for (i in 7 downTo 0) total = (total shl 8) or (header[8 + i].toLong() and 0xFF)
        return if (total > UMD_MAX_BYTES) Kind.PS2 else Kind.PSP
    }

    private fun sniffIso(source: PspImage.Source): Kind {
        val root = Iso9660.rootEntries(source) ?: return Kind.UNKNOWN
        if (root.any { it.isDirectory && it.name.equals("PSP_GAME", ignoreCase = true) }) return Kind.PSP
        val cnf = root.firstOrNull { !it.isDirectory && it.name.equals("SYSTEM.CNF", ignoreCase = true) }
            ?: return Kind.UNKNOWN
        val text = Iso9660.readFile(source, cnf, 2048)?.let { String(it, Charsets.ISO_8859_1).uppercase() }
            ?: return Kind.UNKNOWN
        return when {
            "BOOT2" in text -> Kind.PS2
            "BOOT" in text -> Kind.PS1
            else -> Kind.UNKNOWN
        }
    }

    private fun be32(b: ByteArray, at: Int): Long =
        ((b[at].toLong() and 0xFF) shl 24) or ((b[at + 1].toLong() and 0xFF) shl 16) or
            ((b[at + 2].toLong() and 0xFF) shl 8) or (b[at + 3].toLong() and 0xFF)
}
