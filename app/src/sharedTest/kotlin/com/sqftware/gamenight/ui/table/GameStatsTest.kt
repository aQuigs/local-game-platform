package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.closeOverAll
import com.sqftware.gamenight.stillTable
import com.sqftware.gamenight.table.Chart
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Course
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.ResultLine
import com.sqftware.gamenight.table.Results
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The numbers of a game that is over, opened from its result. */
@RunWith(AndroidJUnit4::class)
class GameStatsTest {
    @get:Rule
    val compose = createComposeRule()

    private val names = listOf("Ann", "Bea", "Cy", "Dee", "Eli", "Fay")

    private fun show(results: Results?, players: Int = 2) {
        val seats = List(players, ::Seat)
        val link = stillTable(seats[0], seats, placedByLowest(players) { it.index }, results = results)

        compose.setContent { GameNightTheme { TableScreen(seats.map { Player(it, names[it.index]) }, listOf(link), Role.OnePhone({}, {}, {}), game = "Hearts") } }
        compose.mainClock.advanceTimeBy(1_500)
    }

    private fun results(players: Int) = Results(
        listOf(Count(2, "hand", "hands"), Count(1, "moon", "moons")),
        seconds = 4_000,
        listOf(ResultLine("Tricks taken", List(players) { it + 3 }), ResultLine("Worst hand", List(players) { 20.takeIf { _ -> it == 0 } }), ResultLine("Time taken", List(players) { 64 }, Measure.SECONDS), ResultLine("Money won", List(players) { it * -1_500 }, Measure.DOLLARS), ResultLine("Fastest slap", List(players) { 420 }, Measure.MILLIS)),
        Chart("Score after each hand", rounds = 2, List(players) { Course(setOf(Seat(it)), listOf(0, it, it * 2)) }),
    )

    @Test
    fun theResultOpensTheNumbersAndTheyCloseOntoIt() {
        show(results(players = 2))

        compose.onNodeWithText("Stats").performClick()
        compose.onNodeWithText("2 hands · 1 moon · 1 h 7 min").assertExists()
        compose.onNodeWithContentDescription("Score after each hand: Ann 0, Bea 2").assertExists()
        compose.onNodeWithContentDescription("Tricks taken: Ann 3, Bea 4").assertExists()
        compose.onNodeWithContentDescription("Worst hand: Ann 20, Bea –").assertExists()
        compose.onNodeWithContentDescription("Time taken: Ann 1:04, Bea 1:04").assertExists()
        compose.onNodeWithContentDescription("Money won: Ann $0, Bea -$1,500").assertExists()
        compose.onNodeWithContentDescription("Fastest slap: Ann 0.42 s, Bea 0.42 s").assertExists()

        compose.closeOverAll()
        compose.onNodeWithText("Tricks taken").assertDoesNotExist()
        compose.onNodeWithText("Game over").assertExists()
    }

    @Test
    fun manyPlayersHaveTheirNumbersUnderWhatTheyAre() {
        show(results(players = 6), players = 6)

        compose.onNodeWithText("Stats").performClick()
        compose.onNodeWithContentDescription("Tricks taken: Ann 3, Bea 4, Cy 5, Dee 6, Eli 7, Fay 8").assertExists()
    }

    @Test
    fun aGameWithoutAnyHasNoButtonForThem() {
        show(results = null)

        compose.onNodeWithText("Game over").assertExists()
        compose.onAllNodesWithText("Stats").assertCountEquals(0)
    }

    @Test
    fun theMarksBesideAChartAreRoundNumbersWithinIt() {
        assertEquals(listOf(0, 50, 100), marksOf(0, 101))
        assertEquals(listOf(0, 10, 20), marksOf(-3, 29))
        assertEquals(listOf(0, 1), marksOf(0, 1))
        assertEquals(listOf(-400, -200, 0, 200), marksOf(-500, 300))
    }
}
