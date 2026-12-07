package com.sqftware.gamenight.ui.lobby

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.inDialog
import com.sqftware.gamenight.lobby
import com.sqftware.gamenight.platform.Guide
import com.sqftware.gamenight.platform.HouseRule
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.Standing
import com.sqftware.gamenight.platform.Tally
import com.sqftware.gamenight.shoot
import com.sqftware.gamenight.show
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LobbyScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var dealt = 0
    private var left = 0
    private var cleared = 0

    private val tonight = listOf(Standing("Bea", Tally(played = 3, won = 2)), Standing("Ann", Tally(played = 3, won = 1, lost = 2)))

    private val guide = Guide(listOf("Turn a card."), listOf(HouseRule.Switch("Jokers", on = true), HouseRule.Pick("Rounds", "All")))

    private fun host(vararg players: String, typed: List<String> = emptyList(), pages: List<String> = emptyList(), reachable: Boolean = true, standings: List<Standing> = emptyList()) =
        compose.show {
            HostLobby(lobby(*players, guide = guide, standings = standings), takes = 2..4, reachable, typed, pages, onDeal = { dealt++ }, onClear = { cleared++ }, onClose = { left++ })
        }

    private fun guest(vararg players: String, seat: Int = 1, guide: Guide = this.guide, returning: Boolean = false) =
        compose.show { GuestLobby(lobby(*players, seat = seat, guide = guide), returning, onLeave = { left++ }) }

    @Test
    fun aHostAloneIsToldHowOthersJoinAndHowManyTheGameNeeds() {
        host("Ann")

        compose.onNodeWithText("Your table").assertExists()
        compose.onNodeWithText("Join a table nearby", substring = true).assertExists()
        compose.onNodeWithText("War needs at least 2 players.").assertExists()
        compose.onNodeWithText("War takes 2 to 4 players.").assertDoesNotExist()
        compose.onNodeWithText("They can enter", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Deal").assertIsNotEnabled()
    }

    @Test
    fun aHostIsToldEverythingAFriendCanTypeWhosePhoneDoesNotFindTheTable() {
        host("Ann", typed = listOf("192.168.1.23", "10.0.0.5:4000"))

        compose.onNodeWithText("Not on a friend's list? They can enter 192.168.1.23 or 10.0.0.5:4000").assertExists()
    }

    @Test
    fun aHostIsToldWhatAFriendWithoutTheAppOpensAndCanShowItAsACode() {
        host("Ann", pages = listOf("http://192.168.1.23:29452", "http://10.0.0.5:29452"))

        compose.onNodeWithText("No app? Open http://192.168.1.23:29452 or http://10.0.0.5:29452 in a browser").assertExists()
        compose.onNodeWithText("Show code").performClick()
        compose.onNodeWithContentDescription("QR code for http://192.168.1.23:29452").assertIsDisplayed().assertWidthIsAtLeast(200.dp).assertHeightIsAtLeast(200.dp)
        compose.shoot("host-lobby-code")

        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithContentDescription("QR code", substring = true).assertDoesNotExist()
    }

    @Test
    fun aHostWithNoPageToOpenHasNoCodeToShow() {
        host("Ann", typed = listOf("192.168.1.23"))

        compose.onNodeWithText("Show code").assertDoesNotExist()
    }

    @Test
    fun aHostWithEnoughPlayersCanDealAndIsToldHowManyMoreTheGameTakes() {
        host("Ann", "Bea")

        compose.onNodeWithText("War needs at least 2 players.").assertDoesNotExist()
        compose.onNodeWithText("War takes 2 to 4 players.").assertExists()
        compose.onNodeWithText("Join a table nearby", substring = true).assertExists()
        compose.onNodeWithText("Deal").assertIsEnabled().performClick()

        assertEquals(1, dealt)
    }

    @Test
    fun aHostWhoseTableIsFullIsToldSoInsteadOfHowOthersJoin() {
        host("Ann", "Bea", "Cy", "Dee", typed = listOf("192.168.1.23"))

        compose.onNodeWithText("The table is full.").assertExists()
        compose.onNodeWithText("Join a table nearby", substring = true).assertDoesNotExist()
        compose.onNodeWithText("They can enter", substring = true).assertDoesNotExist()
        compose.onNodeWithText("War takes 2 to 4 players.").assertDoesNotExist()
        compose.onNodeWithText("Deal").assertIsEnabled()
    }

    @Test
    fun aHostOnNoNetworkIsToldNobodyCanJoinInsteadOfHow() {
        host("Ann", "Bea", typed = listOf("192.168.1.23"), reachable = false)

        compose.onNodeWithText("This phone is not on Wi-Fi, so nobody can join. Connect it to Wi-Fi or turn on its hotspot.").assertExists()
        compose.onNodeWithText("Join a table nearby", substring = true).assertDoesNotExist()
        compose.onNodeWithText("They can enter", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Deal").assertIsEnabled()
    }

    @Test
    fun aHostOnANetworkIsNotToldOtherwise() {
        host("Ann")

        compose.onNodeWithText("not on Wi-Fi", substring = true).assertDoesNotExist()
    }

    @Test
    fun everyoneIsListedInSeatOrderWithThePlayerOnThisPhoneMarked() {
        guest("Ann", "Bea", "Cy", seat = 2)

        compose.onNodeWithTag(playerTag(Seat(0))).assertTextEquals("Ann")
        compose.onNodeWithTag(playerTag(Seat(1))).assertTextEquals("Bea")
        compose.onNodeWithTag(playerTag(Seat(2))).assertTextContains("Cy").assertTextContains("You")
    }

    @Test
    fun aGuestWaitsForTheHostAndCannotDeal() {
        guest("Ann", "Bea")

        compose.onNodeWithText("Ann's table").assertExists()
        compose.onNodeWithText("Waiting for Ann to deal").assertExists()
        compose.onNodeWithText("Deal").assertDoesNotExist()
    }

    @Test
    fun aGuestWithNoLineToItsHostIsToldItIsReconnectingAndCanLeave() {
        guest("Ann", "Bea", returning = true)

        compose.onNodeWithText("Reconnecting…").assertExists()
        compose.onNodeWithText("Waiting for Ann to deal").assertDoesNotExist()
        compose.onNodeWithText("Leave").performClick()
        compose.inDialog("Leave").performClick()

        assertEquals(1, left)
    }

    @Test
    fun aHostCanReadHowItsGameIsPlayed() {
        host("Ann")

        readsHowToPlay()
    }

    @Test
    fun aGuestCanReadHowItsHostsGameIsPlayed() {
        guest("Ann", "Bea")

        readsHowToPlay()
    }

    private fun readsHowToPlay() {
        compose.onNodeWithText("How to play").performClick()
        compose.onNodeWithText("Turn a card.").assertExists()
        compose.onNodeWithText("House rules at this table").assertExists()
        compose.onNode(hasText("Jokers") and hasText("On")).assertExists()
        compose.onNode(hasText("Rounds") and hasText("All")).assertExists()

        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithText("Turn a card.").assertDoesNotExist()
        assertEquals(0, left)
    }

    @Test
    fun aHostWhoseAppDoesNotSayHowToPlayLeavesNothingToRead() {
        guest("Ann", "Bea", guide = Guide())

        compose.onNodeWithText("How to play").assertDoesNotExist()
    }

    @Test
    fun aHostAloneClosesItsTableWithoutBeingAsked() {
        host("Ann")

        Espresso.pressBack()

        assertEquals(1, left)
    }

    @Test
    fun aHostWithGuestsIsAskedBeforeItsTableCloses() {
        host("Ann", "Bea")

        Espresso.pressBack()
        compose.onNodeWithText("Close this table?").assertExists()
        compose.onNodeWithText("Stay").performClick()
        assertEquals(0, left)

        compose.onNodeWithText("Close table").performClick()
        compose.onNodeWithText("Closing it sends everyone home.").assertExists()
        compose.inDialog("Close table").performClick()

        assertEquals(1, left)
    }

    @Test
    fun aGuestIsAskedBeforeLeaving() {
        guest("Ann", "Bea")

        Espresso.pressBack()
        compose.onNodeWithText("Leave Ann's table?").assertExists()
        compose.onNodeWithText("Stay").performClick()
        compose.onNodeWithText("Leave Ann's table?").assertDoesNotExist()
        assertEquals(0, left)

        compose.onNodeWithText("Leave").performClick()
        compose.inDialog("Leave").performClick()

        assertEquals(1, left)
    }

    @Test
    fun howTheNightStandsIsShownOnceAGameHasBeenPlayed() {
        var standings by mutableStateOf(emptyList<Standing>())
        compose.show { GuestLobby(lobby("Ann", "Bea", seat = 1, standings = standings), returning = false, onLeave = {}) }
        compose.onNodeWithText("Tonight").assertDoesNotExist()

        standings = tonight

        compose.onNodeWithText("Tonight").assertExists()
        compose.onNodeWithContentDescription("Bea: 3 played, 2 won, 0 lost").assertExists()
        compose.onNodeWithContentDescription("Ann: 3 played, 1 won, 2 lost").assertExists()
        // Which is for the host to do
        compose.onNodeWithText("Clear").assertDoesNotExist()
    }

    @Test
    fun aHostClearsHowTheNightStands() {
        host("Ann", "Bea", standings = tonight)

        compose.onNodeWithText("Clear").performScrollTo().performClick()

        assertEquals(1, cleared)
    }
}
