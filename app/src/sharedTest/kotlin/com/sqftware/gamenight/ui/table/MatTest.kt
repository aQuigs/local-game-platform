package com.sqftware.gamenight.ui.table

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Finger
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.Mat.Call
import com.sqftware.gamenight.table.Mat.Fingertip
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Timer
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MatTest {
    @get:Rule
    val compose = createComposeRule()

    private val board = PileId("board")
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val annsIndex = 0
    private val mat = Mat(List(Mat.DOTS) { if (it == annsIndex) Fingertip(ann, Finger.INDEX) else null }, bea, Call(Finger.PINKY, Dye.GREEN), degrees = 124)
    private val greens = (0 until Mat.DOTS).filter { Mat.colorOf(it) == Dye.GREEN }
    private val pile = PileView(board, "Twister mat", PileLayout.STACK, listOf(mat), kind = PieceKind.MAT, rolls = listOf(3))
    private val timer get() = Timer(10.seconds, TimeSource.Monotonic.markNow() + 9.seconds)
    private val played = mutableListOf<Pair<Seat, Move>>()

    private fun show(here: Boolean) = compose.show {
        GameTable(
            TableUi(
                TableView(listOf(pile)),
                listOf(SeatUi(ann, "Ann", toAct = false, here = here), SeatUi(bea, "Bea", toAct = true, here = here)),
                if (here) mapOf(bea to greens.map { Move.Touch(board, it) }, ann to listOf(Move.Touch(board, annsIndex, isDown = false))) else emptyMap(),
                timer = timer,
            ),
            onMove = { seat, move -> played += seat to move },
        )
    }

    /** Where [spot] is drawn, between the ends of the mat. */
    private fun TouchInjectionScope.dot(spot: Int): Offset {
        val end = MatEnd.toPx()

        return DotsOf { Size(width.toFloat(), height - 2 * end) }.center(spot) + Offset(0f, end)
    }

    @Test
    fun aFingerOnAFreeDotOfTheColorCalledIsTheCalledFingerOfTheSeatWhoseSpinItIs() {
        show(here = true)

        compose.onNodeWithTag(pileTag(board)).performTouchInput { down(dot(greens.last())) }

        compose.waitForIdle()
        assertEquals(listOf(bea to Move.Touch(board, greens.last())), played)
    }

    @Test
    fun aFingerPutBackOnItsDotThenLiftedLetsGo() {
        show(here = true)
        val mat = compose.onNodeWithTag(pileTag(board))

        mat.performTouchInput { down(0, dot(annsIndex)) }
        mat.performTouchInput { down(1, dot(1)) }
        compose.waitForIdle()
        assertEquals("a finger where none was called counts for nothing", emptyList<Pair<Seat, Move>>(), played)

        mat.performTouchInput { up(0) }
        compose.waitForIdle()
        assertEquals(listOf(ann to Move.Touch(board, annsIndex, isDown = false)), played)
    }

    @Test
    fun aPhoneThatPlaysNoSeatShowsTheSpinner() {
        show(here = false)

        compose.onNodeWithText("PINKY").assertIsDisplayed()
        compose.onNodeWithText("Bea's spin").assertIsDisplayed()
    }

    @Test
    fun aSpinAmongTheRulesIsNobodys() {
        val ui = TableUi(TableView(listOf(pile)), seats = emptyList(), moves = emptyMap(), timer = timer)
        compose.show { MatBoard.draw(pile, ui, Touches(emptyMap(), emptyMap(), { _, _ -> }, { _, _ -> }, { _, _ -> }), Modifier) }

        compose.onNodeWithText("PINKY").assertIsDisplayed()
        compose.onNodeWithText("'s spin", substring = true).assertDoesNotExist()
    }
}
