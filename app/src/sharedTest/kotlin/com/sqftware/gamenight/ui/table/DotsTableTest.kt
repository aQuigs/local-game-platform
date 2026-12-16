package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.dotsandboxes.DotsAndBoxes
import com.sqftware.gamenight.games.dotsandboxes.DotsState
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.legalMoves
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A sheet of one box, whose sides each take the quarter of it nearest to them, though the box lies over them all. */
@RunWith(AndroidJUnit4::class)
class DotsTableTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val played = mutableListOf<Move>()

    private fun touch(across: Float, down: Float) {
        val state = DotsState(1, 2, ann)
        val seats = listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = false, here = false))

        compose.show { GameTable(TableUi(DotsAndBoxes.view(state, ann), seats, mapOf(ann to DotsAndBoxes.legalMoves(state, ann))), onMove = { _, move -> played += move }) }

        val box = compose.onNodeWithTag(pileTag(Square(1, 1).pile)).fetchSemanticsNode().boundsInRoot
        compose.onRoot().performTouchInput { click(Offset(box.left + box.width * across, box.top + box.height * down)) }
    }

    private fun drew(line: Square) = assertEquals(listOf(Move.Play(PileId("pen", ann), listOf(0), line.pile)), played)

    @Test
    fun aTouchNearTheTopOfABoxDrawsItsTop() {
        touch(0.5f, 0.15f)
        drew(Square(1, 2))
    }

    @Test
    fun aTouchNearTheLeftOfABoxDrawsItsLeftSide() {
        touch(0.15f, 0.4f)
        drew(Square(0, 1))
    }

    @Test
    fun aTouchNearADotDrawsTheLineItIsNearest() {
        touch(0.3f, 0.05f)
        drew(Square(1, 2))
    }
}
