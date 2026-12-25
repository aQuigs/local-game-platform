package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TokenSheetTest {
    @Test
    fun whatShowsAnotherSideAsItIsTurnedHasAPictureOfItsOwnForThat() {
        for (sheet in TokenSheet.entries) {
            val sides = sheet.turned.values

            assertEquals("$sheet", sides.distinct(), sides.toList())
            assertTrue("$sheet", sides.none { side -> sheet.turned.keys.any { (picture, _) -> picture == side } })
            assertTrue("$sheet", sides.all { it - sheet.picture(0) in 0 until sheet.columns * sheet.rows })
        }
    }

    @Test
    fun onlyWhatHasNoPictureOfThatSideIsTurnedItself() {
        val (road, number) = listOf(23, 0).map { Token(TokenSheet.CATANTOKENS.picture(it), "Road") }

        assertEquals(road, road.asSeen)
        assertEquals(road.copy(picture = TokenSheet.CATANTOKENS.picture(50)), road.copy(turn = 60).asSeen)
        assertEquals(number.copy(turn = 60), number.copy(turn = 60).asSeen)
        assertEquals(road.copy(turn = 45), road.copy(turn = 45).asSeen)
    }
}
