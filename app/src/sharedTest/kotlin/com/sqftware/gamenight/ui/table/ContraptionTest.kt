package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContraptionTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val pile = PileId("trap")
    private val whole = Contraption(Contraption.PARTS)
    private val set = whole.copy(lies = LoosePiece.entries.associateWith { it.set })

    /** What the host shows, which is what it is told. */
    private var trap by mutableStateOf(whole)
    private val heard = mutableListOf<Heard>()
    private val board get() = compose.onNodeWithTag(pileTag(pile))

    private fun view(trap: Contraption) = TableView(listOf(PileView(pile, "The trap", PileLayout.STACK, listOf(trap), kind = PieceKind.CONTRAPTION)), holdsTaps = false)

    /** The clock is the test's from then on, since the trap is drawn again for as long as anything on it moves. */
    private fun show(shown: Contraption) {
        val newest = derivedStateOf<Snapshot?> { Snapshot(0, view(trap), emptyList(), 0, setOf(ann), null) }

        trap = shown
        compose.show {
            CompositionLocalProvider(LocalHeard provides { heard += it }) {
                GameTable(TableUi(view(shown), listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to listOf(Move.Hold(pile))), newest = newest), onMove = { _, move ->
                    trap = (move as Move.Hold).held as Contraption
                })
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    /** What a finger has done is seen by whatever waits for it only once the screen is idle, so a long time goes by in short ones. */
    private fun after(millis: Long) {
        for (step in 0 until millis step 100) {
            compose.mainClock.advanceTimeBy(minOf(100, millis - step))
            compose.waitForIdle()
        }
    }

    /** Drags what waits in the hand to its place as that is seen by now, with the finger as far under it as it is carried over that. */
    private fun put(piece: LoosePiece) {
        val density = compose.density.density
        val (wide, high) = board.fetchSemanticsNode().size
        val large = Size(wide / density, high / density)
        val palm = Offset(large.width / 2, large.height - 84)
        val plan = ContraptionPlan.drawn
        val place = plan.loose.getValue(piece).run { home.aloft + plan.solid.parts.getValue("$hand").middle.aloft }

        board.performTouchInput { down(palm * density) }
        after(1500)
        val way = TrapScene(Stance(trap)).gaze(plan.views.getValue(piece.name), large.width / large.height).camera(large).see(place) + Offset(0f, 54f) - palm
        repeat(10) {
            board.performTouchInput { moveBy(way * (density / 10)) }
        }
        after(500)
        board.performTouchInput { up() }
        after(1500)
    }

    @Test
    fun aPieceGoesFromTheHandToItsPlaceByTouch() {
        show(whole)
        compose.onNodeWithText("Crank").assertIsNotEnabled()

        put(LoosePiece.BOOT)
        assertEquals(setOf(LoosePiece.BOOT), trap.lies.keys)
        assertEquals(null, trap.held)
        assertEquals(Cue.PART_SET, heard.first())
    }

    @Test
    fun theLastPieceTurnsToTheCrankAndAnyIsTurnedToByItsTab() {
        show(set.copy(lies = set.lies - LoosePiece.MARBLE))
        put(LoosePiece.MARBLE)
        after(1000)
        compose.onNodeWithText("Crank").assertIsSelected()

        compose.onNodeWithText("Bucket").performClick()
        after(300)
        compose.onNodeWithText("Bucket").assertIsSelected()
    }
}
