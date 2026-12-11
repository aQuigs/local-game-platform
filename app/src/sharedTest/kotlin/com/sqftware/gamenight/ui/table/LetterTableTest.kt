package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.LetterTile
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A rack of letters, and a board of fifteen squares each way with one on it. */
@RunWith(AndroidJUnit4::class)
class LetterTableTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val rack = PileId("rack", ann)
    private val laid = square(7, 7)
    private val moved = arrayOf(Move.Play(laid, listOf(0), square(9, 7)), Move.Play(laid, listOf(0), rack))
    private val played = mutableListOf<Move>()

    private fun square(column: Int, row: Int) = PileId("square${column}x$row")

    private fun show(vararg moves: Move) {
        val squares = List(15 * 15) { at ->
            val (column, row) = at % 15 to at / 15

            PileView(square(column, row), "", PileLayout.STACK, if (square(column, row) == laid) listOf(LetterTile('Q', 10)) else emptyList(), PilePlace.Cell(column, row, Shade.LETTERS), kind = PieceKind.LETTER_TILE)
        }
        val view = TableView(squares + PileView(rack, "Rack", PileLayout.SPREAD, "ABCDEF".map { LetterTile(it, 1) }, kind = PieceKind.LETTER_TILE, gaps = setOf(6)))
        val seats = listOf(SeatUi(ann, "Ann", toAct = moves.isNotEmpty(), here = true), SeatUi(Seat(1), "Bea", toAct = moves.isEmpty(), here = false))

        compose.show { GameTable(TableUi(view, seats, mapOf(ann to moves.toList())), onMove = { _, move -> played += move }) }
    }

    private fun onTile(pile: PileId, position: Int) = compose.onNodeWithTag(pieceTag(pile, position), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** Where a finger is that drags a tile over a square. */
    private fun under(square: PileId) = compose.onNodeWithTag(pileTag(square), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center + Offset(0f, onTile(rack, 0).height)

    @Test
    fun aTileIsDraggedOverAFingerToASquare() {
        show(*Array(15) { Move.Play(rack, (0..5).toList(), square(it, 8), most = 1) })

        compose.drag(onTile(rack, 2).center, under(square(4, 8)))
        assertEquals(listOf(Move.Play(rack, listOf(2), square(4, 8), most = 1)), played)
    }

    @Test
    fun aTileOnTheBoardIsDraggedToAnotherSquare() {
        show(*moved)

        compose.drag(onTile(laid, 0).center, under(square(9, 7)))
        assertEquals(listOf(moved.first()), played)
    }

    @Test
    fun aTileOnTheBoardIsDraggedBackToTheRack() {
        show(*moved)

        compose.drag(onTile(laid, 0).center, onTile(rack, 3).center)
        assertEquals(listOf(moved.last()), played)
    }

    @Test
    fun tilesAreShuffledWhoeverIsToPlay() {
        show()
        fun order() = (0..5).sortedBy { onTile(rack, it).left }

        // Which may be as they were
        val orders = List(8) {
            compose.onNodeWithContentDescription("Shuffle").performClick()
            compose.waitForIdle()
            order()
        }
        assertTrue(orders.distinct().size > 1)
    }
}
