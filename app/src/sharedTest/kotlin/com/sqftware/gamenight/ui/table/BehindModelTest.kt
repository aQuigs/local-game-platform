package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A paper to touch, with a prop in front of most of it. */
@RunWith(AndroidJUnit4::class)
class BehindModelTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aTouchOnAModelIsOneOnWhatItStandsInFrontOf() {
        val paper = PileId("paper")
        val prop = PileView(PileId("prop"), "", PileLayout.STACK, listOf(Token(TokenSheet.STAGEPROPS.picture(0), "Candle")), bare(44, 44, 32, 32), kind = PieceKind.MODEL)
        val view = TableView(listOf(Panel(PanelMake.TORN_PAPER).at(bare(40, 40, 40, 40), paper, "Paper"), prop), board = PrintedBoard.THEATER_RED)
        val played = mutableListOf<Move>()
        val ann = Seat(0)
        val touch = Move.PointAt(paper, 0)

        compose.show { GameTable(TableUi(view, listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to listOf(touch)), offered = mapOf(ann to 0)), onMove = { _, move -> played += move }) }
        compose.onNodeWithContentDescription("Candle", useUnmergedTree = true).performTouchInput { click() }

        compose.runOnIdle { assertEquals(listOf<Move>(touch), played) }
    }
}
