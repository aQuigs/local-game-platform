package com.sqftware.gamenight.games.munchkin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CardTest {
    private val doors = Card.deck(areDoors = true)
    private val treasures = Card.deck(areDoors = false)

    @Test
    fun `the box holds 95 Doors and 73 Treasures`() {
        assertEquals(95, doors.size)
        assertEquals(73, treasures.size)
    }

    @Test
    fun `every card has its picture`() {
        for (copy in doors + treasures) assertNotNull("$copy", javaClass.getResource("/" + copy.piece.set.picture(copy.piece.card)))
    }
}
