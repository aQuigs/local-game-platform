package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.CheckerColor
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Checkers moved by touch on a board as wide as backgammon's, which is told only what lies in its cells and which moves are legal. */
@RunWith(AndroidJUnit4::class)
class BoardTest {
    @get:Rule
    val compose = createComposeRule()

    private val played = mutableListOf<Move>()
    private var phone by mutableStateOf(DpSize(360.dp, 640.dp))
    private var allHere by mutableStateOf(false)

    private fun cell(column: Int, row: Int) = PileId("$column,$row")

    private fun pile(column: Int, row: Int, checkers: Int) =
        PileView(cell(column, row), "Point $column", PileLayout.COLUMN, List(checkers) { Checker(CheckerColor.WHITE) }, PilePlace.Cell(column, row, Shade.LIGHT), kind = PieceKind.CHECKER)

    private val dice = PileView(PileId("dice"), "", PileLayout.ROW, listOf(Die(1), Die(2)), kind = PieceKind.DIE)

    /** A board with a point for each number of checkers, from the far left, and the rest of it empty. */
    private fun show(moves: List<Move> = emptyList()) = compose.show {
        val seats = seats(2).map { SeatUi(it, "Player ${it.index}", toAct = it.index == 0, here = allHere || it.index == 0) }
        val piles = (0..1).flatMap { row -> (0..13).map { column -> pile(column, row, checkers = if (row == 0) column else 0) } }

        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(phone)) {
            GameTable(TableUi(TableView(piles + dice, facts = seats.map { Fact("White", seats = setOf(it.seat)) }), seats, mapOf(seats.first().seat to moves)), onMove = { _, move -> played += move }, Modifier.padding(8.dp))
        }
    }

    private fun onCell(column: Int, row: Int) = compose.onNodeWithTag(pileTag(cell(column, row)))

    @Test
    fun aTouchAnywhereInACellPicksItsTopPieceAndOneOnAnotherMovesItThere() {
        val moves = listOf(2, 4).map { Move.Play(cell(3, 0), listOf(2), cell(it, 1)) }
        show(moves)

        onCell(3, 0).performTouchInput { click(bottomCenter) }
        compose.onNodeWithTag(pieceTag(cell(3, 0), 2)).assertIsOn()

        onCell(4, 1).performClick()
        assertEquals(listOf(moves.last()), played)
    }

    @Test
    fun aTouchInACellThatNothingCanBeDoneWithIsNotForTheOneBesideIt() {
        show(listOf(2, 4).map { Move.Play(cell(3, 0), listOf(2), cell(it, 1)) })
        onCell(3, 0).performClick()

        for (column in listOf(1, 3, 5)) {
            onCell(column, 1).performTouchInput { click(center) }
        }
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun aCellIsReadOutWithHowManyPiecesItHolds() {
        show()

        onCell(5, 0).assertContentDescriptionContains("Point 5, 5 checkers")
    }

    @Test
    fun theBoardFitsTheScreenHoweverItIsHeldAndManyPiecesFitTheirCell() {
        show()

        for ((held, all) in listOf(phone, DpSize(640.dp, 320.dp)).flatMap { listOf(it to false, it to true) }) {
            phone = held
            allHere = all
            compose.waitForIdle()

            val last = onCell(13, 1).getUnclippedBoundsInRoot()
            assertTrue("$last on $phone, all here: $all", last.right <= phone.width && last.bottom <= phone.height)
            assertTrue("$last on $phone, all here: $all, is too narrow to touch", last.width >= 20.dp)

            val many = onCell(13, 0).getUnclippedBoundsInRoot()
            val top = compose.onNodeWithTag(pieceTag(cell(13, 0), 12), useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertTrue("$top of $many", top.bottom <= many.bottom + 2.dp)
        }
    }
}
