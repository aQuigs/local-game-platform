package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Test

class NotebooksTest {
    private val notebooks = Notebooks()

    private fun rope(match: String, seat: Int) = notebooks[match, Seat(seat)]["Rope", Seat(2)]

    @Test
    fun aSeatKeepsItsMarksForAsLongAsItsGameLasts() {
        notebooks["first", Seat(0)].touch("Rope", Seat(2))

        assertEquals(listOf("", "✗"), listOf(rope("first", seat = 1), rope("first", seat = 0)))
        assertEquals("", rope("second", seat = 0))
    }
}
