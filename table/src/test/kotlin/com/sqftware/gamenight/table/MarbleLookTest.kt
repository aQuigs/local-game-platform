package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class MarbleLookTest {
    private val games = listOf(Ring.LOOKS, Tube.LOOKS)

    @Test
    fun marblesOfOneGameDifferWhateverTheirMake() {
        for (looks in games) {
            for (make in MarbleMake.entries) {
                assertEquals("$make", looks.size, looks.map { it.made(make) }.distinctBy { it.glass + it.inks }.size)
            }
        }
    }

    @Test
    fun lightPassesOnlyACatsEye() {
        for (look in games.flatten()) {
            assertEquals(listOf(look.isClear, true, false, false), MarbleMake.entries.map { look.made(it).isClear })
        }
    }

    @Test
    fun aGamesOwnMarblesAndSwirlsStayAsTheyAre() {
        for (look in games.flatten()) {
            assertSame(look, look.made(MarbleMake.CLASSIC))
            if (!look.isClear) assertSame(look, look.made(MarbleMake.SWIRL))
        }
    }
}
