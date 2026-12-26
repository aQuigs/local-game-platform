package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.settle
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What a player who waits can set aside for their next turn, where they have said they want to. */
@RunWith(AndroidJUnit4::class)
class PremoveTest {
    @get:Rule
    val compose = createComposeRule()

    private val table = HandTable(2)
    private val guest = Role.Guest("Bea", onLeave = {})
    private val seven = table.play(0)
    private val hit = Move.Say("Hit")

    // Ann waits on Bea, with what the host says she may set aside
    private val link = WrittenLink(table.me, table.view(hand = "7H KS"), toAct = setOf(Seat(1))).apply {
        snapshots.value = snapshots.value.copy(premoves = listOf(seven, table.play(1), hit).map { Premove(it) })
    }

    private fun show(premoves: Boolean, role: Role = guest) {
        compose.show { TableScreen(table.players, listOf(link), role, premoves = premoves) }
        compose.settle()
    }

    private fun chip() = compose.onNodeWithTag(PREMOVE_TAG)

    private val goesThere = hasStateDescription("Where the premove goes")

    private fun sevenOfHearts() = compose.onNodeWithTag(pieceTag(table.hand(), 0), useUnmergedTree = true)

    @Test
    fun aPlayerWhoWantsNoneIsShownNothingOfThem() {
        show(premoves = false)

        compose.onNodeWithText("Waiting on Bea").assertExists()
        compose.onNodeWithText("Hit").assertDoesNotExist()
        sevenOfHearts().assertHasNoClickAction()
        chip().assertDoesNotExist()
    }

    @Test
    fun noneAreOfferedWhereSeatsShareAPhone() {
        show(premoves = true, Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}))

        compose.onNodeWithText("Hit").assertDoesNotExist()
        sevenOfHearts().assertHasNoClickAction()
    }

    @Test
    fun aCardPlayedWhileWaitingIsSetAsideAndTakenBackByTouchingItAgain() {
        show(premoves = true)
        compose.onNodeWithText("Waiting on Bea").assertExists()

        compose.makeByTouch(seven)
        chip().assertTextContains("Premove: 7", substring = true)
        compose.onNodeWithTag(pileTag(table.pile)).assert(goesThere)
        assertEquals(emptyList<Move>(), link.played)

        sevenOfHearts().performClick()
        chip().assertDoesNotExist()
        compose.onNodeWithTag(pileTag(table.pile)).assert(!goesThere)
    }

    @Test
    fun aRunOfMovesIsSetAsideByItsFirstAndNamedByItsLast() {
        link.snapshots.value = link.snapshots.value.copy(premoves = listOf(Premove(listOf(seven, hit))))
        show(premoves = true)

        compose.makeByTouch(seven)

        chip().assertTextContains("Premove: Hit")
        compose.onNodeWithTag(pileTag(table.pile)).assert(goesThere)
        assertEquals(emptyList<Move>(), link.played)
    }

    @Test
    fun aTouchOnThePieceSetAsideTakesItBackUntilItsTurnOffersItsMoveAndThenMakesIt() {
        var ahead by mutableStateOf(true)
        val made = mutableListOf<Move>()
        var takenBack = 0

        compose.show {
            val seats = table.players.map { SeatUi(it.seat, it.name, toAct = (it.seat == table.me) != ahead, here = it.seat == table.me) }
            val premoves = Premoves(if (ahead) listOf(Premove(seven)) else emptyList(), queued = Premove(seven)) { takenBack++ }

            GameTable(TableUi(table.view(hand = "7H KS"), seats, mapOf(table.me to listOf(seven)), premoves = premoves), onMove = { _, move -> made += move })
        }

        sevenOfHearts().performClick()
        assertEquals(1, takenBack)
        assertEquals(emptyList<Move>(), made)

        compose.change { ahead = false }
        sevenOfHearts().performClick()
        assertEquals("as the button for it does", listOf<Move>(seven), made)
        assertEquals(1, takenBack)
    }

    @Test
    fun aWordSaidWhileWaitingIsSetAsideAndTakenBackBySayingItAgain() {
        show(premoves = true)

        compose.onNodeWithText("Hit").performClick()
        chip().assertTextContains("Premove: Hit")

        compose.onNodeWithText("Hit").performClick()
        chip().assertDoesNotExist()
        assertEquals(emptyList<Move>(), link.played)
    }

    @Test
    fun aSecondTapOnAMoveDoesNotSetTheSameAside() {
        val waiting = link.snapshots.value
        link.snapshots.value = waiting.copy(version = 1, moves = listOf(hit), offeredSince = 1, toAct = setOf(table.me), premoves = emptyList())
        show(premoves = true)
        compose.mainClock.autoAdvance = false

        compose.onNodeWithText("Hit").performClick()
        link.snapshots.value = waiting.copy(version = 2, offeredSince = 2)
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Hit").performClick()
        compose.mainClock.advanceTimeBy(100)
        assertEquals(listOf(hit), link.played)
        chip().assertDoesNotExist()

        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Hit").performClick()
        compose.mainClock.advanceTimeBy(100)
        chip().assertTextContains("Premove: Hit")
    }

    @Test
    fun theChipTakesBackWhatItNames() {
        show(premoves = true)
        compose.onNodeWithText("Hit").performClick()

        compose.onNodeWithContentDescription("Take back").performClick()

        chip().assertDoesNotExist()
        compose.onNodeWithText("Waiting on Bea").assertExists()
    }

    @Test
    fun whatIsSetAsideIsMadeOnceItsTurnHasComeAndBeenSeen() {
        show(premoves = true)
        compose.onNodeWithText("Hit").performClick()

        link.snapshots.value = link.snapshots.value.copy(version = 1, moves = listOf(hit), offeredSince = 1, toAct = setOf(table.me), premoves = emptyList())
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
        compose.waitUntil("the move set aside to be made", 5_000) { link.played == listOf(hit) }
        chip().assertDoesNotExist()

        // Offered again, as another card is to Blackjack's player once they hit
        compose.mainClock.autoAdvance = false
        link.snapshots.value = link.snapshots.value.copy(version = 2, offeredSince = 2)
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Hit").performClick()
        compose.mainClock.autoAdvance = true
        assertEquals("a tap that lands as it is made does not make it again", listOf(hit), link.played)
    }
}
