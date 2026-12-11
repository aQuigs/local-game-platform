package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Triomino
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A rack of two tiles, and places for them that point up and down, each over half of the next. */
@RunWith(AndroidJUnit4::class)
class TriangleTableTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val hand = PileId("hand", ann)
    private val places = List(3) { PileId("$it") }
    private val played = mutableListOf<Move>()

    private fun show() {
        val board = places.mapIndexed { column, id -> PileView(id, "Place", PileLayout.STACK, emptyList(), PilePlace.Cell(column, 0, if (column % 2 == 0) Shade.TRIANGLE_UP else Shade.TRIANGLE_DOWN, columns = 2), kind = PieceKind.TRIOMINO) }
        val view = TableView(board + PileView(hand, "Hand", PileLayout.SPREAD, listOf(Triomino(0, 1, 2), Triomino(3, 4, 5)), kind = PieceKind.TRIOMINO))
        val moves = places.flatMap { place -> listOf(0, 1).map { Move.Play(hand, listOf(it), place) } }

        compose.show { GameTable(TableUi(view, listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = false, here = false)), mapOf(ann to moves)), onMove = { _, move -> played += move }) }
    }

    private fun onTile() = compose.onNodeWithTag(pieceTag(hand, 0), useUnmergedTree = true)

    private fun box(place: Int) = compose.onNodeWithTag(pileTag(places[place])).fetchSemanticsNode().boundsInRoot

    @Test
    fun aTouchIsForTheTriangleItIsOnAndNotTheOneThatLiesOverIt() {
        show()
        onTile().performClick()

        val corner = box(0).run { Offset(right - width * 0.15f, top + height * 0.15f) }
        compose.onRoot().performTouchInput { click(corner) }
        assertEquals(listOf(Move.Play(hand, listOf(0), places[1])), played)
    }

    @Test
    fun aTileIsDraggedToATriangle() {
        show()

        // It is held over the finger
        val tile = onTile().fetchSemanticsNode().boundsInRoot
        compose.drag(tile.center, box(2).center + Offset(0f, tile.height))
        assertEquals(listOf(Move.Play(hand, listOf(0), places[2])), played)
    }
}
