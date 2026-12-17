package com.sqftware.gamenight.cards

import org.junit.Assert.assertTrue
import org.junit.Test

class CardPicturesTest {
    // Whatever draws a card loads every deck's at once, so a deck without its pictures would leave no game's cards drawn
    @Test
    fun everyDeckDrawnFromPicturesHasThem() = assertTrue(CardPictures.decks.values.all { it.isNotEmpty() })
}
