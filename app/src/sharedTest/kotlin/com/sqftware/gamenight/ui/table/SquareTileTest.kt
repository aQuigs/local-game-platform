package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.boundsOf
import com.sqftware.gamenight.change
import com.sqftware.gamenight.drag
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

    private val tiles = listOf(0, 1).map { Token(TokenSheet.TSUROTILES.picture(it), "Tile $it") }
    private var moves: List<Move> = listOf(0, 1).flatMap { position -> listOf(0, 90, 180, 270).map { laying(position, it) } }

    private fun table(held: List<Token> = tiles, laid: List<Token> = emptyList(), offered: Int = 0, isAhead: Boolean = false): TableUi {
        val view = TableView(
            listOf(
                PileView(hand, "Hand", PileLayout.SPREAD, held, kind = PieceKind.SQUARE_TILE),
                PileView(square, "Square", PileLayout.STACK, laid, PilePlace.Cell(50, 50, Shade.BARE, columns = 36, rows = 36), kind = PieceKind.SQUARE_TILE),
            ),
            board = PrintedBoard.TSURO,
        )

        return TableUi(view, listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = false, here = false)), mapOf(ann to moves), offered = mapOf(ann to offered), isAhead = isAhead)
    }

    private var ui by mutableStateOf(table())

    private fun show() = compose.show { GameTable(ui, onMove = { _, move -> played += move }) }

    private fun onSquare() = compose.onAllNodesWithTag(pieceTag(square, 0), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun aTileDraggedToItsSquareLiesThereAsATapOnItHasItLie() {
        show()

        compose.drag(compose.boundsOf(pieceTag(hand, 0)).center, compose.boundsOf(pileTag(square)).center)
        assertEquals(1, onSquare())
        assertEquals("only by its button", emptyList<Move>(), played)

        compose.onNodeWithText("Lay it").performClick()
        assertEquals("as it was, rather than turned", listOf<Move>(laying(0, turn = 0)), played)
    }

    @Test
    fun aTileOfAHandTradesPlacesWithOneOnTheBoardEitherWay() {
        val swap = Move.Swap(hand, 1, square, 0)
        moves = listOf(swap)
        ui = table(laid = listOf(Token(TokenSheet.TSUROTILES.picture(2), "Theirs")))
        show()
        val (mine, theirs) = listOf(pieceTag(hand, 1), pieceTag(square, 0)).map { compose.boundsOf(it).center }

        compose.drag(mine, theirs)
        compose.drag(theirs, mine)
        assertEquals(listOf<Move>(swap, swap), played)
    }

    @Test
    fun aTilePickedLiesOnItsSquareAndIsLaidOnlyByItsButton() {
        show()
        assertEquals(0, onSquare())

        compose.onNodeWithTag(pieceTag(hand, 0)).performClick()
        assertEquals(1, onSquare())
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
        assertEquals(1, onSquare())
    }

    @Test
    fun aPlayerMakesAPlayWhicheverWayItLies() {
        show()
        compose.makeByTouch(laying(1, 270))

        assertEquals(listOf(laying(1, 270)), played)
    }

    @Test
    fun oneThatIsRefusedStillLiesThereAsItWasTurned() {
        show()
        compose.onNodeWithTag(pieceTag(hand, 0)).performClick()
        compose.onNodeWithTag(pileTag(square)).performClick()
        compose.onNodeWithText("Lay it").performClick()

        // A guest's own screen shows it laid until the host answers
        compose.change { ui = table(tiles.drop(1), listOf(tiles[0].copy(turn = 90)), isAhead = true) }
        compose.change { ui = table(offered = 1) }
        compose.onNodeWithTag(buttonTag(laying(0, 90))).assertIsDisplayed()

        compose.change { ui = table(tiles.drop(1), listOf(tiles[0].copy(turn = 90)), offered = 2) }
        compose.onNodeWithText("Lay it").assertDoesNotExist()
        assertEquals(listOf(laying(0, 90)), played)
    }
}
