package com.emulajuegos.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class GameOrderTest {

    private fun game(title: String, favorite: Boolean = false) = Game(
        id = "gb/$title.gb",
        console = Consoles.GB,
        title = title,
        fileName = "$title.gb",
        sizeBytes = 1L,
        isDemo = false,
        lastPlayed = null,
        favorite = favorite,
        file = null,
        uri = null,
        modified = 0L,
    )

    private fun titles(list: List<Game>) = list.map { it.title }

    @Test
    fun sinFavoritosVaPorOrdenAlfabetico() {
        val ordered = orderGames(listOf(game("Tetris"), game("Aladdin"), game("pac-man"), game("Bomberman")))
        assertEquals(listOf("Aladdin", "Bomberman", "pac-man", "Tetris"), titles(ordered))
    }

    @Test
    fun losFavoritosSalenPrimeroYTambienEnOrdenAlfabetico() {
        val ordered = orderGames(
            listOf(game("Aladdin"), game("Tetris", favorite = true), game("Bomberman"), game("Zelda", favorite = true)),
        )
        assertEquals(listOf("Tetris", "Zelda", "Aladdin", "Bomberman"), titles(ordered))
    }

    @Test
    fun alQuitarElFavoritoVuelveASuSitioAlfabetico() {
        val antes = orderGames(listOf(game("Aladdin"), game("Tetris", favorite = true), game("Bomberman")))
        assertEquals("Tetris", antes.first().title)
        val despues = orderGames(antes.map { it.copy(favorite = false) })
        assertEquals(listOf("Aladdin", "Bomberman", "Tetris"), titles(despues))
    }
}
