package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.IceBlock
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IceTrayTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val id = PileId("tray")
    private val played = mutableListOf<Move.Strike>()

    /** Six by six, row by row from the near left, but for the big one in the middle, which comes last. */
    private val cells = (0 until 36).filterNot { it % 6 in 2..3 && it / 6 in 2..3 }
    private val blocks = cells.map { IceBlock(500 + 1000 * (it % 6), 500 + 1000 * (it / 6)) } + IceBlock(3000, 3000, isBig = true)

    /** The block in a column and row, as its place in the pile. */
    private fun at(column: Int, row: Int) = cells.indexOf(row * 6 + column) + 1

    private val all = cells.indices.map { it + 1 }

    private fun show(offered: List<Int> = all, target: Int? = null, blocks: List<IceBlock> = this.blocks) = compose.show {
        val view = TableView(listOf(PileView(id, "Ice", PileLayout.STACK, listOf(IceTray(target = target)) + blocks, kind = PieceKind.ICE_TRAY)), holdsTaps = false)
        val seats = listOf(ann to "Ann", Seat(1) to "Bob").map { (seat, name) -> SeatUi(seat, name, toAct = seat == ann && offered.isNotEmpty(), here = seat == ann) }

        GameTable(TableUi(view, seats, mapOf(ann to offered.map { Move.Strike(id, it) })), onMove = { _, move -> played += move as Move.Strike })
    }

    private fun tap(x: Int, y: Int) = compose.onNodeWithTag(pileTag(id)).performTouchInput { click(iceSeenAt(x, y) * width.toFloat()) }

    /** A finger that lands on a point of the ice, or so [deep] under it, and goes down the screen, or [up], by so much of the board's width in a tenth of a second. */
    private fun flick(x: Int, y: Int, down: Float = 0.3f, deep: Int = 0, up: Boolean = false) = compose.onNodeWithTag(pileTag(id)).performTouchInput {
        val from = iceSeenAt(x, y, deep) * width.toFloat()

        swipe(from, from + Offset(0f, (if (up) -down else down) * width), durationMillis = 100)
    }

    private fun assertStruck(position: Int, x: Int, y: Int, fast: Int) {
        val strike = played.single()

        assertEquals(position, strike.position)
        assertEquals("$strike", x.toFloat(), strike.x.toFloat(), 60f)
        assertEquals("$strike", y.toFloat(), strike.y.toFloat(), 60f)
        assertEquals("$strike", fast.toFloat(), strike.fast.toFloat(), fast * 0.15f)
    }

    @Test
    fun aTapAimsAtABlockAndAFlickDownWhereNoneIsToStrikeStrikesItWhereTheFingerLandsAsHardAsItGoes() {
        show()
        tap(1500, 500)
        assertEquals("a tap alone strikes nothing", emptyList<Move.Strike>(), played)

        // On the big block, which nobody may aim at
        flick(2300, 2600)
        assertStruck(at(1, 0), 2300, 2600, fast = 3000)
    }

    @Test
    fun aFlickStrikesTheBlockUnderItWhateverWasAimedAt() {
        show()
        tap(1500, 500)
        // Over the seam, on the next block
        flick(2100, 700, down = 0.5f)

        assertStruck(at(2, 0), 2100, 700, fast = 5000)
    }

    @Test
    fun aFlickUpTheScreenStrikesAsHardAsOneDownSinceAPhoneBetweenPlayersIsFlickedFromAcrossIt() {
        show()
        flick(1500, 500, down = 0.5f, up = true)

        assertStruck(at(1, 0), 1500, 500, fast = 5000)
    }

    @Test
    fun aFingerThatOnlyRollsAsItTapsAimsAndStrikesNothing() {
        show()
        compose.onNodeWithTag(pileTag(id)).performTouchInput {
            val from = iceSeenAt(1500, 500) * width.toFloat()

            // As fast as a flick, but no farther than a tap may slip
            swipe(from, from + Offset(0f, viewConfiguration.touchSlop * 0.8f), durationMillis = 20)
        }
        assertEquals(emptyList<Move.Strike>(), played)

        flick(2300, 2600)
        assertEquals(at(1, 0), played.single().position)
    }

    /** Its top is drawn lower, and so nearer the bottom of the screen, than the level of the ice there. */
    @Test
    fun aFlickOnABlockThatHasSunkLandsWhereTheFingerIsOnItsTop() {
        show(blocks = blocks.mapIndexed { index, block -> if (index + 1 == at(1, 0)) block.copy(down = 400) else block })
        flick(1500, 500, deep = 400)

        assertStruck(at(1, 0), 1500, 500, fast = 3000)
    }

    @Test
    fun aBlockOnceStruckIsTheOnlyOneAFlickStrikesWhereverItLands() {
        show(listOf(at(0, 5)), target = at(0, 5))
        flick(3500, 1500)

        assertStruck(at(0, 5), 3500, 1500, fast = 3000)
    }

    @Test
    fun theBigBlockIsNeverStruck() {
        show()
        flick(3000, 3000)

        assertEquals(emptyList<Move.Strike>(), played)
    }

    @Test
    fun aSeatWithNoTurnStrikesNothing() {
        show(emptyList())
        flick(1500, 500)

        assertEquals(emptyList<Move.Strike>(), played)
    }
}
