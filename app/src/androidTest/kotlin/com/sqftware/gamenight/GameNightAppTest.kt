package com.sqftware.gamenight

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.HouseRules
import com.sqftware.gamenight.platform.SavedPlayerName
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.TestNeighborhood
import com.sqftware.gamenight.platform.TestPresence
import com.sqftware.gamenight.platform.TestStore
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

    private fun open(name: SavedPlayerName = playerName("Ann")) {
        val model = GameNightModel(TestNeighborhood(), name, HouseRules(TestStore()), TestPresence(), seeds = { SHORT_GAME })

        compose.setContent { GameNightTheme { GameNightApp(model, TestAccess()) } }
    }

    private var sawAWar = false

    private fun dealWar() {
        compose.onNodeWithText("War").performClick()
        compose.onNodeWithText("Deal").performClick()
    }

    @Test
    fun onlyAGameThatShowsEverySeatTheSameCanShareThePhone() {
        open()

        compose.onNodeWithText("War").performClick()
        compose.onNodeWithText("Deal").assertExists()
        Espresso.pressBack()

        // Shithead deals each seat a hand, which a screen everyone looks at could not keep from the others
        compose.onNodeWithText("Shithead").performClick()
        compose.onNodeWithText("Open a table").assertExists()
        compose.onNodeWithText("Deal").assertDoesNotExist()
    }

    @Test
    fun aPlayerWithNoNameIsAskedForOneOnTheWayToWhatTheyTapped() {
        open(playerName("Pixel 8", isChosen = false))

        compose.onNodeWithText("War").performClick()
        compose.onNodeWithText("What should friends call you?").assertExists()
        compose.nameField().performTextInput("Ann")
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("House rules").assertExists()

        // By touch, since a key pressed while the keyboard is closing only closes it
        compose.onNodeWithText("Back").performClick()
        compose.onNodeWithText("Playing as Ann").assertExists()
        compose.onNodeWithText("War").performClick()
        compose.onNodeWithText("House rules").assertExists()
    }

    @Test
    fun aPlayerWhoGivesNoNameGoesOnByThePhonesAndIsNotAskedAgain() {
        open(playerName("Pixel 8", isChosen = false))

        compose.onNodeWithText("Join a table nearby").performClick()
        compose.onNodeWithText("Skip").performClick()
        compose.onNodeWithText("Join a table").assertExists()

        compose.onNodeWithText("Back").performClick()
        compose.onNodeWithText("Playing as Pixel 8").assertExists()
        compose.onNodeWithText("War").performClick()
        compose.onNodeWithText("House rules").assertExists()
    }

    @Test
    fun aGameIsSetUpWithTheRulesItWasLastDealtWith() {
        open()
        compose.onNodeWithText("War").performClick()
        compose.onNodeWithTag("war.stake:1").performClick()
        compose.onNodeWithText("Deal").performClick()
        Espresso.pressBack()
        compose.onNodeWithText("Leave").performClick()

        compose.onNodeWithText("War").performClick()
        compose.onNodeWithTag("war.stake:1").assertIsSelected()

        // Only looked at, and so not what the table plays by
        compose.onNodeWithTag("war.stake:2").performClick()
        Espresso.pressBack()
        compose.onNodeWithText("War").performClick()
        compose.onNodeWithTag("war.stake:1").assertIsSelected()
    }

    /** Lets the moment pass that the table holds a new offer for before it can be touched. */
    private fun settle() = compose.mainClock.advanceTimeBy(1_000)

    private fun deck(seat: Int) = compose.onNodeWithTag(pileTag(War.deck(Seat(seat))))

    /** Touches every deck the table offers, and says whether there was one. */
    private fun turnCards(): Boolean = seats(2).map { compose.turnACard(it) }.any { it }

    private fun playToTheEnd() {
        var rounds = 0
        while (!compose.shows("Game over")) {
            // With nothing to touch, the last card has been on screen long enough for the result to show
            assertTrue("nothing to touch, yet the game is not over", turnCards() || compose.shows("Game over"))
            assertTrue("still playing after ${++rounds} rounds of a game known to be short", rounds < 100)
            sawAWar = sawAWar || compose.shows("War!")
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
        compose.onNodeWithText("Host a game").assertExists()
    }

    @Test
    fun backFromAFinishedGameReturnsToTheListOfGamesWithoutAsking() {
        open()
        dealWar()
        playToTheEnd()

        Espresso.pressBack()

        compose.onNodeWithText("Host a game").assertExists()
    }

    @Test
    fun backFromSetupReturnsToTheListOfGames() {
        open()
        compose.onNodeWithText("War").performClick()

        Espresso.pressBack()

        compose.onNodeWithText("Host a game").assertExists()
    }
}
