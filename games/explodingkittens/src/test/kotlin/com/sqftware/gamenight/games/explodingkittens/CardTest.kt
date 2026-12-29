package com.sqftware.gamenight.games.explodingkittens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CardTest {
    @Test
    fun `the box holds 56 cards, each with its picture`() {
        assertEquals(56, Card.deck().toSet().size)
        for (copy in Card.deck(boxes = 2)) assertNotNull("$copy", javaClass.getResource("/" + copy.piece.set.picture(copy.piece.card)))
    }

    @Test
    fun `there are boxes enough for a kitten for everyone but the winner`() =
        assertEquals(listOf(1, 1, 2, 2, 3, 10), listOf(2, 5, 6, 9, 10, 40).map(Card::boxesFor))
}
