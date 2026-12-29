package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Filings
import com.sqftware.gamenight.table.Grooming
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FilingsTest {
    @get:Rule
    val compose = createComposeRule()

    private val card = PileId("card")
    private val board get() = compose.onNodeWithTag(pileTag(card))

    private var draws by mutableStateOf<Int?>(1)
    private val told = mutableStateOf(emptyMap<Int, Drawing>())
    private val sent = mutableListOf<Int>()
    private val kept = mutableListOf<Pair<Heard, Float>>()

    private fun show(isExample: Boolean = false) = compose.show {
        CompositionLocalProvider(LocalKept provides { heard, part, _ -> kept += heard to part }) {
            GameTable(
                TableUi(
                    TableView(listOf(PileView(card, "Willy", PileLayout.STACK, listOf(Filings(1)), kind = PieceKind.FILINGS)), draws = draws),
                    listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = true, here = false)),
                    moves = emptyMap(),
                    drawings = Drawings(told) { _, more -> sent += more },
                    isExample = isExample,
                ),
                onMove = { _, _ -> },
            )
        }
    }

    /** Where a finger goes for its magnet to be at that place of the window, in millimeters. */
    private fun TouchInjectionScope.under(x: Float, y: Float) = windowAt(x, y, visibleSize.width.toFloat()) + Offset(0f, 46.dp.toPx())

    private fun comb(vararg places: Pair<Float, Float>) = board.performTouchInput {
        down(places.first().let { (x, y) -> under(x, y) })
        for ((x, y) in places.drop(1)) moveTo(under(x, y))
        up()
    }

    /** How dark it is around that place of the window, from 0 to 1. */
    private fun dark(x: Float, y: Float): Float {
        compose.waitForIdle()
        val bounds = board.fetchSemanticsNode().boundsInRoot
        val pixels = compose.pixels()
        val at = bounds.topLeft + windowAt(x, y, bounds.width)
        val around = (-6..6).flatMap { over -> (-6..6).map { down -> pixels[at.x.toInt() + over, at.y.toInt() + down] } }

        return around.count { it.red < 0.35f && it.green < 0.35f && it.blue < 0.35f } / around.size.toFloat()
    }

    @Test
    fun aFingerDragsATuftOfHairAlongAndTellsTheHostEachPoint() {
        show()
        assertTrue("the heap", dark(60f, 101f) > 0.5f)
        assertTrue("no hair yet", dark(70f, 25f) < 0.1f)

        comb(64f to 97f, 70f to 70f, 70f to 25f)
        assertTrue("there at once, before the host says anything", dark(70f, 25f) > 0.4f)
        assertEquals(Drawing.LIFT, sent.first())
        assertEquals(Drawing.LIFT, sent.last())
        assertEquals("each only once", sent.filter { it >= 0 }.distinct(), sent.filter { it >= 0 })
        assertTrue("heard as it goes, and no longer", kept.any { (heard, part) -> heard == Cue.FILINGS_DRAGGED && part > 0.2f } && kept.last().second == 0f)

        val before = dark(70f, 25f)
        compose.change { told.value = mapOf(1 to Drawing(sent.map { Drawing.byHand(0, it) })) }
        assertEquals("where it was", before, dark(70f, 25f), 0.05f)
    }

    @Test
    fun whatSomeoneElseDragsShows() {
        show()
        val way = Grooming.stroke(12.0 to 97.0, 8.0 to 60.0, 8.0 to 22.0)

        compose.change { told.value = mapOf(1 to Drawing((way + Drawing.LIFT).map { Drawing.byHand(1, it) })) }
        assertTrue(dark(8f, 23f) > 0.4f)
        assertEquals(emptyList<Int>(), sent)
    }

    @Test
    fun anExampleShowsTheMagnetOfTheSeatThatItIsSeenFromToo() {
        told.value = mapOf(1 to Drawing(listOf(Drawing.LIFT, Grooming.point(40.0, 60.0)).map { Drawing.byHand(0, it) }))
        show(isExample = true)

        val bounds = board.fetchSemanticsNode().boundsInRoot
        fun halfway() = compose.pixels()[(bounds.left + windowAt(45.3f, 71.9f, bounds.width).x).toInt(), (bounds.top + windowAt(45.3f, 71.9f, bounds.width).y).toInt()]
        // An example is caught up with off the main thread, which being idle does not wait for
        compose.waitUntil("the red of the magnet", 10_000) { halfway().run { red > 0.5f && green < 0.45f && blue < 0.45f } }
    }

    @Test
    fun aFingerDoesNothingOnceTheGameIsOver() {
        draws = null
        show()

        comb(64f to 97f, 70f to 70f, 70f to 25f)
        assertTrue(dark(70f, 25f) < 0.1f)
        assertEquals(emptyList<Int>(), sent)
    }
}
