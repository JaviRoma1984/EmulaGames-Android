package com.emulajuegos.app.data

/**
 * Nombres de las recreativas más conocidas. Los juegos de MAME se llaman por un nombre corto de
 * archivo (pacman.zip, sf2.zip...); para los que están aquí sale su título de verdad en las listas y,
 * para el resto, el nombre del archivo con la primera letra en mayúscula.
 */
object MameTitles {

    private val known: Map<String, String> = mapOf(
        // Namco / Midway / clásicos de los 80
        "pacman" to "Pac-Man", "puckman" to "Puck Man", "mspacman" to "Ms. Pac-Man", "pacplus" to "Pac-Man Plus",
        "galaga" to "Galaga", "galaxian" to "Galaxian", "gaplus" to "Gaplus", "digdug" to "Dig Dug",
        "xevious" to "Xevious", "pole" to "Pole Position", "polepos" to "Pole Position", "bosco" to "Bosconian",
        "dkong" to "Donkey Kong", "dkongjr" to "Donkey Kong Jr.", "dkong3" to "Donkey Kong 3", "mario" to "Mario Bros.",
        "frogger" to "Frogger", "zaxxon" to "Zaxxon", "scramble" to "Scramble", "centiped" to "Centipede",
        "asteroid" to "Asteroids", "invaders" to "Space Invaders", "defender" to "Defender", "joust" to "Joust",
        "robotron" to "Robotron: 2084", "qbert" to "Q*bert", "tempest" to "Tempest", "bzone" to "Battlezone",
        "pooyan" to "Pooyan", "pengo" to "Pengo", "mpatrol" to "Moon Patrol", "timeplt" to "Time Pilot",
        "gyruss" to "Gyruss", "btime" to "Burger Time", "popeye" to "Popeye", "bombjack" to "Bomb Jack",
        "elevator" to "Elevator Action", "tutankhm" to "Tutankham", "rampage" to "Rampage", "gauntlet" to "Gauntlet",
        "paperboy" to "Paperboy", "marble" to "Marble Madness", "kungfum" to "Kung-Fu Master", "yiear" to "Yie Ar Kung-Fu",
        // Capcom
        "1942" to "1942", "1943" to "1943: The Battle of Midway", "1944" to "1944: The Loop Master",
        "1941" to "1941: Counter Attack", "commando" to "Commando", "gng" to "Ghosts'n Goblins",
        "ghouls" to "Ghouls'n Ghosts", "ffight" to "Final Fight", "knights" to "Knights of the Round",
        "captcomm" to "Captain Commando", "strider" to "Strider", "willow" to "Willow", "3wonders" to "Three Wonders",
        "sf2" to "Street Fighter II: The World Warrior", "sf2ce" to "Street Fighter II': Champion Edition",
        "sf2hf" to "Street Fighter II': Hyper Fighting", "ssf2" to "Super Street Fighter II",
        "msh" to "Marvel Super Heroes", "xmcota" to "X-Men: Children of the Atom", "dino" to "Cadillacs and Dinosaurs",
        "punisher" to "The Punisher", "varth" to "Varth: Operation Thunderstorm", "megaman2" to "Mega Man 2: The Power Fighters",
        // Konami / Irem / Taito
        "contra" to "Contra", "gryzor" to "Gryzor", "nemesis" to "Nemesis", "gradius" to "Gradius", "salamand" to "Salamander",
        "twinbee" to "TwinBee", "parodius" to "Parodius", "tmnt" to "Teenage Mutant Ninja Turtles", "simpsons" to "The Simpsons",
        "xmen" to "X-Men", "ddragon" to "Double Dragon", "ddragon2" to "Double Dragon II: The Revenge", "renegade" to "Renegade",
        "rtype" to "R-Type", "rtype2" to "R-Type II", "bublbobl" to "Bubble Bobble", "rainbow" to "Rainbow Islands",
        "arkanoid" to "Arkanoid", "operwolf" to "Operation Wolf", "darius" to "Darius", "rastan" to "Rastan",
        // SNK / Neo Geo
        "neogeo" to "Neo Geo (BIOS)", "mslug" to "Metal Slug", "mslug2" to "Metal Slug 2", "mslug3" to "Metal Slug 3",
        "mslug4" to "Metal Slug 4", "mslug5" to "Metal Slug 5", "mslugx" to "Metal Slug X", "kof94" to "The King of Fighters '94",
        "kof95" to "The King of Fighters '95", "kof96" to "The King of Fighters '96", "kof97" to "The King of Fighters '97",
        "kof98" to "The King of Fighters '98", "kof99" to "The King of Fighters '99", "kof2000" to "The King of Fighters 2000",
        "kof2001" to "The King of Fighters 2001", "kof2002" to "The King of Fighters 2002", "kof2003" to "The King of Fighters 2003",
        "samsho" to "Samurai Shodown", "samsho2" to "Samurai Shodown II", "samsho3" to "Samurai Shodown III",
        "fatfury1" to "Fatal Fury", "fatfursp" to "Fatal Fury Special", "garou" to "Garou: Mark of the Wolves",
        "rbff1" to "Real Bout Fatal Fury", "rbff2" to "Real Bout Fatal Fury 2", "lastblad" to "The Last Blade",
        "lastbld2" to "The Last Blade 2", "aof" to "Art of Fighting", "aof2" to "Art of Fighting 2", "aof3" to "Art of Fighting 3",
        "bstars" to "Baseball Stars Professional", "wh1" to "World Heroes", "wh2" to "World Heroes 2",
        // Cave / Psikyo / otros
        "ddonpach" to "DoDonPachi", "dodonpachi" to "DoDonPachi", "espgal" to "Espgaluda", "pgm" to "PGM (BIOS)",
    )

    /**
     * Título para enseñar en las listas: el de arriba si es de los conocidos; si no, el que lleva la tabla del
     * núcleo [catalog] (sin los paréntesis finales: «Tekken 3 (World, TET2/VER.E1)» -> «Tekken 3»); y si
     * tampoco está, el nombre del archivo con mayúscula inicial.
     */
    fun titleOf(fileName: String, catalog: MameCatalog? = null): String {
        val short = fileName.substringBeforeLast('.', fileName).trim()
        known[short.lowercase()]?.let { return it }
        catalog?.description(short)?.let { description ->
            val cleaned = stripTrailingParentheses(description)
            if (cleaned.isNotEmpty()) return cleaned
        }
        val clean = short.replace('_', ' ').replace('-', ' ').trim()
        return if (clean.isEmpty()) short else clean.replaceFirstChar { it.uppercaseChar() }
    }

    private val trailingParentheses = Regex("""\s*\([^()]*\)\s*$""")

    /** «Bloody Roar 2 (World)» -> «Bloody Roar 2»; si no queda nada, el texto de partida. */
    internal fun stripTrailingParentheses(text: String): String {
        var out = text.trim()
        while (true) {
            val next = out.replace(trailingParentheses, "")
            if (next == out) break
            out = next
        }
        return out.ifEmpty { text.trim() }
    }
}
