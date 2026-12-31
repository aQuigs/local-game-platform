package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Cards that lie each on the one before, down the table, on a small phone. */
@RunWith(AndroidJUnit4::class)
class FanTest {
    @get:Rule
    val compose = createComposeRule()

    private val played = mutableListOf<Move>()
    private val seat = Seat(0)
    private val from = PileId("column0")
    private val to = PileId("column1")

    /** Three that can each be played on the other column, over one that lies face down. */
    private val run = listOf(null) + cards("7S 6H 5S")
    private val moves = listOf(1, 2, 3).map { Move.Play(from, listOf(it), to) }

    private fun fan(id: PileId, column: Int, cards: List<Card?>) = PileView(id, "Column", PileLayout.FAN, cards, bare(column, 1, 1, 3))

    private fun show(cards: List<Card?>, moves: List<Move> = emptyList()) = compose.show {
        val others = (2..6).map { fan(PileId("column$it"), it, emptyList()) }
        val deck = PileView(PileId("deck"), "Deck", PileLayout.STACK, listOf(null), bare(0, 0, 1, 1))

        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp))) {
            GameTable(TableUi(TableView(others + deck + fan(from, 0, cards) + fan(to, 1, cards("8D"))), listOf(SeatUi(seat, "Ann", toAct = true, here = true)), mapOf(seat to moves)), onMove = { _, move -> played += move })
        }
    }

    private fun place(pile: PileId, position: Int): Rect = compose.onNodeWithTag(pieceTag(pile, position), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    @Test
    fun theCardThatIsTouchedIsPickedAndRaisedWithThoseOnIt() {
        show(run, moves)
        val before = run.indices.map { place(from, it).top }

        compose.onNodeWithTag(pieceTag(from, 2)).performTouchInput { click(topCenter) }
        compose.onNodeWithTag(pieceTag(from, 2)).assertIsOn()
        compose.waitForIdle()
        assertEquals(listOf(false, false, true, true), run.indices.map { place(from, it).top < before[it] })

        compose.onNodeWithTag(pileTag(to)).performClick()
        assertEquals(listOf(moves[1]), played)
    }

    @Test
    fun theCardThatIsDraggedIsPlayedRatherThanTheLast() {
        show(run, moves)

        compose.drag(place(from, 1).topCenter.run { copy(y = y + 4) }, place(to, 0).center)
        assertEquals(listOf(moves[0]), played)
    }

    @Test
    fun aRowOfThemAtTheFootOfABoardIsNoHigherThanItsCards() {
        val row = PileView(to, "Row", PileLayout.FAN, cards("8D"), bare(0, 0, 3, 1))
        compose.show { GameTable(TableUi(TableView(listOf(row, fan(from, 3, cards("7S")).copy(place = bare(3, 0, 1, 1)))), listOf(SeatUi(seat, "Ann", toAct = true, here = true)), mapOf(seat to moves.take(1).map { it.copy(positions = listOf(0)) })), onMove = { _, move -> played += move }) }

        compose.onNodeWithTag(pieceTag(from, 0)).performClick()
        assertEquals(place(to, 0).height, compose.onNodeWithTag(pileTag(to)).fetchSemanticsNode().boundsInRoot.height, 8 * compose.density.density)
    }

    @Test
    fun theLongestColumnOfSolitaireStaysOnTheTableWithEveryRankInSight() {
        val longest = List(6) { null } + cards("KS QH JS 10H 9S 8H 7S 6H 5S 4H 3S 2H AS")
        show(longest)
        val tops = longest.indices.drop(6).map { place(from, it).top / compose.density.density }

        assertTrue("$tops", tops.zipWithNext().all { (upper, lower) -> lower - upper >= 14 })
        assertTrue(place(from, longest.lastIndex).bottom <= 640 * compose.density.density)
    }
}
