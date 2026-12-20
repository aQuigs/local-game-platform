package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SlideBoardCellTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val id = PileId("board")
    private val clock = TestTimeSource()
    private val played = mutableListOf<Move>()
    private val slides = List(SlideBoard.SQUARES) { square -> List(3) { TokenSheet.SHOWSLIDES.picture(square + it) } }
    private var drawn by mutableIntStateOf(0)

    private fun show(board: SlideBoard, vararg moves: Move) {
        val timer = SlideBoard.LONGEST.milliseconds.let { Timer(it, clock.markNow() + it) }
        val pile = PileView(id, "The board", PileLayout.STACK, listOf(board), bare(0, 0, PrintedBoard.STUDIO.columns, 64), kind = PieceKind.PROP)

        compose.show {
            key(drawn) {
                GameTable(TableUi(TableView(listOf(pile), board = PrintedBoard.STUDIO), listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to moves.toList()), timer = timer), onMove = { _, move -> played += move })
            }
        }
    }

    private fun press(x: Float, y: Float) = compose.onNodeWithTag(pileTag(id)).performTouchInput {
        down(Offset(width * x, height * y))
        up()
    }

    @Test
    fun aPressAnywhereStopsTheLightAsFarOnAsTheTimerIsHoweverOftenTheBoardIsDrawnAnew() {
        show(SlideBoard(slides, seed = 1, after = null), Move.Press(id))

        for (corner in listOf(0.02f, 0.98f)) {
            clock += 4.seconds
            compose.change { drawn++ }
            press(corner, corner)
        }

        assertEquals(listOf(4_000, 8_000), played.map { (it as Move.Press).after })
    }

    @Test
    fun aPressPicksTheSquareThatItIsOnWhereTheLightMayGoThere() {
        show(SlideBoard(slides, after = 500, lit = listOf(1, 17)), Move.Press(id, button = 2), Move.Press(id, button = 18))

        press(0.5f, 0.5f)
        press(0.12f, 0.3f)

        assertEquals(listOf(Move.Press(id, button = 18)), played)
    }
}
