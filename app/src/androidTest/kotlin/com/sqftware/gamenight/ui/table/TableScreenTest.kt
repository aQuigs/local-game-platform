package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.inDialog
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.stillTable
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What a table lets its player do about the game itself, which depends on whose game it is to run. */
@RunWith(AndroidJUnit4::class)
class TableScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val players = listOf(Player(ann, "Ann"), Player(bea, "Bea"))
    private val done = mutableListOf<String>()

    private val onePhone = Role.OnePhone(onPlayAgain = { done += "again" }, onLeave = { done += "leave" })
    private val host = Role.Host(onPlayAgain = { done += "again" }, onLobby = { done += "lobby" }, onLeave = { done += "leave" })
    private val guest = Role.Guest("Ann", onLeave = { done += "leave" })

    private fun show(role: Role, over: Boolean, ending: Outcome = Outcome(listOf(setOf(bea), setOf(ann)))) {
        val link = stillTable(if (role is Role.Guest) bea else ann, players.map { it.seat }, ending.takeIf { over })

        compose.setContent {
            GameNightTheme {
                TableScreen(players, listOf(link), role)
            }
        }
    }

    @Test
    fun aFinishedGameSaysWhoPlacedWhere() {
        show(onePhone, over = true)

        compose.onNodeWithText("1st Bea").assertExists()
        compose.onNodeWithText("2nd Ann").assertExists()
    }

    @Test
    fun aPlaceTheAppHasNoWordForIsGivenAsItsNumber() {
        val ninePlaces = List(7) { emptySet<Seat>() } + listOf(setOf(bea), setOf(ann))

        show(onePhone, over = true, ending = Outcome(ninePlaces))

        compose.onNodeWithText("8th Bea").assertExists()
        compose.onNodeWithText("9 Ann").assertExists()
    }

    @Test
    fun aFullTablesResultCanBeReadToItsEndOnAPhoneHeldSideways() {
        val four = List(4) { Player(Seat(it), "Player ${it + 1}") }
        val link = stillTable(bea, four.map { it.seat }, Outcome(four.map { setOf(it.seat) }))

        compose.setContent {
            GameNightTheme {
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(640.dp, 280.dp))) {
                    TableScreen(four, listOf(link), guest)
                }
            }
        }

        compose.onNodeWithText("Leave").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun onOnePhoneAFinishedGameIsDealtAgainOrLeft() {
        show(onePhone, over = true)

        compose.onNodeWithText("Play again").performClick()
        compose.onNodeWithText("Done").performClick()

        assertEquals(listOf("again", "leave"), done)
    }

    @Test
    fun aHostDealsAgainOrGoesBackToTheLobby() {
        show(host, over = true)

        compose.onNodeWithText("Play again").performClick()
        compose.onNodeWithText("Back to the lobby").performClick()

        assertEquals(listOf("again", "lobby"), done)
    }

    @Test
    fun backFromAHostsFinishedGameKeepsTheTableAndGoesToItsLobby() {
        show(host, over = true)

        Espresso.pressBack()

        assertEquals(listOf("lobby"), done)
    }

    @Test
    fun aHostLeavingAGameUnderWayCanEndItAndKeepTheTableOrCloseTheTable() {
        show(host, over = false)

        Espresso.pressBack()
        compose.onNodeWithText("End this game?").assertExists()
        compose.onNodeWithText("Going back to the lobby ends this game for everyone and keeps the table. Closing the table sends everyone home.").assertExists()
        compose.onNodeWithText("Keep playing").performClick()
        assertEquals(emptyList<String>(), done)

        Espresso.pressBack()
        compose.onNodeWithText("Back to the lobby").performClick()
        compose.onNodeWithText("End this game?").assertDoesNotExist()
        assertEquals(listOf("lobby"), done)

        Espresso.pressBack()
        compose.onNodeWithText("Close table").performClick()
        assertEquals(listOf("lobby", "leave"), done)
    }

    @Test
    fun aGuestCannotDealAndWaitsForTheHost() {
        show(guest, over = true)

        compose.onNodeWithText("Waiting for Ann to deal").assertExists()
        compose.onNodeWithText("Play again").assertDoesNotExist()
        compose.onNodeWithText("Back to the lobby").assertDoesNotExist()
    }

    @Test
    fun aGuestLeavingAGameUnderWayIsToldItsSeatIsKeptAndHowToComeBack() {
        show(guest, over = false)

        Espresso.pressBack()
        compose.onNodeWithText("Leave Ann's table?").assertExists()
        compose.onNodeWithText("Your seat is kept until this game ends. To come back, join this table again.").assertExists()
        compose.onNodeWithText("Keep playing").performClick()
        assertEquals(emptyList<String>(), done)

        Espresso.pressBack()
        compose.onNodeWithText("Leave").performClick()

        assertEquals(listOf("leave"), done)
    }

    @Test
    fun aGuestLeavingAFinishedGameIsAskedButLosesNoGame() {
        show(guest, over = true)

        compose.onNodeWithText("Leave").performClick()
        compose.onNodeWithText("Leave Ann's table?").assertExists()
        compose.onNodeWithText("Your seat is kept", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Stay").performClick()
        assertEquals(emptyList<String>(), done)

        Espresso.pressBack()
        compose.inDialog("Leave").performClick()

        assertEquals(listOf("leave"), done)
    }
}
