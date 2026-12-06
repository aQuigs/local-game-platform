package com.sqftware.gamenight

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import com.sqftware.gamenight.ui.table.pileTag
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The whole app with its real games, played by touch as two people sharing the phone would. */
@RunWith(AndroidJUnit4::class)
class GameNightAppTest {
    @get:Rule
    val compose = createComposeRule()

    /** A deal of two-player War that goes to war and still ends in 44 cards turned. */
    private val shortGame = 700L

    private fun open(seed: Long = shortGame) {
        val model = GameNightModel(seeds = { seed })

        compose.setContent { GameNightTheme { GameNightApp(model) } }
    }

    private var sawAWar = false

    private fun dealWar() {
        compose.onNodeWithText("War").performClick()
        compose.onNodeWithText("Deal").performClick()
    }

    /** Lets the moment pass that the table holds a new offer for before it can be touched. */
    private fun settle() = compose.mainClock.advanceTimeBy(1_000)

    private fun shows(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun deck(seat: Int) = compose.onNodeWithTag(pileTag(War.deck(Seat(seat))))

    /** Touches every deck the table offers, and says whether there was one. */
    private fun turnCards(): Boolean {
        settle()
        val offered = seats(2).map { hasTestTag(pileTag(War.deck(it))) and hasClickAction() }.filter { compose.onAllNodes(it).fetchSemanticsNodes().isNotEmpty() }
        offered.forEach { compose.onNode(it).performClick() }

        return offered.isNotEmpty()
    }

    private fun playToTheEnd() {
        var rounds = 0
        while (!shows("Game over")) {
            assertTrue("nothing to touch, yet the game is not over", turnCards())
            assertTrue("still playing after ${++rounds} rounds of a game known to be short", rounds < 100)
            sawAWar = sawAWar || shows("War!")
        }
    }

    @Test
    fun aGameOfWarIsPlayedFromTheListOfGamesToItsResultAndDealtAgain() {
        open()
        dealWar()
        compose.onAllNodesWithContentDescription("Deck, 26 cards", substring = true).assertCountEquals(2)

        playToTheEnd()

        assertTrue("this deal goes to war, and the table should have said so", sawAWar)
        compose.onNodeWithText("1st", substring = true).assertExists()
        compose.onNodeWithText("2nd", substring = true).assertExists()

        compose.onNodeWithText("Play again").performClick()

        compose.onNodeWithText("Game over").assertDoesNotExist()
        compose.onAllNodesWithContentDescription("Deck, 26 cards", substring = true).assertCountEquals(2)
    }

    @Test
    fun aPileJustOfferedCannotBeTouchedUntilItHasBeenOnScreenAMoment() {
        open()
        dealWar()
        deck(0).assertHasNoClickAction()

        settle()
        deck(0).performClick()

        // The other seat was already offered its deck, and one seat's card does not take that away
        deck(1).assertHasClickAction()
        deck(1).performClick()

        // Both cards are turned, so each deck now starts something new: the next battle, or a war
        deck(0).assertHasNoClickAction()
        deck(1).assertHasNoClickAction()

        settle()
        deck(0).assertHasClickAction()
        deck(1).assertHasClickAction()
    }

    @Test
    fun backDuringAGameAsksBeforeLeavingIt() {
        open()
        dealWar()

        Espresso.pressBack()
        compose.onNodeWithText("Keep playing").performClick()
        compose.onAllNodesWithContentDescription("Deck, 26 cards", substring = true).assertCountEquals(2)

        Espresso.pressBack()
        compose.onNodeWithText("Leave").performClick()
        compose.onNodeWithText("Pick a game").assertExists()
    }

    @Test
    fun backFromAFinishedGameReturnsToTheListOfGamesWithoutAsking() {
        open()
        dealWar()
        playToTheEnd()

        Espresso.pressBack()

        compose.onNodeWithText("Pick a game").assertExists()
    }

    @Test
    fun backFromSetupReturnsToTheListOfGames() {
        open()
        compose.onNodeWithText("War").performClick()

        Espresso.pressBack()

        compose.onNodeWithText("Pick a game").assertExists()
    }
}
