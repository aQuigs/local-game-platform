package com.sqftware.gamenight.table

import com.sqftware.gamenight.table.Lenses.Lit
import com.sqftware.gamenight.table.Lenses.Press
import org.junit.Assert.assertEquals
import org.junit.Test

class LensesTest {
    private val dark = Lenses()
    private val played = dark.copy(signals = listOf(2, 0), on = 480, off = 90)

    @Test
    fun signalsLightOneAfterAnotherFromWhenTheyAreShown() = assertEquals(listOf(Lit(2, 0, 480), Lit(0, 570, 1050)), played.lit(dark))

    @Test
    fun nothingLightsOnFirstSight() = assertEquals(emptyList<Lit>(), played.lit(null))

    @Test
    fun theSameSignalsLightAgainWhereTheyAreTimedAnew() {
        val razz = dark.copy(signals = listOf(2), on = 2_500, isBuzzing = true)

        assertEquals(listOf(Lit(2, 0, 680)), dark.copy(signals = listOf(2), on = 680).lit(razz))
    }

    @Test
    fun onlyPressesAfterThoseShownBeforeLightAsLongAsASignalButThoseOfSeatsHere() {
        val one = played.copy(presses = listOf(Press(1, Seat(0))), pressed = 1)

        assertEquals(listOf(Lit(1, 0, 480)), one.lit(played))
        assertEquals(listOf(Lit(3, 0, 480)), one.copy(presses = one.presses + Press(3, Seat(0)), pressed = 2).lit(one))
        assertEquals(emptyList<Lit>(), one.lit(played, here = setOf(Seat(0))))
    }

    @Test
    fun pressesThatArriveTogetherLightOneAfterAnotherByHowManyWerePressedBefore() {
        val ann = played.copy(presses = listOf(Press(1, Seat(0))), pressed = 1)
        val bea = played.copy(presses = listOf(Press(1, Seat(0)), Press(3, Seat(0)), Press(3, Seat(1))), pressed = 3)
        val trimmed = played.copy(presses = listOf(Press(3, Seat(1)), Press(2, Seat(1))), pressed = 4)

        assertEquals(listOf(Lit(3, 0, 480), Lit(3, 570, 1050)), bea.lit(ann))
        assertEquals("a press made here keeps its place", listOf(Lit(3, 570, 1050)), bea.lit(ann, setOf(Seat(0))))
        assertEquals(listOf(Lit(2, 0, 480)), trimmed.lit(bea))
    }
}
