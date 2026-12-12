package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.ui.pieces.sizeOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StudioTest {
    @get:Rule
    val compose = createComposeRule()

    private val played = mutableListOf<Move>()

    private fun show(vararg panels: PileId, moves: List<Move>) {
        val piles = panels.mapIndexed { index, id -> Panel(PanelMake.CASE, "$index").at(bare(index * 12, 0, 12, 24), id, "Case $index") }
        val ui = TableUi(TableView(piles, board = PrintedBoard.STUDIO), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), mapOf(Seat(0) to moves))

        compose.show { GameTable(ui, onMove = { _, move -> played += move }) }
    }

    @Test
    fun aPanelTakesUpAllOfItsPlaceAndIsTouchedForItsMove() {
        val (one, other) = listOf("one", "other").map { PileId(it) }
        show(one, other, moves = listOf(Move.Flip(one, one), Move.Flip(other, other)))

        val (first, second) = listOf(one, other).map { compose.onNodeWithTag(pileTag(it)).getUnclippedBoundsInRoot() }
        assertTrue("$first is not twice as tall as it is wide", (first.height - first.width * 2) in (-4).dp..4.dp)
        assertTrue("$first and $second are apart", second.left - first.right in 0.dp..4.dp)

        compose.onNodeWithTag(pileTag(other)).performClick()
        assertEquals(listOf<Move>(Move.Flip(other, other)), played)
    }

    @Test
    fun wordsArePrintedAsLargeAsFitInLinesThatEndBetweenThem() {
        val line = sizeOf("No deal", wide = 10f, high = 1f)
        assertEquals("limited by its height", 1 / 1.1f, line, 0.001f)
        assertTrue("limited by its width", sizeOf("No deal", wide = 2f, high = 1f) < line)
        assertTrue("larger over two lines", sizeOf("No deal", wide = 2f, high = 4f) > sizeOf("Nodeal", wide = 2f, high = 4f))
    }
}
