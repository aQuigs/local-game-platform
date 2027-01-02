package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.patchwork.Patchwork
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Patch
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Quilt
import com.sqftware.gamenight.table.Quilting
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.TimeBoard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuiltingBoardTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val id = PileId("board")
    private val ring = listOf(Patch.HEARTS, Patch.LINEN, Patch.PLAID) + (Patch.entries - Patch.HEARTS - Patch.LINEN - Patch.PLAID - Patch.LEATHER)
    private val hearts = Move.Lay(id, Patch.HEARTS.ordinal, listOf(Patch.HEARTS.shape))
    private val played = mutableListOf<Move>()

    private var quilting by mutableStateOf(Quilting(List(2) { Quilt(5) }, ring, turn = 0))
    private var offered by mutableStateOf(listOf(hearts, Move.Say("Advance for 1 button")))

    private fun show(here: Set<Seat> = setOf(ann), window: Dp = Dp.Unspecified) = compose.show {
        val view = TableView(listOf(PileView(id, "Quilts", PileLayout.STACK, listOf(quilting), kind = PieceKind.QUILTING)), ask = if (offered.isEmpty()) "" else "Buy a patch")
        val seats = listOf(ann to "Ann", bob to "Bob").map { (seat, name) -> SeatUi(seat, name, toAct = seat.index == quilting.turn, here = seat in here) }

        GameTable(TableUi(view, seats, mapOf(Seat(quilting.turn ?: 0) to offered)), onMove = { _, move -> played += move }, Modifier.size(window))
    }

    private fun touch(near: Int = 0, block: TouchInjectionScope.(QuiltingPlan) -> Unit) {
        compose.onNodeWithTag(pileTag(id)).performTouchInput { block(QuiltingPlan(quilting, near, Size(width.toFloat(), height.toFloat()), this)) }
        compose.waitForIdle()
    }

    private fun QuiltingPlan.on(patch: Patch) = unsewn!!.places.getValue(patch).run { corner + Offset(unit, unit) / 2f }

    private fun QuiltingPlan.middleOf(x: Int, y: Int) = grid.corner(x, y) + Offset(grid.unit, grid.unit) / 2f

    private fun placed(): Laid = compose.onNodeWithText("Place").performClick().let { checkNotNull((played.removeLast() as Move.Lay).laid) }

    @Test
    fun itIsDrawnInTheSmallestWindow() {
        show(window = 220.dp)
        compose.pixels()
    }

    @Test
    fun aPatchForSaleIsTouchedMovedAndPlaced() {
        show()
        touch { click(it.on(Patch.HEARTS)) }
        touch { click(it.middleOf(4, 4)) }

        val held = placed()
        assertEquals(Patch.HEARTS.ordinal to Patch.HEARTS.shape, held.set to held.shape)
        assertTrue("$held", held.squares.any { it.column == 4 && it.row == 4 })
    }

    @Test
    fun aPatchFartherOnIsHeldToSeeWhereItWouldGoButCannotBePlaced() {
        show()
        touch { click(it.on(Patch.PLAID)) }
        compose.onNodeWithText("Place").assertIsNotEnabled()

        touch { click(it.on(Patch.HEARTS)) }
        compose.onNodeWithText("Place").assertIsEnabled()
    }

    @Test
    fun aPatchIsTriedOutWhileTheOtherPlays() {
        quilting = quilting.copy(turn = 1)
        offered = emptyList()
        show()
        touch { click(it.on(Patch.HEARTS)) }
        compose.onNodeWithText("Place").assertIsNotEnabled()

        offered = listOf(hearts)
        quilting = quilting.copy(turn = 0)
        compose.onNodeWithText("Place").assertIsEnabled()
    }

    @Test
    fun atOnePhoneTheQuiltNearIsOfWhoeversTurnItIs() {
        quilting = quilting.copy(turn = 1)
        show(here = setOf(ann, bob))
        touch(near = 1) { click(it.on(Patch.HEARTS)) }

        assertEquals(Patch.HEARTS.ordinal, placed().set)
    }

    /** Or it would lie over the quilt of the next. */
    @Test
    fun atOnePhoneNothingIsPickedUpUntilTheNextIsToMove() {
        offered = emptyList()
        show(here = setOf(ann, bob))
        touch { click(it.on(Patch.HEARTS)) }

        compose.onNodeWithText("Place").assertDoesNotExist()
    }

    @Test
    fun whatIsHeldIsPutBackToAdvance() {
        show()
        touch { click(it.on(Patch.HEARTS)) }
        compose.onNodeWithText("Tap its place to put it back").assertIsDisplayed()

        touch { click(it.on(Patch.HEARTS)) }
        compose.onNodeWithText("Advance for 1 button").assertIsDisplayed()
    }

    @Test
    fun aLeatherPatchIsPickedUpInPlaceOfThoseForSale() {
        quilting = quilting.copy(hasLeather = true)
        offered = listOf(Move.Lay(id, Patch.LEATHER.ordinal, listOf(Patch.LEATHER.shape)))
        show()
        touch { click(it.on(Patch.LEATHER)) }

        assertEquals(Patch.LEATHER.shape, placed().shape)
    }

    @Test
    fun aLeatherPatchOnceSewnOnIsNotHeldAsTheNextComes() {
        quilting = quilting.copy(hasLeather = true)
        offered = listOf(Move.Lay(id, Patch.LEATHER.ordinal, listOf(Patch.LEATHER.shape)))
        show()
        touch { click(it.on(Patch.LEATHER)) }
        placed()

        for (hasLeather in listOf(false, true)) {
            quilting = quilting.copy(hasLeather = hasLeather)
            compose.waitForIdle()
        }
        compose.onNodeWithText("Place").assertDoesNotExist()
    }

    /** In some frames, rounding puts the one that waits there a hair past it. */
    @Test
    fun aTokenGoesOnWhileTheOtherIsAtTheEnd() {
        fun at(space: Int) = Quilting(listOf(Quilt(5, at = space), Quilt(5, at = TimeBoard.END)), ring, turn = 0)

        quilting = at(40)
        show()
        compose.mainClock.autoAdvance = false
        for (space in listOf(46, 52, TimeBoard.END)) {
            quilting = at(space)
            repeat(60) {
                compose.mainClock.advanceTimeByFrame()
                compose.pixels()
            }
        }
    }

    /** Wherever the table is shown, from the smallest phone to beside its players. */
    @Test
    fun nothingLiesOverAnythingElseNorPastAnEdge() {
        val sizes = listOf(344f to 430f, 344f to 458f, 400f to 640f, 600f to 900f, 560f to 300f, 400f to 330f, 900f to 600f, 1240f to 525f)

        for ((wide, high) in sizes) for (seed in 0L..4) for (scale in listOf(1f, 1.3f)) {
            val table = Patchwork.start(2, Rules.DEFAULT, seed).table
            val room = Rect(0f, 0f, wide, high)
            val plan = QuiltingPlan(table, near = 0, room.size, Density(1f), scale)
            val places = plan.unsewn!!.places
            val patches = places.map { (patch, place) -> patch.name to patch.shape.boxed(0, place.corner, place.unit) }
            val boards = listOf("time" to plan.time!!, "between" to plan.between!!, "far" to plan.far!!, "near" to plan.grid.board)
            val boxes = patches + boards

            assertEquals("$wide x $high, $seed", emptyList<String>(), boxes.filter { (_, box) -> box.left < -0.5f || box.top < -0.5f || box.right > wide + 0.5f || box.bottom > high + 0.5f }.map { it.first })
            assertEquals("$wide x $high, $seed: inside out", emptyList<String>(), boards.filter { (_, box) -> box.width < 20 || box.height < 4 }.map { it.first })
            for ((at, one) in boxes.withIndex()) for (other in boxes.drop(at + 1)) {
                assertTrue("$wide x $high, $seed: ${one.first} over ${other.first}", !one.second.deflate(0.5f).overlaps(other.second.deflate(0.5f)))
            }
            assertTrue("$wide x $high: too small to tell, ${places.values.minOf { it.unit }}", places.values.minOf { it.unit } >= 4f)
        }
    }
}
