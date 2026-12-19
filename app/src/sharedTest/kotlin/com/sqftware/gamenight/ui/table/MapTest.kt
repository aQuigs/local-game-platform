package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.toSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.closeTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** A map laid a section at a time, looked at closely where a pawn stands, which its player moves about and zooms in and out of by hand. */
@RunWith(AndroidJUnit4::class)
class MapTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val here = PileId("here")
    private val there = PileId("there")
    private val go = Move.Play(here, listOf(0), there)
    private val played = mutableListOf<Move>()

    private fun show() = compose.show {
        val sections = listOf(0, 72).mapIndexed { index, column ->
            PileView(PileId("section $index"), "Section", PileLayout.STACK, listOf(Token(TokenSheet.MAKUTASECTIONS.picture(index), "Section")), bare(column, 0, 72, 72), kind = PieceKind.SECTION)
        }
        val spaces = listOf(
            PileView(here, "Space", PileLayout.SPREAD, listOf(Token(TokenSheet.MAKUTAPAWNS.picture(0), "Pawn")), PilePlace.Cell(32, 32, Shade.SPACE, 8, 8), kind = PieceKind.TOKEN),
            PileView(there, "Space", PileLayout.SPREAD, emptyList(), PilePlace.Cell(104, 32, Shade.SPACE, 8, 8), kind = PieceKind.TOKEN),
        )
        val part = closeTo(listOf(spaces[0].place as PilePlace.Cell), (sections + spaces).map { it.place as PilePlace.Cell }, least = 108)

        GameTable(TableUi(TableView(sections + spaces, closely = part), listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to listOf(go))), { _, move -> played += move })
    }

    /** Where it lies, though out of sight. */
    private fun bounds(pile: PileId): Rect = compose.onNodeWithTag(pileTag(pile)).fetchSemanticsNode().run { Rect(positionInRoot, size.toSize()) }

    @Test
    fun twoFingersZoomInAboutWhereTheyAreThoughOneIsOnAPawnAndOutAgain() {
        show()
        val before = bounds(here)
        // Across, since the map is narrower than what is in sight from top to bottom, so it keeps to the middle that way
        val apart = Offset(40f, 0f)
        val middle = before.center + apart

        compose.onRoot().performTouchInput { pinch(before.center, middle - apart * 3f, middle + apart, middle + apart * 3f) }
        compose.waitForIdle()
        val after = bounds(here)
        val grown = after.width / before.width

        assertTrue("${before.width} to ${after.width}", grown > 2)
        assertTrue("$middle, ${before.center} to ${after.center}", (after.center - (middle + (before.center - middle) * grown)).getDistance() < before.width)
        assertEquals(emptyList<Move>(), played)

        compose.onRoot().performTouchInput { pinch(middle - apart * 3f, middle - apart, middle + apart * 3f, middle + apart) }
        compose.waitForIdle()

        assertTrue("zoomed out again to ${bounds(here).width}", bounds(here).width < after.width / 2)
    }

    @Test
    fun aFingerMovesTheMapToWhatWasOutOfSightWhereATapStillPlaysAndATouchBringsItBack() {
        show()
        val before = bounds(here)
        // Only part of the way, since the map ends a little past the other space
        val by = (bounds(there).center.x - before.center.x) / 3
        val start = before.center + Offset(0f, before.height * 2)

        compose.onRoot().performTouchInput { swipe(start, start - Offset(by, 0f)) }
        compose.waitForIdle()

        assertTrue("${before.center.x} by $by to ${bounds(here).center.x}", abs(bounds(here).center.x - (before.center.x - by)) < before.width / 2)
        assertEquals("a finger that moves the map plays nothing", emptyList<Move>(), played)

        compose.onNodeWithTag(pileTag(there)).performClick()

        assertEquals(listOf<Move>(go), played)

        compose.onNodeWithContentDescription("Back to where play is").performClick()
        compose.waitForIdle()

        assertTrue("back to ${bounds(here).center.x}", abs(bounds(here).center.x - before.center.x) < before.width / 2)
    }

    @Test
    fun aSecondFingerOnASpacePlaysNothingWhileOneMovesTheMap() {
        show()
        val start = bounds(here).run { center + Offset(0f, height * 2) }
        val by = Offset(-100f, 0f)
        val tap = bounds(there).center + by

        compose.onRoot().performTouchInput {
            down(0, start)
            moveBy(0, by)
            down(1, tap)
            up(1)
            up(0)
        }
        compose.waitForIdle()

        assertEquals(emptyList<Move>(), played)

        compose.onRoot().performTouchInput { click(tap) }

        assertEquals("a tap alone plays", listOf<Move>(go), played)
    }
}
