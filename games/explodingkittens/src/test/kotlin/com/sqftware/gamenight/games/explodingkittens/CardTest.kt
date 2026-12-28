package com.sqftware.gamenight.games.explodingkittens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CardTest {
    @Test
    fun `the box holds 56 cards, each with its picture`() {
        assertEquals(56, Card.deck.toSet().size)
        for (copy in Card.deck) assertNotNull("$copy", javaClass.getResource("/" + copy.piece.set.picture(copy.piece.card)))
    }
}
