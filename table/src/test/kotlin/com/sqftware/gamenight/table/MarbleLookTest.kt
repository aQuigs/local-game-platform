package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class MarbleLookTest {
    @Test
    fun marblesDifferWhateverTheirMake() {
        for (make in MarbleMake.entries) {
            assertEquals("$make", Ring.LOOKS.size, Ring.LOOKS.map { it.made(make) }.distinctBy { it.glass + it.inks }.size)
        }
    }

    @Test
    fun lightPassesOnlyACatsEye() {
        for (look in Ring.LOOKS) {
            assertEquals(listOf(look.isClear, true, false, false), MarbleMake.entries.map { look.made(it).isClear })
        }
    }

    @Test
    fun aGamesOwnMarblesAndSwirlsStayAsTheyAre() {
        for (look in Ring.LOOKS) {
            assertSame(look, look.made(MarbleMake.CLASSIC))
            if (!look.isClear) assertSame(look, look.made(MarbleMake.SWIRL))
        }
    }
}
