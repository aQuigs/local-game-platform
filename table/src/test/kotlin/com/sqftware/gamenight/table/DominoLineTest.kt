package com.sqftware.gamenight.table

import com.sqftware.gamenight.table.DominoLine.Companion.LEFT
import com.sqftware.gamenight.table.DominoLine.Companion.RIGHT
import com.sqftware.gamenight.table.DominoLine.Companion.START
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DominoLineTest {
    private val line = DominoLine().adding(Domino(5, 3), START)

    @Test
    fun aTileGoesOnAnEndThatItMatchesWithItsOtherHalfOpen() {
        assertEquals(listOf(START), DominoLine().placesFor(Domino(2, 1)))
        assertEquals(listOf(listOf(LEFT, RIGHT), listOf(LEFT), emptyList()), listOf(Domino(5, 3), Domino(6, 5), Domino(2, 1)).map(line::placesFor))

        assertEquals(DominoLine(Domino(5, 3), listOf(Domino(5, 6)), listOf(Domino(3, 0))), line.adding(Domino(6, 5), LEFT).adding(Domino(3, 0), RIGHT))
        assertThrows(IllegalStateException::class.java) { line.adding(Domino(6, 5), RIGHT) }
    }

    @Test
    fun anEndCountsTheHalfThatIsOpenOrAllOfADouble() {
        assertEquals(8, line.open)
        assertEquals(listOf(Triple(LEFT, 5, 10), Triple(RIGHT, 3, 3)), line.adding(Domino(5, 5), LEFT).ends.map { Triple(it.pile, it.number, it.dots) })
        assertEquals(13, line.adding(Domino(5, 5), LEFT).open)
    }

    @Test
    fun aDoubleThatStartsTheLineCountsOnceUntilItIsPlayedOnAndThenWholeWhileOneSideIsOpen() {
        val double = DominoLine().adding(Domino(5, 5), START)

        assertEquals(10, double.open)
        assertEquals(14, double.adding(Domino(5, 4), RIGHT).open)
        assertEquals(6, double.adding(Domino(5, 4), RIGHT).adding(Domino(5, 2), LEFT).open)
    }
}
