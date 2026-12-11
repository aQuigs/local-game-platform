package com.sqftware.gamenight.cards

import org.junit.Assert.assertEquals
import org.junit.Test

class ChipsTest {
    @Test
    fun anAmountIsStackedInAsFewChipsAsItTakesWithTheMostValuableLowest() {
        assertEquals(emptyList<Int>(), chips(0))
        assertEquals(listOf(5), chips(5))
        assertEquals(listOf(5, 5, 1), chips(11))
        assertEquals(listOf(500, 100, 25, 5, 1), chips(631))
        assertEquals(List(6) { 5 }, chips(30, most = 5))
    }
}
