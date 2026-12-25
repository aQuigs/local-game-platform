package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.settle
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.TableView
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WHY = "That can't go there"

/** What a touch that plays nothing tells its player: a piece that cannot be played shakes with a knock, and why a try came back is said at its pile. */
@RunWith(AndroidJUnit4::class)
class RefusedTest {
    @get:Rule
    val compose = createComposeRule()

    private val table = HandTable(players = 2)
    private val heard = mutableListOf<Heard>()

    /** Either seven, both of them, or the nine: the three beats nothing. */
    private val aboveTheSix = listOf(table.play(1), table.play(2), table.play(1, 2), table.play(3))

    /** Where moves are hidden, any card of two may be tried on the pile. */
    private val tried = table.view(hand = "3C 7H").copy(hidesMoves = true)
    private val anyOnThePile = table.play(0, 1).copy(most = 1)

    private fun sit(link: WrittenLink) = compose.show {
        CompositionLocalProvider(LocalHeard provides heard::add) { TableScreen(table.players, listOf(link), Role.Guest("Bea", onLeave = {})) }
    }

    private fun card(position: Int) = compose.onNodeWithTag(pieceTag(table.hand(), position), useUnmergedTree = true)

    private fun left(position: Int) = card(position).fetchSemanticsNode().boundsInRoot.left

    private fun said(words: String) = compose.onAllNodesWithText(words).fetchSemanticsNodes().size

    /** Taps the first card, which shakes and is still again. */
    private fun tapToShake() {
        val still = left(0)

        compose.mainClock.autoAdvance = false
        card(0).performTouchInput { click() }
        val shaken = List(30) {
            compose.mainClock.advanceTimeByFrame()
            left(0) - still
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertTrue("$shaken", shaken.maxOf(::abs) > with(compose.density) { 2.dp.toPx() })
        assertEquals(still, left(0))
    }

    /** Tries the card at [position] on the pile. */
    private fun WrittenLink.tryAt(position: Int) {
        val move = anyOnThePile.copy(positions = listOf(position))

        compose.makeByTouch(move)
        compose.runOnIdle { assertEquals(move, played.last()) }
    }

    /** The host's [version] of the table, which [answers] a move here, as it does where it offers moves anew. */
    private fun WrittenLink.shows(version: Int, view: TableView, answers: Boolean = true) {
        snapshots.value = snapshots.value.let { it.copy(version = version, view = view, offeredSince = if (answers) version else it.offeredSince) }
        compose.waitForIdle()
    }

    /** Tries the three on the pile, which the host answers with [answer]. */
    private fun tryTheThree(answer: TableView) {
        val link = WrittenLink(table.me, tried, listOf(anyOnThePile))
        sit(link)

        link.tryAt(0)
        link.shows(1, answer)
    }

    /** That why the try came back is said right over where it was made, as near its middle as the edge of the screen allows. */
    private fun assertOver(made: SemanticsNode) {
        val tip = compose.onAllNodesWithText(WHY).fetchSemanticsNodes().single { it.root != made.root }
        val (over, under) = listOf(tip, made).map { Rect(it.positionOnScreen, it.size.toSize()) }

        assertTrue("$over over $under", over.bottom <= under.top && under.center.x in over.left..over.right)
    }

    @Test
    fun aCardThatCannotBePlayedShakesWithAKnockAndPlaysNothing() {
        val link = WrittenLink(table.me, table.view(hand = "3C 7H 7S 9D"), aboveTheSix)
        sit(link)
        tapToShake()

        assertEquals(listOf<Heard>(Cue.KNOCK), heard)
        assertEquals(emptyList<Move>(), link.played)
    }

    @Test
    fun aSecretCardThatCannotBePlayedShakesWithoutASound() {
        val view = table.view(hand = "3C 7H 7S 9D")
        val hidden = view.copy(piles = view.piles.map { if (it.id == table.hand()) it.copy(pieces = it.pieces.map { null }, secret = it.pieces) else it })
        val link = WrittenLink(table.me, hidden, aboveTheSix)
        sit(link)
        compose.settle()
        compose.onNodeWithContentDescription("Show hand").performClick()
        compose.waitForIdle()
        tapToShake()

        assertEquals(emptyList<Heard>(), heard)
    }

    @Test
    fun noCardShakesOutOfTurn() {
        val link = WrittenLink(table.me, table.view(hand = "3C 7H 7S 9D"))
        sit(link)

        card(0).performTouchInput { click() }

        compose.runOnIdle { assertEquals(emptyList<Heard>(), heard) }
    }

    @Test
    fun whyATryCameBackIsSaidAWhileAtThePileItWasTriedOn() {
        tryTheThree(tried.copy(notice = Notice(WHY)))

        // Beside the player's name too
        compose.waitUntil(5_000) { said(WHY) == 2 }
        assertOver(compose.onNodeWithTag(pileTag(table.pile)).fetchSemanticsNode())

        compose.mainClock.advanceTimeBy(3_000)
        compose.waitUntil(5_000) { said(WHY) == 1 }
    }

    @Test
    fun whyAWordCameBackIsSaidOverItsButton() {
        val done = Move.Say("Done")
        val link = WrittenLink(table.me, tried, listOf(anyOnThePile, done))
        sit(link)

        compose.makeByTouch(done)
        link.shows(1, tried.copy(notice = Notice(WHY)))

        compose.waitUntil(5_000) { said(WHY) == 2 }
        assertOver(compose.onNodeWithTag(buttonTag(done)).fetchSemanticsNode())
    }

    @Test
    fun aReasonStillSaidIsNoAnswerToTheNextTryWhereSomeoneElseMoved() {
        val link = WrittenLink(table.me, tried, listOf(anyOnThePile))
        val refused = tried.copy(notice = Notice(WHY))
        sit(link)
        link.tryAt(0)
        link.shows(1, refused)
        compose.waitUntil(5_000) { said(WHY) == 2 }
        compose.mainClock.advanceTimeBy(3_000)
        compose.waitUntil(5_000) { said(WHY) == 1 }

        // As in Solitaire with the same deal, where another player's move leaves this table as it was, still saying why the last try came back
        link.tryAt(1)
        link.shows(2, refused, answers = false)
        compose.mainClock.advanceTimeBy(500)
        assertEquals(1, said(WHY))

        link.shows(3, table.view(hand = "3C", pile = "9C 5H 6C 7H").copy(hidesMoves = true))
        compose.mainClock.advanceTimeBy(500)
        assertEquals(0, said(WHY))
    }

    @Test
    fun aTryThatWasPlayedAfterAllSaysNothingAtItsPile() {
        tryTheThree(table.view(hand = "7H", pile = "9C 5H 6C 3C").copy(hidesMoves = true, notice = Notice("The deck is shuffled")))

        compose.mainClock.advanceTimeBy(500)
        assertEquals(1, said("The deck is shuffled"))
    }
}
