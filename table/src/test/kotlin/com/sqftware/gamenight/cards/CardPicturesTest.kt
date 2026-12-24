package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.Fireworks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardPicturesTest {
    // Whatever draws a card loads every deck's at once, so a deck without its pictures would leave no game's cards drawn
    @Test
    fun everyDeckDrawnFromPicturesHasThem() = assertTrue(CardPictures.decks.values.all { it.isNotEmpty() })

    // A card without its ground would be drawn all the same, as a sign on nothing
    @Test
    fun aDeckHasAGroundForEachColorOrForNone() {
        val grounds = CardPictures.decks.map { (deck, svg) -> deck to CardColor.entries.filter { "\"${deck}_${it}_GROUND\"" in svg } }

        assertEquals(emptyList<Any>(), grounds.filter { (_, colors) -> colors.isNotEmpty() && colors != CardColor.entries })
    }

    @Test
    fun everyFireworkHasItsSymbols() = assertEquals(emptyList<String>(), Fireworks.all.values.flatMap { it.symbols }.distinct().filter { "id=\"$it\"" !in CardPictures.hanabi })
}
