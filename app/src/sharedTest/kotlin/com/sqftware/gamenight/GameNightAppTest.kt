package com.sqftware.gamenight

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.SavedFavorites
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.TestStore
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
        compose.dealHere()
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
        compose.dealHere()
        compose.onNodeWithContentDescription("How to play").performClick()
        compose.onNode(hasText("Cards face down in a war") and hasText("1")).assertExists()
        tap("Close")
        compose.back()
        tap("Leave")
        tap("War")
        stake(1).assertIsSelected()

        // Only looked at, and so not what the table plays by
        stake(2).performClick()
        compose.back()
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
    fun aFavoriteGameIsListedFirstEvenTheNextTimeTheAppRunsUntilItIsNoLongerOne() {
        val games = listOf("Blackjack", "Hearts", "War")
        val favorites = SavedFavorites(TestStore())
        fun star(game: String) = compose.onNodeWithContentDescription("Favorite $game").performScrollTo().performClick()
        fun assertListed(vararg names: String) = assertEquals(names.toList(), games.sortedBy { compose.onNodeWithText(it).getUnclippedBoundsInRoot().top })
        show(phone("Ann", favorites = favorites))
        assertListed("Blackjack", "Hearts", "War")

        star("War")
        assertListed("War", "Blackjack", "Hearts")
        star("Hearts")
        assertListed("Hearts", "War", "Blackjack")

        show(phone("Ann", favorites = favorites))
        assertListed("Hearts", "War", "Blackjack")
        shoot("home-favorites")

        star("War")
        assertListed("Hearts", "Blackjack", "War")
    }

    @Test
    fun aPlayerWhoHasPlayedWithNobodyHasNoStatsYet() {
        show(phone("Ann"))

        tap("Your stats")
        compose.onNodeWithText("Play at a table with friends, and how you did shows up here.").assertExists()
        shoot("stats-empty")

        compose.back()
        compose.onNodeWithText("Host a game").assertExists()
    }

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
        compose.back()
        compose.onNodeWithText("Host a game").assertExists()
    }

    @Test
    fun aMoveJustOfferedCannotBeMadeUntilItHasBeenOnScreenAMoment() {
        val collect = compose.onNodeWithText("Collect")
        dealWar()
        deck(0).assertHasNoClickAction()

        compose.settle()
        deck(0).performClick()

        // The other seat was already offered its deck, and one seat's card does not take that away
        deck(1).assertHasClickAction()
        deck(1).performClick()

        // Both cards are turned, so there is something new: the winner's to collect, and then the next battle
        collect.assertIsNotEnabled()
        compose.settle()
        collect.assertIsEnabled().performClick()
        collect.assertDoesNotExist()
        deck(0).assertHasNoClickAction()
        deck(1).assertHasNoClickAction()

        compose.settle()
        deck(0).assertHasClickAction()
        deck(1).assertHasClickAction()
    }

    @Test
    fun cardsThatHaveBeenWonAreCollectedByTouchingAnyOfThem() {
        dealWar()
        seats(2).forEach { compose.turnACard(it) }
        compose.settle()

        compose.touchPile(War.faceUp(Seat(1)))

        compose.onNodeWithText("Collect").assertDoesNotExist()
        compose.onAllNodesWithContentDescription("Won, 2 cards", substring = true).assertCountEquals(1)
    }

    @Test
    fun backDuringAGameAsksBeforeLeavingIt() {
        dealWar()

        compose.back()
        tap("Keep playing")
        assertJustDealt()

        compose.back()
        tap("Leave")
        compose.onNodeWithText("Host a game").assertExists()
    }

    private fun reopen() = compose.activityRule.scenario.run {
        moveToState(Lifecycle.State.CREATED)
        moveToState(Lifecycle.State.RESUMED)
    }

    @Test
    fun anUpdateIsOfferedWhenTheAppOpensAndOnceItHasBeenPutOffNotAgain() {
        show(phone("Ann"))
        compose.onNodeWithText("Update available").assertDoesNotExist()

        updates.available = true
        reopen()
        awaitText("Update available")
        shoot("home-update")

        tap("Not now")
        reopen()
        compose.onNodeWithText("Update available").assertDoesNotExist()
        assertEquals(0, updates.opened)
    }

    @Test
    fun anUpdateFoundDuringAGameWaitsUntilThePlayerIsHomeAndTakesThemToIt() {
        dealWar()
        updates.available = true
        reopen()
        compose.onNodeWithText("Update available").assertDoesNotExist()

        compose.back()
        tap("Leave")
        awaitText("Update available")
        tap("Update")

        assertEquals(1, updates.opened)
        compose.onNodeWithText("Update available").assertDoesNotExist()
    }
}
