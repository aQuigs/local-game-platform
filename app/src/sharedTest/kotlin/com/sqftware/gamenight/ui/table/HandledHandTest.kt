package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.numbered
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Two hands that are handled for each to see of the other's, over a pile to play to. */
@RunWith(AndroidJUnit4::class)
class HandledHandTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val middle = PileId("middle")
    private val plays = List(4) { Move.Play(hand(ann), listOf(it), middle) }
    private val played = mutableListOf<Move>()
    private var held by mutableStateOf(cards("9H 2C KD 5S"))
    private var handled by mutableStateOf(mapOf(ann to numbered(4, from = 7), bea to numbered(4, from = 7)))

    private fun hand(seat: Seat) = PileId("hand", seat)

    private fun show(vararg moves: Move, playsAtTouch: Boolean = false) {
        val others = listOf(PileView(hand(bea), "Hand", PileLayout.SPREAD, List(4) { null }, isHandled = true), PileView(middle, "Middle", PileLayout.STACK, cards("3C")))
        val seats = listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(bea, "Bea", toAct = false, here = false))

        compose.show {
            val view = TableView(others + PileView(hand(ann), "Hand", PileLayout.SPREAD, held, isHandled = true, playsAtTouch = playsAtTouch))

            GameTable(TableUi(view, seats, mapOf(ann to moves.toList()), handled = handled, onHandle = { seat, change -> handled += seat to change(handled.getValue(seat)) }), onMove = { _, move -> played += move })
        }
    }

    private fun card(seat: Seat, position: Int) = compose.onNodeWithTag(pieceTag(hand(seat), position), useUnmergedTree = true)

    private fun lies(seat: Seat, position: Int) = card(seat, position).fetchSemanticsNode().boundsInRoot

    private fun across(seat: Seat) = List(4) { lies(seat, it).left }

    @Test
    fun aHandLiesAsItsPlayerPutsItRatherThanSorted() {
        show()
        assertEquals(across(ann).sorted(), across(ann))

        val before = across(ann)
        compose.drag(lies(ann, 0).center, lies(ann, 2).center + Offset(5f, 0f))
        assertEquals(numbered(4, from = 7).put(order = listOf(8, 9, 7, 10)), handled[ann])
        assertEquals(before, listOf(1, 2, 0, 3).map { across(ann)[it] })
    }

    /** As a quick finger, or one on a slow phone, is last seen to move well before it is lifted. */
    @Test
    fun aCardGoesWhereTheFingerIsLiftedHoweverFarThatIsFromWhereItLastMoved() {
        show()
        val (from, to) = lies(ann, 0).center to lies(ann, 3).center

        compose.onRoot().performTouchInput {
            down(from)
            moveTo(from + (to - from) / 3f)
            updatePointerTo(0, to)
            up()
        }
        assertEquals(numbered(4, from = 7).put(order = listOf(8, 9, 10, 7)), handled[ann])
    }

    @Test
    fun aCardIsTouchedOrDraggedUpToLiftItAndTouchedToPutItDown() {
        show()
        val down = lies(ann, 1).top

        for (lift in listOf({ card(ann, 1).performClick() }, { compose.drag(lies(ann, 1).center, lies(ann, 1).center - Offset(0f, lies(ann, 1).height)) })) {
            lift()
            assertEquals(numbered(4, from = 7).copy(up = setOf(8)), handled[ann])
            compose.waitForIdle()
            assertTrue(lies(ann, 1).top < down)

            card(ann, 1).performClick()
            assertEquals(numbered(4, from = 7), handled[ann])
            compose.waitForIdle()
            assertEquals(down, lies(ann, 1).top)
        }
    }

    @Test
    fun aFanIsClosedAndOpened() {
        show()
        val open = across(ann)

        compose.onNodeWithContentDescription("Close your hand").performClick()
        compose.waitForIdle()
        assertTrue(across(ann).run { last() - first() } < (open.last() - open.first()) / 2)

        compose.onNodeWithContentDescription("Fan out your hand").performClick()
        compose.waitForIdle()
        assertEquals(open, across(ann))
    }

    @Test
    fun whatIsPickedIsUpForAsLongAsItIs() {
        show(*plays.toTypedArray(), Move.Play(hand(ann), listOf(0), PileId("other")))

        card(ann, 0).performClick()
        compose.waitForIdle()
        assertEquals(setOf(7), handled[ann]?.up)

        card(ann, 0).performClick()
        compose.waitForIdle()
        assertEquals(emptySet<Int>(), handled[ann]?.up)
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun aCardIsStillDraggedToAPileThatTakesIt() {
        show(*plays.toTypedArray())

        compose.drag(lies(ann, 3).center, compose.onNodeWithTag(pileTag(middle)).fetchSemanticsNode().boundsInRoot.center)
        assertEquals(listOf(plays[3]), played)
    }

    @Test
    fun aCardThatATouchPlaysIsOnlyMovedWhereItIsDraggedAlongTheHand() {
        show(*plays.toTypedArray(), playsAtTouch = true)

        compose.drag(lies(ann, 0).center, lies(ann, 2).center + Offset(5f, 0f))
        compose.waitForIdle()
        assertEquals(numbered(4, from = 7).put(order = listOf(8, 9, 7, 10)), handled[ann])
        assertEquals(emptyList<Move>(), played)

        compose.drag(lies(ann, 3).center, compose.onNodeWithTag(pileTag(middle)).fetchSemanticsNode().boundsInRoot.center)
        assertEquals(listOf(plays[3]), played)

        card(ann, 1).performClick()
        assertEquals(listOf(plays[3], plays[1]), played)
    }

    @Test
    fun aCardTouchedTooSoonToPlayItIsNotLiftedInstead() {
        show(playsAtTouch = true)

        card(ann, 1).performClick()
        assertEquals(numbered(4, from = 7), handled[ann])
    }

    private fun lose(position: Int) {
        compose.runOnUiThread {
            val left = held.filterIndexed { at, _ -> at != position }

            handled += ann to handled.getValue(ann).after(held, left)
            held = left
        }
        compose.waitForIdle()
    }

    @Test
    fun aCardIsDraggedOnAsOthersGoAndOnlyUntilItGoesItself() {
        fun numbers(vararg numbers: Int, up: Set<Int> = emptySet()) = Handling(numbers.toList(), up)
        val whole = held

        show()
        for ((dragged, gone, lies) in listOf(
            Triple(3, 0, numbers(8, 9, 10, up = setOf(10))),
            Triple(1, 0, numbers(8, 9, 10, up = setOf(8))),
            Triple(1, 2, numbers(7, 8, 10, up = setOf(8))),
            Triple(3, 3, numbers(7, 8, 9)),
            Triple(1, 1, numbers(7, 9, 10)),
        )) {
            for (isUnderWay in listOf(true, false)) {
                compose.runOnUiThread {
                    held = whole
                    handled += ann to numbered(4, from = 7)
                }
                compose.waitForIdle()
                dragUp(dragged) { goesOn -> if (goesOn == isUnderWay) lose(gone) }

                assertEquals("$dragged as $gone goes, under way: $isUnderWay", lies, handled[ann])
            }
        }
    }

    @Test
    fun theOnlyCardMayGoAsItIsDragged() {
        held = held.take(1)
        handled += ann to numbered(1, from = 7)
        show()

        dragUp(0) { isUnderWay -> if (isUnderWay) lose(0) }

        assertEquals(numbered(0, from = 7), handled[ann])
    }

    /** Drags a card up to lift it, with [meanwhile] happening once the finger is down, and again once it is under way. */
    private fun dragUp(position: Int, meanwhile: (isUnderWay: Boolean) -> Unit) {
        val card = lies(ann, position)

        compose.onRoot().performTouchInput { down(card.center) }
        meanwhile(false)
        compose.onRoot().performTouchInput { moveTo(card.center - Offset(0f, card.height * 0.4f)) }
        meanwhile(true)
        compose.onRoot().performTouchInput { moveTo(card.center - Offset(0f, card.height * 0.5f)) }
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
    }

    @Test
    fun anothersHandIsSeenAsTheyPutIt() {
        show()
        val before = across(bea)

        handled += bea to Handling(listOf(10, 8, 9, 7))
        compose.waitForIdle()
        assertEquals(before, listOf(3, 1, 2, 0).map { across(bea)[it] })

        handled += bea to Handling(listOf(10, 8, 9, 7), up = setOf(8), isClosed = true)
        compose.waitForIdle()
        assertTrue(lies(bea, 1).top < lies(bea, 0).top)
        assertTrue(across(bea).run { max() - min() } < (before.last() - before.first()) / 2)
    }

    @Test
    fun aCardIsSeenAllTheWayUpHoweverSoonItIsDownAgain() {
        show()
        val up = risen(2, numbered(4, from = 7).copy(up = setOf(9)), numbered(4, from = 7))

        assertEquals(lies(bea, 2).width * UP, up.max(), 1.5f)
        assertEquals(0f, up.last())
    }

    @Test
    fun aCardThatIsMovedIsSeenToGoOverTheRest() {
        show()
        val moved = Handling(listOf(8, 9, 7, 10))

        assertEquals(lies(bea, 0).width * UP, risen(0, moved).max(), 1.5f)
        handled += bea to numbered(4, from = 7)
        assertEquals(0f, risen(1, moved).max())
    }

    /** How far up the card at [position] of the other hand is, frame by frame, as that hand is put like each of [each] in turn. */
    private fun risen(position: Int, vararg each: Handling): List<Float> {
        compose.waitForIdle()
        val down = lies(bea, position).top
        compose.mainClock.autoAdvance = false

        for (lies in each) {
            compose.runOnUiThread { handled += bea to lies }
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(60)
        }

        return List(45) { down - lies(bea, position).top.also { compose.mainClock.advanceTimeByFrame() } }.also { compose.mainClock.autoAdvance = true }
    }
}
