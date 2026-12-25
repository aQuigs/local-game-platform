package com.sqftware.gamenight.ui.table

import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.R
import com.sqftware.gamenight.games.mousetrap.MouseTrap
import com.sqftware.gamenight.games.mousetrap.MouseTrapState
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** That on the board from above, a mouse goes under what stands over it, as told from the picture itself. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class TrapOverMiceTest {
    @get:Rule
    val compose = createComposeRule()

    private val seats = List(4, ::Seat)
    private val spaces = 50

    /** With a mouse of each of them there, and all of the board in sight. */
    private fun board(vararg at: Int): TableView = MouseTrap.view(MouseTrapState(1, seats[0], Contenders(4), at.toList(), seats.map { 0 }, Contraption(Contraption.PARTS), said = Notice("")), seats[0]).copy(closely = null)

    private val empty = board(0, 0, 0, 0).run { copy(piles = piles.filterNot { it.isMouse }) }
    private var shown by mutableStateOf(empty)

    private val PileView.isMouse get() = kind == PieceKind.TOKEN && place is PilePlace.Cell

    /** Each point of the board, in centimeters, where a part that stands higher than any mouse is all that can be seen, a little in from its edge. */
    private val covered: List<Pair<Float, Float>> by lazy {
        val print = BitmapFactory.decodeResource(InstrumentationRegistry.getInstrumentation().targetContext.resources, R.drawable.mousetrapabove, BitmapFactory.Options().apply { inScaled = false })
        val above = ContraptionPlan.drawn.above

        above.parts.filter { it.high > MICE_HIGH }.flatMap { part ->
            val (left, top, wide, tall) = part.cut

            (EDGE until wide - EDGE step 3).flatMap { x -> (EDGE until tall - EDGE step 3).map { x to it } }
                .filter { (x, y) -> listOf(0 to 0, EDGE to 0, -EDGE to 0, 0 to EDGE, 0 to -EDGE).all { (right, down) -> print.getPixel(left + x + right, top + y + down) ushr 24 == 255 } }
                .map { (x, y) -> part.at[0] + x / above.fine to part.at[1] + y / above.fine }
        }
    }

    /** How many of those points look another way than with no mouse on the board. */
    private fun changed(before: PixelMap, now: PixelMap): Int {
        val board = compose.onNodeWithTag(pileTag(empty.piles.first { it.kind == PieceKind.CONTRAPTION }.id)).fetchSemanticsNode().boundsInRoot

        return covered.count { (right, near) ->
            val (x, y) = (board.left + board.width * right / WIDE).roundToInt() to (board.top + board.height * near / WIDE).roundToInt()
            val (one, other) = before[x, y] to now[x, y]
            listOf(one.red - other.red, one.green - other.green, one.blue - other.blue).any { abs(it) > 0.05f }
        }
    }

    /** How it looks with no mouse on the board. */
    private fun show(): PixelMap {
        compose.show {
            GameTable(TableUi(shown, seats.map { SeatUi(it, "Player ${it.index}", toAct = false, here = it.index == 0) }, emptyMap()), onMove = { _, _ -> })
        }
        return compose.pixels()
    }

    @Test
    fun noMouseIsSeenOverWhatStandsOverIt() {
        val before = show()

        assertTrue("${covered.size} points", covered.size > 1_000)
        for (space in 0 until spaces) {
            shown = board(space, (space + 13) % spaces, (space + 26) % spaces, (space + 39) % spaces)
            compose.mainClock.advanceTimeBy(1_500)
            assertEquals("with a mouse on space $space", 0, changed(before, compose.pixels()))
        }
    }

    @Test
    fun noMouseOnItsWayIsSeenOverWhatStandsOverIt() {
        val before = show()

        // From one end of the loop under the cage to the other, and from there past the stairs
        for ((from, to) in listOf(48 to 49, 49 to 44, 47 to 48, 45 to 46)) {
            shown = board(from, 20, 25, 30)
            compose.mainClock.advanceTimeBy(1_500)
            compose.mainClock.autoAdvance = false
            shown = board(to, 20, 25, 30)
            repeat(12) {
                compose.mainClock.advanceTimeBy(32)
                assertEquals("on the way from space $from to $to", 0, changed(before, compose.pixels()))
            }
            compose.mainClock.autoAdvance = true
        }
    }

    private companion object {
        const val WIDE = 50
        const val EDGE = 4

        /** In centimeters. */
        const val MICE_HIGH = 2.65f
    }
}
