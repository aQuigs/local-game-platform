package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.closeOverAll
import com.sqftware.gamenight.games.pig.PassThePigs
import com.sqftware.gamenight.inDialog
import com.sqftware.gamenight.platform.Guide
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.shoot
import com.sqftware.gamenight.table.Hold
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.wonBy
import com.sqftware.gamenight.tap
import com.sqftware.gamenight.ui.theme.GameNightTheme
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A table that a lost connection is holding up, its own phone's or another's, and what can be read there meanwhile. */
@RunWith(AndroidJUnit4::class)
class HeldUpTableTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()
    private val host = Role.Host(onInvite = { done += "invite" }, onPlayAgain = { done += "again" }, onPause = { done += "pause" }, onEnd = { done += "end" }, onVote = { done += "vote" }, onGoOn = { done += "go on" })

    private fun guest(returning: Boolean) = Role.Guest("Ann", returning, onLeave = { done += "leave" })

    /** A table of [players] as the first of them sees it, waiting on the seats [toAct], with the players in [away] gone. */
    private fun show(
        role: Role,
        players: Int = 3,
        toAct: Set<Int>,
        away: Set<Int> = emptySet(),
        moves: HandTable.() -> List<Move> = { emptyList() },
        outcome: Outcome? = null,
        guide: Guide = Guide(),
    ): HandTable {
        val table = HandTable(players)
        val link = WrittenLink(table.me, table.view(hand = "3C 7H 7S", notice = Notice("plays on")), table.moves(), toAct.map(::Seat).toSet(), outcome)

        compose.setContent {
            GameNightTheme {
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 760.dp))) {
                    TableScreen(table.players.map { it.copy(away = it.seat.index in away) }, listOf(link), role, "War", guide)
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_000)

        return table
    }

    @Test
    fun aSeatThatIsOnlySlowIsWaitedOn() {
        show(host, toAct = setOf(1), away = setOf(2))

        compose.onNodeWithText("Waiting on Bea").assertExists()
        compose.onNodeWithText("is offline", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Pause or end game").assertDoesNotExist()
    }

    @Test
    fun aSeatThatLostItsConnectionIsSaidToHaveAndMarkedAndTheGameStillSaysWhatItSaid() {
        show(guest(returning = false), toAct = setOf(1), away = setOf(1))

        compose.onNodeWithText("Bea is offline").assertExists()
        compose.onNodeWithContentDescription("Bea is offline").assertExists()
        compose.onNodeWithText("Offline").assertIsDisplayed()
        compose.onNodeWithText("Waiting on", substring = true).assertDoesNotExist()
        compose.onNodeWithText("plays on").assertExists()
        compose.onNodeWithText("Pause or end game").assertDoesNotExist()
    }

    @Test
    fun severalSeatsThatLostTheirConnectionsAreNamedTogether() {
        show(host, toAct = setOf(1, 2), away = setOf(1, 2))

        compose.onNodeWithText("Bea and Cy are offline").assertExists()
    }

    @Test
    fun aSeatThatIsSlowIsToldFromOneThatLostItsConnection() {
        show(host, toAct = setOf(1, 2), away = setOf(2))

        compose.onNodeWithText("Cy is offline. Waiting on Bea").assertExists()
    }

    @Test
    fun aPlayerAwayIsMarkedAtAFullTableToo() {
        show(host, players = 5, toAct = setOf(3), away = setOf(3))

        compose.onNodeWithText("Offline").assertIsDisplayed()
        compose.onNodeWithText("Dee").assertIsDisplayed()
    }

    @Test
    fun aHostWaitingOnASeatThatIsAwayIsOfferedAWayOutAndAskedWhich() {
        show(host, toAct = setOf(1), away = setOf(1))

        compose.onNodeWithText("Pause or end game").performClick()
        compose.onNodeWithText("Pause or end this game?").assertExists()
        assertEquals(emptyList<String>(), done)

        compose.inDialog("Pause game").performClick()
        assertEquals(listOf("pause"), done)
    }

    @Test
    fun aHostWithAMoveOfItsOwnIsLeftToMakeIt() {
        show(host, toAct = setOf(0, 1), away = setOf(1), moves = { listOf(play(0)) })

        compose.onNodeWithText("Offline").assertExists()
        compose.onNodeWithText("Pause or end game").assertDoesNotExist()
    }

    /** A table of three that is studied and holds for Bea, who is away, as [role] sees it. */
    private fun held(role: Role): WrittenLink {
        val table = HandTable(players = 3)
        val link = WrittenLink(table.me, table.view(hand = "3C 7H 7S"))
        link.snapshots.value = link.snapshots.value.copy(hold = Hold(setOf(Seat(1))), isStudied = true)

        compose.setContent { GameNightTheme { TableScreen(table.players.map { it.copy(away = it.seat == Seat(1)) }, listOf(link), role, "War", Guide()) } }
        compose.mainClock.advanceTimeBy(1_000)

        return link
    }

    @Test
    fun aGameThatHoldsForASeatThatIsAwaySaysSoAndItsHostCanGoOnWithoutIt() {
        held(host)

        compose.onNodeWithText("The game goes on once they're back. Without them, the app plays their turns.").assertIsDisplayed()
        compose.onNodeWithText("Go on without Bea").performClick()
        assertEquals(listOf("go on"), done)

        compose.onNodeWithText("Pause or end game").performClick()
        compose.inDialog("Pause game").performClick()
        assertEquals(listOf("go on", "pause"), done)
    }

    @Test
    fun aGuestIsShownWhoTheGameHoldsForAndThenTheSecondsUntilItGoesOn() {
        val link = held(guest(returning = false))
        compose.onNodeWithText("The game goes on once they're back.").assertIsDisplayed()
        compose.onNodeWithText("Go on without Bea").assertDoesNotExist()

        link.snapshots.value = link.snapshots.value.copy(hold = Hold(emptySet(), Timer(3.seconds, TimeSource.Monotonic.markNow() + 2_900.milliseconds)))
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("Going on in").assert(hasText("3"))
        compose.onNodeWithText("The game goes on once they're back.").assertDoesNotExist()

        link.snapshots.value = link.snapshots.value.copy(hold = null)
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText("Going on in").assertDoesNotExist()
    }

    // As it is read out, which what is hidden is not
    private val card get() = compose.onNodeWithContentDescription("three of clubs", substring = true)

    @Test
    fun aStudiedTableIsCoveredWhileItHoldsAndSeenAgainInTheSecondsBeforeItGoesOn() {
        val link = held(host)
        card.assertDoesNotExist()
        compose.onNodeWithContentDescription("Menu").assertIsDisplayed()

        link.snapshots.value = link.snapshots.value.copy(hold = Hold(emptySet(), Timer(3.seconds, TimeSource.Monotonic.markNow() + 2_900.milliseconds)))
        compose.mainClock.advanceTimeBy(200)
        card.assertExists()
    }

    @Test
    fun aStudiedTableIsCoveredWhileItsHostIsAskedWhetherToPauseIt() {
        val link = held(host)
        link.snapshots.value = link.snapshots.value.copy(hold = null)
        compose.mainClock.advanceTimeBy(200)
        card.assertExists()

        compose.tap("Menu")
        compose.tap("Pause or end game")
        card.assertDoesNotExist()

        compose.inDialog("Keep playing").performClick()
        compose.mainClock.advanceTimeBy(200)
        card.assertExists()
    }

    @Test
    fun aStudiedTableIsCoveredOnThePhoneThatLostItsLine() {
        val link = held(guest(returning = true))
        link.snapshots.value = link.snapshots.value.copy(hold = null)
        compose.mainClock.advanceTimeBy(200)
        card.assertDoesNotExist()
        compose.onNodeWithText("Reconnecting…").assertIsDisplayed()

        compose.onNodeWithText("Leave").performClick()
        compose.onNodeWithText("Leave Ann's table?").assertExists()
    }

    @Test
    fun aGuestWhoseOwnLineDropsWhileTheGameHoldsIsToldItIsReconnecting() {
        held(guest(returning = true))

        compose.onNodeWithText("Reconnecting…").assertExists()
        compose.onNodeWithText("Leave").assertExists()
        compose.onNodeWithText("is offline", substring = true).assertDoesNotExist()
    }

    @Test
    fun aGuestWithNoLineToItsHostHasNoMovesAndCanLeave() {
        val table = show(guest(returning = true), toAct = setOf(0), moves = { listOf(play(0)) })

        compose.onNodeWithText("Reconnecting…").assertExists()
        compose.onNodeWithTag(pieceTag(table.hand(), 0), useUnmergedTree = true).assertHasNoClickAction()

        compose.onNodeWithText("Leave").performClick()
        compose.onNodeWithText("Leave Ann's table?").assertExists()
        compose.inDialog("Leave").performClick()
        assertEquals(listOf("leave"), done)
    }

    @Test
    fun aGuestWhoseLineIsBackHasItsMovesAgain() {
        val table = HandTable(players = 2)
        val link = WrittenLink(table.me, table.view(hand = "3C 7H 7S"), listOf(table.play(0)))
        var returning by mutableStateOf(true)
        compose.setContent { GameNightTheme { TableScreen(table.players, listOf(link), guest(returning)) } }
        compose.mainClock.advanceTimeBy(1_000)

        returning = false
        // A tap on Leave as the line comes back must not land on a move
        compose.onNodeWithTag(pieceTag(table.hand(), 0), useUnmergedTree = true).assertHasNoClickAction()
        compose.mainClock.advanceTimeBy(1_000)

        compose.onNodeWithTag(pieceTag(table.hand(), 0)).assertHasClickAction()
        compose.onNodeWithText("Reconnecting…").assertDoesNotExist()
    }

    @Test
    fun aGuestWithNoLineToItsHostIsToldSoOfAFinishedGameToo() {
        show(guest(returning = true), players = 2, toAct = emptySet(), outcome = wonBy(setOf(Seat(0))))
        compose.mainClock.advanceTimeBy(2_000)

        compose.onNodeWithText("Game over").assertExists()
        compose.onNodeWithText("Reconnecting…").assertExists()
        compose.onNodeWithText("Leave").assertExists()
        compose.onNodeWithText("Waiting for Ann to start").assertDoesNotExist()
    }

    @Test
    fun howToPlayCanBeReadAtTheTable() {
        show(host, toAct = setOf(0), guide = Guide(listOf("Turn a card.")))

        compose.tap("How to play")
        compose.onNodeWithText("War").assertExists()
        compose.onNodeWithText("Turn a card.").assertExists()
        compose.onNodeWithText("House rules at this table").assertDoesNotExist()

        compose.closeOverAll()
        compose.onNodeWithText("Turn a card.").assertDoesNotExist()
    }

    @Test
    fun whatPiecesAreWorthCanBeLookedUpAtTheTable() {
        show(host, toAct = setOf(0), guide = PassThePigs.guide(Rules.DEFAULT))

        compose.tap("How to play")
        compose.shoot("worths")

        compose.onNode(hasText("Razorback") and hasText("5, two for 20")).assertIsDisplayed()
    }

    @Test
    fun aTableWithNothingToReadOffersNothingToRead() {
        show(host, toAct = setOf(0))

        compose.onNodeWithContentDescription("Menu").assertExists()
        compose.onNodeWithContentDescription("How to play").assertDoesNotExist()
    }
}
