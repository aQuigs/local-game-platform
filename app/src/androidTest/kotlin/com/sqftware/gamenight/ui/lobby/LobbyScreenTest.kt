package com.sqftware.gamenight.ui.lobby

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.inDialog
import com.sqftware.gamenight.platform.Guide
import com.sqftware.gamenight.platform.HouseRule
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.theme.GameNightTheme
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

    private val guide = Guide(listOf("Turn a card."), listOf(HouseRule.Switch("Jokers", on = true), HouseRule.Pick("Rounds", "All")))

    private fun host(vararg players: String, typed: List<String> = emptyList(), guide: Guide = this.guide, reachable: Boolean = true) = compose.setContent {
        GameNightTheme {
            HostLobby("War", guide, players.toList(), Seat(0), takes = 2..4, reachable, typed, onDeal = { dealt++ }, onClose = { left++ })
        }
    }

    private fun guest(vararg players: String, seat: Int = 1, guide: Guide = this.guide, returning: Boolean = false) = compose.setContent {
        GameNightTheme {
            GuestLobby("War", guide, players.toList(), Seat(seat), returning, onLeave = { left++ })
        }
    }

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
}
