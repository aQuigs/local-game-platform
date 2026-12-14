package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.centerLeft
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.drag
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stakes
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.added
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.rack
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Bets made by touch on a felt, which is told only what lies on each place and which moves are legal. */
@RunWith(AndroidJUnit4::class)
class FeltTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val low = PileId("low")
    private val edge = PileId("edge")
    private val high = PileId("high")
    private val side = PileId("side")
    private val box = PileId("box")
    private val cells = mapOf(low to bare(2, 122, 76, 8), edge to bare(102, 2, 16, 9), side to added(2, 2, 8, 70), box to bare(22, 2, 7, 9), high to bare(17, 31, 101, 16))
    private val stakes = Stakes<PileId>(mapOf(ann to 200), worths = listOf(1, 5, 25, 100))
    private val all = checkNotNull(stakes.betting(ann, on = cells.keys.toList()))

    private val played = mutableListOf<Move>()
    private var moves by mutableStateOf(listOf<Move>(all))
    private var chips by mutableStateOf(emptyMap<PileId, List<Int>>())
    private var theirs by mutableStateOf(emptyMap<PileId, List<Int>>())

    private fun show() = compose.show {
        val places = cells.map { (id, cell) -> PileView(id, id.name, PileLayout.STACK, emptyList(), cell, chips = chips[id].orEmpty(), kind = PieceKind.CASINO_CHIP, theirs = theirs[id].orEmpty()) }

        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 720.dp))) {
            GameTable(TableUi(TableView(places + stakes.rackAt(bare(8, 140, 104, 15)), board = PrintedBoard.CRAPS), listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to moves)), onMove = { _, move -> played += move })
        }
    }

    private fun chip(position: Int) = compose.onNodeWithTag(pieceTag(rack, position), useUnmergedTree = true)

    private fun place(pile: PileId) = compose.onNodeWithTag(pileTag(pile))

    private fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun bet(position: Int, on: PileId) = Move.Play(rack, listOf(position), on, most = 1)

    @Test
    fun aPickedChipStaysPickedHoweverOftenItIsPlayedUntilItIsTouchedAgain() {
        show()

        chip(1).performClick()
        place(low).performClick()
        chips = mapOf(low to listOf(5))
        chip(1).assertIsOn()

        place(low).performClick()
        // The dice roll, after which other places are open
        moves = emptyList()
        compose.waitForIdle()
        moves = listOf(checkNotNull(stakes.betting(ann, on = listOf(high))), Move.Take(low, rack))
        chip(1).assertIsOn()

        place(high).performClick()
        chip(1).performClick()
        chip(1).assertIsOff()
        place(low).performClick()

        assertEquals(listOf(bet(1, on = low), bet(1, on = low), bet(1, on = high), Move.Take(low, rack)), played)

        chip(1).performClick()
        chip(0).performClick()
        chip(1).assertIsOff()
        chip(0).assertIsOn()
    }

    @Test
    fun theChipThatIsTouchedIsDraggedAndATouchBesideThemPicksNone() {
        show()

        compose.drag(bounds(pieceTag(rack, 1)).center, bounds(pileTag(high)).center)
        assertEquals(listOf<Move>(bet(1, on = high)), played)

        chip(1).performClick()
        compose.onNodeWithTag(pileTag(rack)).performTouchInput { click(centerLeft) }
        (0..3).forEach { chip(it).assertIsOff() }
    }

    @Test
    fun aBetOfAnotherDoesNotTakeAChipOutOfItsPlayersHand() {
        show()
        chip(3).performClick()
        val (from, to) = bounds(pieceTag(rack, 1)).center to bounds(pileTag(high)).center

        compose.onRoot().performTouchInput { down(from) }
        compose.onRoot().performTouchInput { moveTo((from + to) / 2f) }
        theirs = mapOf(low to listOf(5))
        compose.waitForIdle()
        compose.onRoot().performTouchInput { moveTo(to) }
        compose.onRoot().performTouchInput { up() }

        assertEquals(listOf<Move>(bet(1, on = high)), played)
    }

    @Test
    fun whatIsBetLiesInTheMiddleOfItsPlaceWithThatOfOthersSmallerAtItsRightOrPastItInANarrowOne() {
        chips = cells.mapValues { listOf(25, 5, 5) }
        theirs = cells.mapValues { listOf(100, 25) }
        show()

        for (pile in cells.keys) {
            val (cell, own, others) = listOf(pileTag(pile), chipsTag(pile), theirsTag(pile)).map(::bounds)

            assertEquals("$pile", cell.center.x, own.center.x, 1f)
            assertEquals("$pile", cell.bottom - cell.center.y, own.bottom - cell.center.y + (cell.height - own.width * 1.12f) / 2, 1f)
            assertEquals("$pile: as large on any", bounds(pileTag(low)).width / 76 * 120 / 17, own.width, 1f)
            assertTrue("$pile: $others beside $own", others.width < own.width && if (pile == side) others.left > cell.left - 1 && others.right < cell.right + 1 && others.bottom < own.center.y else others.left > own.center.x)
            assertTrue("$pile: $others is past $cell", others.top > cell.top - cell.width / 3)
            // Where its number is
            assertTrue("$pile: $own hides $others", (Offset(others.center.x, others.bottom - others.width / 2) - Offset(own.center.x, own.bottom - own.width / 2)).getDistance() > own.width * 0.7f)
        }

        place(low).assertContentDescriptionEquals("low, 35 bet, 125 bet by others")
        chips = emptyMap()
        theirs = emptyMap()
        place(low).assertContentDescriptionEquals("low")
    }

    @Test
    fun whereOneCanBetLooksAsItDoesWhereOneCannot() {
        show()
        chip(1).performClick()
        val open = compose.pixels(place(high)).buffer

        moves = emptyList()

        assertArrayEquals(open, compose.pixels(place(high)).buffer)
    }
}
