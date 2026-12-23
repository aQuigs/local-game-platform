package com.sqftware.gamenight.table

import com.sqftware.gamenight.table.DominoLine.Companion.DOWN
import com.sqftware.gamenight.table.DominoLine.Companion.LEFT
import com.sqftware.gamenight.table.DominoLine.Companion.RIGHT
import com.sqftware.gamenight.table.DominoLine.Companion.START
import com.sqftware.gamenight.table.DominoLine.Companion.UP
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

    @Test
    fun aSpinnerIsPlayedOnUpAndDownOnceThereIsATileOnBothSidesOfIt() {
        val oneSide = DominoLine(spins = true).adding(Domino(5, 5), START).adding(Domino(5, 4), RIGHT)
        assertEquals(listOf(LEFT), oneSide.placesFor(Domino(5, 1)))

        val covered = oneSide.adding(Domino(5, 2), LEFT)
        assertEquals(listOf(UP, DOWN), covered.placesFor(Domino(5, 1)))
        assertEquals(listOf(5, 1), covered.adding(Domino(1, 5), UP).up.single().let { listOf(it.first, it.second) })
    }

    @Test
    fun aSpinnerThatIsCoveredCountsForNothingAndItsOtherEndsOnlyOnceTheyHaveATile() {
        val covered = DominoLine(Domino(5, 5), listOf(Domino(5, 2)), listOf(Domino(5, 4)), spins = true)

        assertEquals(listOf(6, 7, 13), listOf(covered, covered.adding(Domino(5, 1), UP), covered.adding(Domino(5, 1), UP).adding(Domino(5, 6), DOWN)).map { it.open })
    }

    @Test
    fun theFirstDoubleIsTheSpinnerWhereverItIsPlayedAndTheLineGoesOutFromIt() {
        val begun = DominoLine(Domino(4, 6), left = listOf(Domino(4, 1)), right = listOf(Domino(6, 3)), spins = true)

        val toTheRight = begun.adding(Domino(3, 3), RIGHT)
        assertEquals(DominoLine(Domino(3, 3), left = listOf(Domino(3, 6), Domino(6, 4), Domino(4, 1)), spins = true), toTheRight)
        assertEquals(DominoLine(Domino(1, 1), right = listOf(Domino(1, 4), Domino(4, 6), Domino(6, 3)), spins = true), begun.adding(Domino(1, 1), LEFT))

        // A double after it is no spinner
        assertEquals(listOf(Domino(3, 5), Domino(5, 5)), toTheRight.adding(Domino(3, 5), RIGHT).adding(Domino(5, 5), RIGHT).right)
    }

    @Test
    fun aLineWithoutASpinnerHasTwoEndsWhateverIsPlayed() {
        val covered = line.adding(Domino(5, 5), LEFT).adding(Domino(3, 3), RIGHT)

        assertEquals(listOf(LEFT, RIGHT), covered.places)
        assertEquals(listOf(START, LEFT, RIGHT), covered.views().map { it.id })
    }
}
