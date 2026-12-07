package com.sqftware.gamenight

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import com.sqftware.gamenight.ui.lobby.playerTag
import com.sqftware.gamenight.ui.table.pileTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The whole app with its real games on one phone, played by touch as two people sharing it would. */
@RunWith(AndroidJUnit4::class)
class GameNightAppTest : PhonesNearby() {
    private fun dealWar() {
        show(phone("Ann"))
        tap("War")
        tap("Deal")
    }

    @Test
    fun aPlayerWithNoNameIsAskedForOneOnTheWayToWhatTheyTappedAndTheirTableGoesByIt() {
        show(phone("Pixel 8", isNameChosen = false))
        shoot("home-before-a-name")

        tap("War")
        compose.onNodeWithText("What should friends call you?").assertExists()
        shoot("home-asks-name", KEYBOARD)
        compose.nameField().performTextInput("Ann")
        tap("Save")
        compose.onNodeWithText("House rules").assertExists()
        shoot("setup")

        // By touch, since a key pressed while the keyboard is closing only closes it
        tap("Back")
        compose.onNodeWithText("Playing as Ann").assertExists()
        shoot("home")
        tap("Change")
        shoot("home-name", KEYBOARD)
        tap("Cancel")
        compose.awaitNoKeyboard()

        hostByTouch()
        compose.onNodeWithTag(playerTag(Seat(0))).assertTextContains("Ann")
        assertEquals("Ann", theTable().sign?.host)
    }

    @Test
    fun aPlayerWhoGivesNoNameGoesOnByThePhonesAndIsNotAskedAgain() {
        show(phone("Pixel 8", isNameChosen = false))

        tap("Join a table nearby")
        tap("Skip")
        compose.onNodeWithText("Join a table").assertExists()

        tap("Back")
        compose.onNodeWithText("Playing as Pixel 8").assertExists()
        tap("War")
        compose.onNodeWithText("House rules").assertExists()
    }

    @Test
    fun aGameIsPlayedByTheRulesChosenForItAndSetUpWithThemTheNextTime() {
        fun stake(cards: Int) = compose.onNodeWithTag("war.stake:$cards")
        show(phone("Ann"))

        tap("War")
        stake(1).performClick()
        tap("Deal")
        compose.onNodeWithContentDescription("How to play").performClick()
        compose.onNode(hasText("Cards face down in a war") and hasText("1")).assertExists()
        tap("Close")
        Espresso.pressBack()
        tap("Leave")
        tap("War")
        stake(1).assertIsSelected()

        // Only looked at, and so not what the table plays by
        stake(2).performClick()
        Espresso.pressBack()
        tap("War")
        stake(1).assertIsSelected()

        stake(2).performClick()
        tap("Open a table")
        awaitText("Your table")
        tap("Close table")
        tap("War")
        stake(2).assertIsSelected()
    }

    @Test
    fun aPlayerWhoHasPlayedWithNobodyHasNoStatsYet() {
        show(phone("Ann"))

        tap("Your stats")
        compose.onNodeWithText("Play at a table with friends, and how you did shows up here.").assertExists()
        shoot("stats-empty")

        Espresso.pressBack()
        compose.onNodeWithText("Host a game").assertExists()
    }

    /** Lets the moment pass that the table holds a new offer for before it can be touched. */
    private fun settle() = compose.mainClock.advanceTimeBy(1_000)

    private fun deck(seat: Int) = compose.onNodeWithTag(pileTag(War.deck(Seat(seat))))

    private fun assertJustDealt() = compose.onAllNodesWithContentDescription("Deck, 26 cards", substring = true).assertCountEquals(2)

    @Test
    fun aGameOfWarIsPlayedToItsResultAndDealtAgainAndLeftWithoutAskingOnceItIsOver() {
        var sawAWar = false
        fun playOut() = compose.playUntil {
            seats(2).map { compose.turnACard(it) }.any { it }.also { sawAWar = sawAWar || compose.shows("War!") }
        }
        dealWar()
        assertJustDealt()

        playOut()
        assertTrue("this deal goes to war, and the table should have said so", sawAWar)
        compose.onNodeWithText("1st", substring = true).assertExists()
        compose.onNodeWithText("2nd", substring = true).assertExists()

        tap("Play again")
        compose.onNodeWithText("Game over").assertDoesNotExist()
        assertJustDealt()

        playOut()
        Espresso.pressBack()
        compose.onNodeWithText("Host a game").assertExists()
    }

    @Test
    fun aPileJustOfferedCannotBeTouchedUntilItHasBeenOnScreenAMoment() {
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
        dealWar()

        Espresso.pressBack()
        tap("Keep playing")
        assertJustDealt()

        Espresso.pressBack()
        tap("Leave")
        compose.onNodeWithText("Host a game").assertExists()
    }
}
