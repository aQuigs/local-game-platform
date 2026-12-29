package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.boundsOf
import com.sqftware.gamenight.change
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Whatever a tap picks and another plays, a drag plays too, from wherever it lies to wherever that goes. */
@RunWith(AndroidJUnit4::class)
class DragTest {
    @get:Rule
    val compose = createComposeRule()

    private val table = HandTable(players = 2)
    private val played = mutableListOf<Move>()

    private fun show(view: TableView, vararg moves: Move) = compose.show {
        val seats = table.players.map { SeatUi(it.seat, it.name, toAct = it.seat == table.me, here = it.seat == table.me) }

        GameTable(TableUi(view, seats, mapOf(table.me to moves.toList())), onMove = { _, move -> played += move })
    }

    private fun card(position: Int, pile: PileId = table.hand()) = compose.onNodeWithTag(pieceTag(pile, position), useUnmergedTree = true)

    private fun lies(position: Int, pile: PileId = table.hand()): Rect = compose.boundsOf(pieceTag(pile, position))

    /** What the next card in a hand leaves in sight of this one. */
    private fun edgeOf(position: Int) = lies(position).run { Offset(left + width / 8, center.y) }

    private fun middleOf(pile: PileId): Offset = compose.boundsOf(pileTag(pile)).center

    @Test
    fun aCardOfAHandIsPlayedWhereItIsDropped() {
        show(table.view(hand = "3C 7H 9D"), table.play(1), table.play(2))

        compose.drag(edgeOf(1), middleOf(table.pile))
        assertEquals(listOf<Move>(table.play(1)), played)
    }

    @Test
    fun aCardDroppedWhereItCannotGoIsPutBack() {
        show(table.view(hand = "3C 7H 9D"), table.play(1), table.play(2))

        for (nowhere in listOf(middleOf(table.deck), edgeOf(0))) {
            compose.drag(edgeOf(1), nowhere)
            card(1).assertIsOff()
        }
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun cardsThatOnlyGoTogetherStayPickedUntilTheLastTakesThemAlong() {
        show(table.view(hand = "3C 7H 7S 7D", up = ""), table.play(1, 2, 3))

        for (position in listOf(1, 2)) {
            compose.drag(edgeOf(position), middleOf(table.pile))
            card(position).assertIsOn()
        }
        assertEquals(emptyList<Move>(), played)

        compose.drag(edgeOf(3), middleOf(table.pile))
        assertEquals(listOf<Move>(table.play(1, 2, 3)), played)
    }

    @Test
    fun aCardThatATapPlaysIsPlayedOnlyOnceItIsDropped() {
        show(table.view(hand = "3C 7H 9D").with(table.hand()) { copy(playsAtTouch = true) }, table.play(1))

        compose.drag(edgeOf(1), middleOf(table.deck))
        assertEquals("nowhere", emptyList<Move>(), played)

        compose.drag(edgeOf(1), middleOf(table.pile))
        assertEquals(listOf<Move>(table.play(1)), played)
    }

    /** Farther than a tap goes, and nearer than any drag. */
    private fun slipOn(position: Int) = edgeOf(position).let { from -> compose.drag(from, from - Offset(0f, 21 * compose.density.density)) }

    @Test
    fun aSlipDoesWhatTheTapWouldHave() {
        show(table.view(hand = "3C 7H 9D"), table.play(1), table.play(2))

        slipOn(1)
        card(1).assertIsOn()
        slipOn(1)
        card(1).assertIsOff()
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun aSlipOnACardThatATapPlaysPlaysItAndADragBroughtHomeDoesNot() {
        show(table.view(hand = "3C 7H 9D").with(table.hand()) { copy(playsAtTouch = true) }, table.play(1), table.play(2))

        val from = edgeOf(1)
        compose.onRoot().performTouchInput { down(from) }
        for (to in listOf(middleOf(table.pile), from)) compose.onRoot().performTouchInput { moveTo(to) }
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals("brought home", emptyList<Move>(), played)

        slipOn(1)
        assertEquals("a slip", listOf<Move>(table.play(1)), played)
    }

    @Test
    fun aCardDroppedOnceOthersHaveGonePicksNoOther() {
        var view by mutableStateOf(table.view(hand = "3C 7H 9D JS"))
        var moves by mutableStateOf(listOf(table.play(1), table.play(2), table.play(3)))
        compose.show {
            val seats = table.players.map { SeatUi(it.seat, it.name, toAct = it.seat == table.me, here = it.seat == table.me) }

            GameTable(TableUi(view, seats, mapOf(table.me to moves)), onMove = { _, move -> played += move })
        }

        val from = edgeOf(2)
        compose.onRoot().performTouchInput { down(from) }
        compose.onRoot().performTouchInput { moveTo((from + middleOf(table.deck)) / 2f) }
        compose.change {
            view = table.view(hand = "3C 9D JS")
            moves = listOf(table.play(1), table.play(2))
        }
        compose.onRoot().performTouchInput { moveTo(middleOf(table.deck)) }
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()

        for (position in 0..2) assertFalse("$position", isPicked(position))
        assertEquals(emptyList<Move>(), played)
    }

    private fun isPicked(position: Int) = card(position).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ToggleableState) == ToggleableState.On

    @Test
    fun aPieceTradesPlacesWithTheOneItIsDroppedOn() {
        val swap = Move.Swap(table.up(), 0, table.up(), 2)
        show(table.view(hand = "3C"), swap)

        compose.drag(lies(0, table.up()).center, lies(2, table.up()).center)
        assertEquals(listOf<Move>(swap), played)
    }

    @Test
    fun aPieceDroppedBetweenTwoTradesPlacesWithTheNearest() {
        val swap = Move.Swap(table.up(), 0, table.up(), 2)
        show(table.view(hand = "3C"), swap)

        compose.drag(lies(0, table.up()).center, lies(2, table.up()).run { Offset(left - 2, center.y) })
        assertEquals(listOf<Move>(swap), played)
    }

    @Test
    fun aPileThatGoesWholeIsDraggedWhole() {
        val takes = listOf(table.hand(), table.burned).map { Move.Take(table.pile, it) }
        show(table.view(hand = "3C 7H 9D"), *takes.toTypedArray())

        compose.drag(middleOf(table.pile), middleOf(table.hand()))
        assertEquals(listOf<Move>(takes[0]), played)
    }

    @Test
    fun aFingerAlongAHandTooLongForItsRowScrollsItAndOneOffItDrags() {
        val hand = HandTable.many(30)
        show(table.view(hand), *Array(30) { table.play(it) })
        // The rest lie packed at either end
        fun inTheMiddle() = (0 until 30).minBy { abs(lies(it).left - middleOf(table.pile).x) }
        val position = inTheMiddle()
        val from = edgeOf(position)

        compose.drag(from, from - Offset(from.x * 0.6f, 0f))
        card(position).assertIsOff()
        assertTrue("scrolled", lies(position).left < from.x - 20)
        assertEquals(emptyList<Move>(), played)

        val next = inTheMiddle()
        compose.drag(edgeOf(next), middleOf(table.pile))
        assertEquals(listOf<Move>(table.play(next)), played)
    }
}
