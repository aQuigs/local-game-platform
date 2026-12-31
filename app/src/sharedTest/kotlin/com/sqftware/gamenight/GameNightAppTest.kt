package com.sqftware.gamenight

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.SavedFavorites
import com.sqftware.gamenight.platform.TestJournals
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.ui.lobby.playerTag
import com.sqftware.gamenight.ui.table.pileTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        shoot("home")
        tap("Settings")
        compose.onNodeWithText("Ann").assertExists()
        tap("Change")
        shoot("settings-rename", KEYBOARD)
        tap("Cancel")
        compose.awaitNoKeyboard()
        tap("Back")

        hostByTouch()
        compose.onNodeWithTag(playerTag(Seat(0))).assertTextContains("Ann")
        assertEquals("Ann", theTable().sign?.host)
    }

    @Test
    fun aPlayerWhoGivesNoNameGoesOnByThePhonesAndIsNotAskedAgain() {
        show(phone("Pixel 8", isNameChosen = false))

        tap("Join a table")
        tap("Skip")
        compose.onNodeWithText("Scan the host's code").assertExists()

        tap("Back")
        tap("Settings")
        compose.onNodeWithText("Pixel 8").assertExists()
        tap("Back")
        tap("War")
        compose.onNodeWithText("House rules").assertExists()
    }

    @Test
    fun aGameIsPlayedByTheRulesChosenForItAndSetUpWithThemTheNextTime() {
        val stake = War.stakeOption.key
        fun staked() = compose.onNodeWithTag(stake)
        show(phone("Ann"))

        tap("War")
        compose.choose(stake, 1)
        compose.dealHere()
        compose.tap("How to play")
        compose.onNode(hasText("Cards face down in a war") and hasText("1")).assertExists()
        compose.closeOverAll()
        compose.back()
        tap("End game")
        tap("War")
        staked().assertTextEquals("1")

        // Only looked at, and so not what the table plays by
        compose.choose(stake, 2)
        compose.back()
        tap("War")
        staked().assertTextEquals("1")

        compose.choose(stake, 2)
        tap("Host a game")
        awaitText("Change game")
        tap("Back")
        tap("War")
        staked().assertTextEquals("2")
    }

    @Test
    fun soundIsSwitchedInTheMiddleOfAGameWhichGoesOn() {
        dealWar()
        compose.turnACard(Seat(0))
        assertTrue("sounds stand by", given.isStandingBy)

        compose.onNodeWithContentDescription("Menu").performClick()
        shoot("table-menu")
        compose.onNodeWithText("Settings").performClick()
        shoot("table-sound")
        compose.onNodeWithTag("sound").performClick().assertIsOff()
        compose.waitForIdle()
        assertFalse("sounds stand by once off", given.isStandingBy)

        compose.onNodeWithTag("sound").performClick().assertIsOn()
        compose.waitForIdle()
        assertTrue("sounds stand by once on again", given.isStandingBy)

        tap("Back")
        compose.onNodeWithTag("sound").assertDoesNotExist()
        compose.turnACard(Seat(1))
    }

    @Test
    fun theGamesOfAMediumAreUnderItsTabWhichIsStillOpenAfterALookAtOne() {
        show(phone("Ann"))
        compose.onNodeWithText("Yahtzee").assertDoesNotExist()

        tap("Dice")
        shoot("home-dice")
        tap("Yahtzee")
        compose.back()

        compose.onNodeWithText("Yahtzee").assertExists()
        compose.onNodeWithText("War").assertDoesNotExist()
    }

    @Test
    fun aFavoriteGameIsOnATabOfItsOwnEvenTheNextTimeTheAppRunsUntilItIsNoLongerOne() {
        val favorites = SavedFavorites(TestStore())
        fun star(game: String) = compose.onNodeWithContentDescription("Favorite $game").scrollIntoView().performClick()
        show(phone("Ann", favorites = favorites))

        star("War")
        star("Hearts")
        show(phone("Ann", favorites = favorites))
        tap("Favorites")
        compose.onNodeWithText("Hearts").assertExists()
        compose.onNodeWithText("War").assertExists()
        compose.onNodeWithText("Cribbage").assertDoesNotExist()
        shoot("home-favorites")

        star("War")
        star("Hearts")
        compose.onNodeWithText("Favorites").assertDoesNotExist()
    }

    @Test
    fun aGameLeftOutOfTheDrawStaysOutTheNextTimeTheAppRuns() {
        val favorites = SavedFavorites(TestStore())
        fun war() = compose.onNode(hasText("War") and isToggleable())
        show(phone("Ann", favorites = favorites))

        tap("Surprise me")
        war().assertIsOn().scrollIntoView().performClick()
        show(phone("Ann", favorites = favorites))

        tap("Surprise me")
        war().assertIsOff()
    }

    @Test
    fun aPlayerWhoHasPlayedWithNobodyHasNoStatsYet() {
        show(phone("Ann"))

        tap("Your stats")
        compose.onNodeWithText("Play at a table with friends, and how you did shows up here.").assertExists()
        shoot("stats-empty")

        compose.back()
        compose.onNodeWithContentDescription("Your stats").assertExists()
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

        // It counts for nobody, as whose phone it is does not say who they were
        tap("Your stats")
        compose.onNodeWithText("Play at a table with friends, and how you did shows up here.").assertExists()
        tap("Past games")
        await("both games") { compose.onAllNodes(hasText("War") and hasText("1st")).fetchSemanticsNodes().size == 2 }
        shoot("history-one-phone")
    }

    @Test
    fun inWarEveryMoveCanBeMadeAsSoonAsItIsOffered() {
        dealWar()

        repeat(2) {
            deck(0).performClick()
            deck(1).performClick()
            compose.onNodeWithText("Collect").performClick()
            compose.onNodeWithText("Collect").assertDoesNotExist()
        }

        compose.onAllNodesWithContentDescription("Deck, 24 cards", substring = true).assertCountEquals(2)
    }

    @Test
    fun cardsThatHaveBeenWonAreCollectedByTouchingAnyOfThem() {
        dealWar()
        seats(2).forEach { compose.turnACard(it) }
        compose.settle()

        compose.touchPile(War.played(Seat(1)))

        compose.onNodeWithText("Collect").assertDoesNotExist()
        compose.onAllNodesWithContentDescription("Won, 2 cards", substring = true).assertCountEquals(1)
    }

    @Test
    fun gamesPausedOnOnePhoneAreResumedWhereTheyWereUntilEnded() {
        dealWar()
        compose.turnACard(Seat(0))
        compose.onAllNodesWithContentDescription("Deck, 25 cards", substring = true).assertCountEquals(1)
        compose.openAtTable("Pause or end game")
        tap("Pause game")

        tap("War")
        compose.dealHere()
        assertJustDealt()
        compose.back()
        tap("Pause game")
        awaitDescribed("All 2 paused games")
        shoot("home-paused")
        tap("All 2")
        shoot("paused-games")
        compose.onAllNodes(hasText("War") and hasAnyAncestor(isDialog()))[1].performClick()

        await("the first game") { compose.shows(hasContentDescription("Deck, 25 cards", substring = true)) }
        compose.back()
        tap("End game")
        awaitText("Resume War")
        compose.onNodeWithContentDescription("Delete War").performClick()
        shoot("paused-delete")
        compose.inDialog("Delete").performClick()
        compose.onNodeWithText("Resume War").assertDoesNotExist()
    }

    @Test
    fun aPlayerChoosesWhetherToKeepAGameThatCannotGoOn() {
        val journals = TestJournals()
        show(phone("Ann", journals = journals))
        tap("War")
        compose.dealHere()
        compose.turnACard(Seat(0))
        compose.back()
        tap("Pause game")
        // As after an update with which the same moves lead elsewhere
        journals.lines.values.single().run { this[lastIndex] = last().replace(Regex("\"state\":-?\\d+"), "\"state\":0") }

        tap("Resume War")
        awaitText("This game can't be resumed")
        shoot("paused-lost")
        tap("Keep it")

        tap("Resume War")
        awaitText("This game can't be resumed")
        compose.inDialog("Delete").performClick()
        compose.onNodeWithText("Resume War").assertDoesNotExist()
    }

    @Test
    fun backDuringAGameAsksBeforeLeavingIt() {
        dealWar()

        compose.back()
        tap("Keep playing")
        assertJustDealt()

        compose.back()
        tap("End game")
        compose.onNodeWithContentDescription("Your stats").assertExists()
    }

    @Test
    fun aRestartedGameIsDealtAnewAndNotKept() {
        dealWar()
        compose.turnACard(Seat(0))

        compose.back()
        tap("Restart game")
        assertJustDealt()

        compose.back()
        tap("End game")
        compose.onNodeWithText("Resume War").assertDoesNotExist()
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
        tap("End game")
        awaitText("Update available")
        tap("Update")

        assertEquals(1, updates.opened)
        compose.onNodeWithText("Update available").assertDoesNotExist()
    }
}
