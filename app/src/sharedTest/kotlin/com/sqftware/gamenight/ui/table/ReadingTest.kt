package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Cards with words on them, which lie too small in front of a player to be read there. */
@RunWith(AndroidJUnit4::class)
class ReadingTest {
    @get:Rule
    val compose = createComposeRule()

    private val seats = listOf(Seat(0), Seat(1))
    private val monster = PileId("monster")
    private val theirs = PileId("cards", seats[1])
    private val pointsAt = Move.PointAt(monster, 0)

    private val theirCards = listOf(scan("character/isaac", "Isaac"), scan("starting/the_d6", "The D6"))

    private var cards by mutableStateOf(theirCards)
    private var moves by mutableStateOf<List<Move>>(emptyList())
    private val played = mutableListOf<Move>()

    private fun show() = compose.show {
        val piles = listOf(
            PileView(monster, "", PileLayout.STACK, listOf(scan("monster/fly", "Fly")), PilePlace.Cell(0, 0, Shade.SPACE, 5, 7)),
            PileView(theirs, "", PileLayout.FAN, cards, sideways = setOf(0)),
        )

        GameTable(TableUi(TableView(piles), seats.map { SeatUi(it, "$it", toAct = it == seats[0], here = it == seats[0]) }, mapOf(seats[0] to moves)), { _, move -> played += move }, animated = false)
    }

    private fun scan(card: String, name: String) = ScannedCard(CardSet.FOUR_SOULS, card, name)

    private fun bounds(position: Int): Rect = compose.onNodeWithTag(pieceTag(theirs, position), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun tapPile() = compose.onNodeWithTag(pileTag(theirs)).performClick()

    @Test
    fun aTouchLaysThemOutToReadAndTheNextPutsThemBack() {
        show()
        val before = bounds(1)

        tapPile()
        assertTrue("${bounds(1)} was $before", bounds(1).width > 2 * before.width)
        assertTrue("${bounds(0)}, ${bounds(1)}", bounds(0).right <= bounds(1).left || bounds(0).bottom <= bounds(1).top)
        assertTrue("the one that lies sideways stands up", bounds(0).height > bounds(0).width)

        tapPile()
        assertEquals(before, bounds(1))
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun theyGoBackOnceSomethingUnderThemIsAskedFor() {
        show()
        val before = bounds(1)
        tapPile()

        compose.change { moves = listOf(pointsAt) }
        assertEquals(before, bounds(1))
        compose.onNodeWithTag(pieceTag(monster, 0), useUnmergedTree = true).performClick()
        assertEquals(listOf<Move>(pointsAt), played)
    }

    @Test
    fun theTouchThatPutsThemBackPointsAtNobody() {
        moves = listOf(Move.Point(seats[1]))
        show()
        val before = bounds(1)
        compose.change { moves = emptyList() }
        tapPile()

        compose.change { moves = listOf(Move.Point(seats[1])) }
        tapPile()
        assertEquals(before, bounds(1))
        assertEquals(emptyList<Move>(), played)

        tapPile()
        assertEquals(moves, played)
    }

    @Test
    fun theyStayBackOnceTooFewWereLeftToLayOut() {
        show()
        val before = bounds(1)
        tapPile()

        compose.change { cards = theirCards.take(1) }
        compose.change { cards = theirCards }
        assertEquals(before, bounds(1))
    }
}
