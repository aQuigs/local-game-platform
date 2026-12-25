package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Length
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameFilterTest {
    private val quick = Candidate("Quick", fewest = 2, most = 4, length = Length.SHORT, difficulty = Difficulty.EASY)
    private val deep = Candidate("Deep", fewest = 2, most = 2, length = Length.LONG, difficulty = Difficulty.HARD)
    private val untold = Candidate("Untold", fewest = 2, most = 4)

    private fun GameFilter.shown() = listOf(quick, deep, untold).filter(::shows).map { it.game }

    @Test
    fun aGameHasToBeAllThatIsPickedAndAnyOfEach() {
        assertEquals(listOf("Quick", "Deep", "Untold"), GameFilter().shown())
        assertEquals(listOf("Quick", "Deep", "Untold"), GameFilter(lengths = setOf(Length.SHORT, Length.LONG)).shown())
        assertEquals(listOf("Untold"), GameFilter(difficulties = setOf(Difficulty.EASY), lengths = setOf(Length.LONG)).shown())
        assertEquals(listOf("Quick", "Untold"), GameFilter(playing = 3).shown())
    }

    @Test
    fun onlyAGameOfTurnsCanBePassedAround() {
        val atOnce = object : Game<Countdown.State> by Countdown {
            override val takesTurns = false
        }

        assertTrue(GameFilter(sharing = true).shows(Countdown))
        assertFalse(GameFilter(sharing = true).shows(atOnce))
        assertTrue(GameFilter(sharing = false).shows(atOnce))
    }

    @Test
    fun clearingItKeepsWhetherItAsksForOnePhone() {
        for (none in listOf(GameFilter(), GameFilter(sharing = false))) {
            assertFalse(none.isOn)
            assertEquals(none, none.copy(playing = 2, lengths = setOf(Length.LONG)).cleared)
        }
    }
}
