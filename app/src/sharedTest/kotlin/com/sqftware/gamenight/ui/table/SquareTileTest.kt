package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Two tiles in a hand, and the one square of a board that either goes on, turned any way. */
@RunWith(AndroidJUnit4::class)
class SquareTileTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val hand = PileId("hand", ann)
    private val square = PileId("square")
    private val played = mutableListOf<Move>()

    private fun laying(position: Int, turn: Int) = Move.Play(hand, listOf(position), square, word = "Lay it", turn = turn)

    private fun show() {
        val tiles = listOf(0, 1).map { Token(TokenSheet.TSUROTILES.picture(it), "Tile $it") }
        val view = TableView(
            listOf(
                PileView(hand, "Hand", PileLayout.SPREAD, tiles, kind = PieceKind.SQUARE_TILE),
                PileView(square, "Square", PileLayout.STACK, emptyList(), PilePlace.Cell(50, 50, Shade.BARE, columns = 36, rows = 36), kind = PieceKind.SQUARE_TILE),
            ),
            board = PrintedBoard.TSURO,
        )
        val moves = listOf(0, 1).flatMap { position -> listOf(0, 90, 180, 270).map { laying(position, it) } }

        compose.show { GameTable(TableUi(view, listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = false, here = false)), mapOf(ann to moves)), onMove = { _, move -> played += move }) }
    }

    private fun tiles() = compose.onAllNodesWithTag(pieceTag(square, 0), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun aTilePickedLiesOnItsSquareAndIsLaidOnlyByItsButton() {
        show()
        assertEquals(0, tiles())

        compose.onNodeWithTag(pieceTag(hand, 0)).performClick()
        assertEquals(1, tiles())
        compose.onNodeWithText("Tap it again to turn it").assertIsDisplayed()

        compose.onNodeWithTag(pileTag(square)).performClick()
        compose.onNodeWithTag(pieceTag(hand, 0)).performClick()
        assertEquals("only turned, wherever it is touched", emptyList<Move>(), played)

        compose.onNodeWithText("Lay it").performClick()
        assertEquals(listOf(laying(0, 180)), played)
    }

    @Test
    fun aFourthTouchHasItAsItWasAndAnotherTileTakesItsPlace() {
        show()
        compose.onNodeWithTag(pieceTag(hand, 0)).performClick()
        repeat(4) { compose.onNodeWithTag(pileTag(square)).performClick() }
        compose.onNodeWithTag(buttonTag(laying(0, 0))).assertIsDisplayed()

        compose.onNodeWithTag(pieceTag(hand, 1)).performClick()
        compose.onNodeWithTag(buttonTag(laying(1, 0))).assertIsDisplayed()
        assertEquals(1, tiles())
    }

    @Test
    fun aPlayerMakesAPlayWhicheverWayItLies() {
        show()
        compose.makeByTouch(laying(1, 270))

        assertEquals(listOf(laying(1, 270)), played)
    }
}
