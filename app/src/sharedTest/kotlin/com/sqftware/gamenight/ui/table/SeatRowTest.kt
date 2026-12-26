package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Twelve at a table, as on a phone of 360 by 640. */
@RunWith(AndroidJUnit4::class)
class SeatRowTest {
    @get:Rule
    val compose = createComposeRule()

    private val table = HandTable(players = 12)
    private val width = 360.dp
    private val played = mutableListOf<Move>()
    private var toAct by mutableStateOf(setOf(1))

    private fun show(moves: List<Move> = emptyList(), view: TableView = table.view("7H 8S", others = { Holding(up = "4D JC 2S") }), players: Int = 12) = compose.show {
        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(width, 640.dp))) {
            GameTable(TableUi(view, table.players.take(players).map { SeatUi(it.seat, it.name, it.seat.index in toAct, here = it.seat == table.me) }, mapOf(table.me to moves)), onMove = { _, move -> played += move })
        }
    }

    private fun bounds(seat: Int) = compose.onNodeWithTag(seatTag(Seat(seat)), useUnmergedTree = true).getUnclippedBoundsInRoot()

    private fun assertInTheMiddle(seat: Int) = bounds(seat).run { assertEquals("$seat", width.value / 2, ((left + right) / 2).value, 2f) }

    private val Dp.isInView get() = this in 0.dp..width

    private fun swipe(isOn: Boolean = true) = compose.onNodeWithTag(FAR_SEATS_TAG).performTouchInput { if (isOn) swipeLeft() else swipeRight() }

    @Test
    fun theRowGoesToWhoeverIsUpAndShowsALittleOfTheNext() {
        show()

        for (seat in listOf(6, 7, 4)) {
            toAct = setOf(seat)

            assertInTheMiddle(seat)
            assertTrue(bounds(seat + 1).run { left.isInView && right.isInView })
            assertTrue(bounds(seat + 2).run { !right.isInView })
        }
    }

    @Test
    fun whatEachPlaysIsAllInViewUnderItAndClearOfTheNextSeats() {
        fun played(name: String, seat: Seat) = PileView(PileId(name, seat), name, PileLayout.STACK, cards("7H"), PilePlace.InMiddle)
        val names = listOf("won", "bid")

        show(view = TableView(seats(5).flatMap { seat -> names.map { played(it, seat) } }), players = 5)

        val cards = (1..4).flatMap { seat -> names.map { compose.onNodeWithTag(pieceTag(PileId(it, Seat(seat)), 0), useUnmergedTree = true).getUnclippedBoundsInRoot() } }
        assertTrue("$cards", cards.all { it.left.isInView && it.right.isInView })
        for (card in cards) assertEquals("as wide as the others in $cards", cards.first().run { right - left }.value, (card.right - card.left).value, 1f)
        for ((bid, next) in cards.drop(1).chunked(2).filter { it.size == 2 }) assertTrue("$bid is clear of $next", bid.right <= next.left)
    }

    @Test
    fun onThePlayersOwnTurnItGoesOnToWhoeverIsNext() {
        toAct = setOf(11)
        show()

        toAct = setOf(0)
        assertTrue(bounds(1).left.isInView)

        for (seat in listOf(2, 1, 0)) {
            toAct = setOf(seat)
            compose.waitForIdle()
        }
        assertTrue("as the turn goes the other way around", bounds(11).right.isInView)
    }

    @Test
    fun onThePlayersOwnTurnItGoesToTheOnlyOneTheirMoveIsAbout() {
        toAct = setOf(3)
        show(listOf(Move.Flip(table.hand(Seat(11)), table.hand())))

        toAct = setOf(0)
        assertTrue(bounds(11).right.isInView)
    }

    @Test
    fun itStaysWhereThePlayerLooksAsTheyPickCards() {
        toAct = setOf(0)
        show(listOf(8, 9).map { Move.Play(table.hand(), listOf(0), table.up(Seat(it))) })

        repeat(3) { swipe() }
        compose.mainClock.advanceTimeBy(4_000)
        compose.onNodeWithTag(pieceTag(table.hand(), 0), useUnmergedTree = true).performTouchInput { click() }
        compose.mainClock.advanceTimeBy(4_000)
        assertTrue(bounds(11).right.isInView)
    }

    @Test
    fun thoseAtItsEndsStayInTheirPlacesOnTheirTurn() {
        show()

        for (seat in listOf(11, 1)) {
            toAct = setOf(seat)
            val up = bounds(seat)
            toAct = setOf(0, seat)
            assertEquals("$seat", bounds(seat), up)
        }
    }

    @Test
    fun aSeatIsPointedAtAsTheRowGoesOn() {
        toAct = setOf(1)
        val point = Move.Point(Seat(3))
        show(listOf(point))

        compose.mainClock.autoAdvance = false
        val rested = bounds(3).left
        toAct = setOf(7)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(150)
        assertTrue("on its way", bounds(3).left < rested)
        compose.onNodeWithTag(seatTag(Seat(3)), useUnmergedTree = true).performTouchInput { click() }
        assertEquals(listOf<Move>(point), played)

        compose.mainClock.autoAdvance = true
        assertInTheMiddle(7)
    }

    @Test
    fun itStaysAsSeveralMayAct() {
        toAct = setOf(6)
        show()

        toAct = setOf(1, 2, 3)
        assertInTheMiddle(6)
    }

    @Test
    fun aPlayerLooksAtAnyoneWhileWhoeverIsUpStaysInView() {
        toAct = setOf(2)
        show()

        repeat(3) { swipe() }
        assertTrue(bounds(11).run { left.isInView && right.isInView })
        assertTrue(bounds(1).right < 0.dp)
        assertTrue(bounds(2).run { left.isInView && right.isInView })

        toAct = setOf(11)
        assertTrue("back in its place", bounds(2).right < 0.dp)

        repeat(3) { swipe(isOn = false) }
        assertTrue(bounds(11).run { left.isInView && right.isInView })
        assertTrue(bounds(1).left.isInView)
    }

    @Test
    fun aCardOfWhoeverStaysInViewIsHeldAndNotThoseUnderIt() {
        toAct = setOf(2)
        val view = table.view("7H 8S", others = { Holding(up = "4D JC 2S") })
        show(view = view.copy(piles = view.piles.map { pile -> if (pile.id == table.up(Seat(2))) pile else pile.copy(pieces = pile.pieces.map { null }) }))

        repeat(3) { swipe() }
        for (card in 0..2) {
            compose.onNodeWithTag(pieceTag(table.up(Seat(2)), card), useUnmergedTree = true).performTouchInput { down(center) }
            compose.mainClock.advanceTimeBy(1_000)
            compose.onNodeWithTag(CLOSEUP_TAG).assertExists("$card")
            compose.onNodeWithTag(pieceTag(table.up(Seat(2)), card), useUnmergedTree = true).performTouchInput { up() }
        }
    }

    @Test
    fun itIsLeftAloneForAWhileOnceItIsLetGo() {
        toAct = setOf(1)
        show()

        repeat(3) { swipe() }
        toAct = setOf(5)
        compose.waitForIdle()
        assertTrue(bounds(4).right < 0.dp)

        compose.mainClock.advanceTimeBy(4_000)
        assertInTheMiddle(5)
    }

    @Test
    fun aSeatInItIsPointedAt() {
        toAct = setOf(0)
        val point = Move.Point(Seat(3))
        show(listOf(point, Move.Point(Seat(2))))

        compose.onNodeWithTag(seatTag(Seat(3)), useUnmergedTree = true).performTouchInput { click() }
        assertEquals(listOf<Move>(point), played)
    }
}
