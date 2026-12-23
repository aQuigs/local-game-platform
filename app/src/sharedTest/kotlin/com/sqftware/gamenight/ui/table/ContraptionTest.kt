package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    /** What the host shows, which is what it is told where it [answers], and what it has been told. */
    private var trap by mutableStateOf(whole)
    private var answers = true
    private val told = mutableListOf<Contraption>()
    private val heard = mutableListOf<Heard>()
    private val kept = mutableListOf<Pair<Heard, Float>>()
    private val board get() = compose.onNodeWithTag(pileTag(pile))

    private fun view(trap: Contraption) = TableView(listOf(PileView(pile, "The trap", PileLayout.STACK, listOf(trap), kind = PieceKind.CONTRAPTION)), holdsTaps = false)

    /** The clock is the test's from then on, for a finger on the crank to go as fast as is said. */
    private fun show(shown: Contraption) {
        val newest = derivedStateOf<Snapshot?> { Snapshot(0, view(trap), emptyList(), 0, setOf(ann), null) }

        trap = shown
        compose.show {
            CompositionLocalProvider(LocalHeard provides { heard += it }, LocalKept provides { cue, part, _ -> kept += cue to part }) {
                GameTable(TableUi(view(shown), listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to listOf(Move.Hold(pile))), newest = newest), onMove = { _, move ->
                    told += (move as Move.Hold).held as Contraption
                    if (answers) trap = told.last()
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

    private fun sight(called: String) = TrapScene(Stance(trap), null, 0f, emptyList()).sight(called)

    /** Drags a piece from its tray, or as it waits, by so much of the way to where it is set well, with a finger anywhere on the board, and leaves it for longer than the host may take. */
    private fun drag(piece: LoosePiece, by: Float = 1f) {
        val sight = sight(piece.name)
        val (one, two) = sight.ways(piece)
        val starts = if (piece == LoosePiece.BUCKET) sight.start(piece) + one * 1.6f else sight.tray(piece).second
        val way = (sight.start(piece) + one * piece.set.offset.x + two * piece.set.offset.y - starts) * (by / sight.across)

        board.performTouchInput { down(Offset(if (way.x > 0) width * 0.2f else width * 0.8f, if (way.y > 0) height * 0.2f else height * 0.8f)) }
        repeat(10) {
            board.performTouchInput { moveBy(way * (width / 10f)) }
        }
        board.performTouchInput { up() }
        after(1500)
    }

    /** Where a finger on the crank is once that has gone so many times around. */
    private fun TouchInjectionScope.onCrank(turns: Double): Offset {
        val sight = sight(CRANK)
        val large = width / sight.across
        val axle = center - sight.pointed(center, width.toFloat()) * large
        val (toRight, up) = sin(turns * 2 * PI).toFloat() * 4 to cos(turns * 2 * PI).toFloat() * 4
        val (right, down) = sight.fromAxle(Offset.Zero) to listOf(Offset(1f, 0f), Offset(0f, 1f)).map { sight.fromAxle(it) - sight.fromAxle(Offset.Zero) }

        return axle + solved(down[0], down[1], Offset(toRight, up) - right) * large
    }

    /** Turns the crank so many times around, at so many turns a second. A frame goes by with every touch. */
    private fun crank(turns: Double, pace: Double) {
        board.performTouchInput { down(onCrank(0.0)) }
        for (step in 1..(turns / abs(pace) * 60).toInt()) {
            board.performTouchInput { moveTo(onCrank(step * pace / 60)) }
        }
        after(100)
        board.performTouchInput { up() }
        after(300)
    }

    @Test
    fun eachPieceInTurnComesInSightAndLiesWhereItIsDraggedTo() {
        show(whole)

        for (piece in LoosePiece.entries) {
            compose.onNodeWithText("Crank").assertIsNotEnabled()
            drag(piece)

            val lies = trap.lies.getValue(piece)
            assertTrue("$piece at $lies", abs(lies.along - piece.set.along) < 25 && abs(lies.aside - piece.set.aside) < 25)
            assertEquals(null, trap.held)
        }
        assertTrue(trap.isSet)
    }

    @Test
    fun aPieceLetGoOutOfItsPlaceGoesBackToItsTray() {
        show(set.copy(lies = set.lies - LoosePiece.MARBLE))

        drag(LoosePiece.MARBLE, by = 0.4f)
        assertEquals(emptyList<Contraption>(), told)
        assertEquals(emptyList<Heard>(), heard)

        drag(LoosePiece.MARBLE)
        assertTrue(trap.isSet)
        assertEquals(listOf<Heard>(Cue.PART_SET), heard)
    }

    @Test
    fun whatTheHostDoesNotTakeIsAsItShowsItAgain() {
        answers = false
        show(whole)
        drag(LoosePiece.BOOT)
        assertTrue(LoosePiece.BOOT in told.last().lies)

        answers = true
        drag(LoosePiece.BOOT)
        assertTrue(LoosePiece.BOOT in trap.lies)
        assertEquals("one that lay there already would have gone on to the next", setOf(LoosePiece.BOOT), trap.lies.keys)
    }

    @Test
    fun theCrankTurnsWithTheFingerAndSnaps() {
        show(set)
        crank(turns = 0.5, pace = 1.0)
        assertTrue("${trap.turned}", trap.turned in 170..180)
        assertEquals(0, trap.jolt)

        crank(turns = 1.2, pace = 1.0)
        assertTrue(trap.hasSnapped)
        assertEquals("steadily", 0, trap.jolt)

        val crank = kept.filter { (cue) -> cue == Cue.CRANK_TURNING }.map { (_, part) -> part }
        assertTrue("as loud as ${crank.max()}", crank.max() > 0.9f)
        assertEquals("silent once it has", 0f, crank.last())
    }

    @Test
    fun aCrankTurnedTooFastJoltsTheBoardAndOneTurnedBackDoesNothing() {
        show(set)
        crank(turns = 0.5, pace = -1.0)
        assertEquals(0, trap.turned)

        crank(turns = 1.0, pace = 2.5)
        assertTrue("${trap.jolt}", trap.jolt > 500)
    }

    @Test
    fun theCrankIsAsQuickHoweverOftenAScreenIsDrawn() {
        val paces = listOf(60, 90, 120).map { often -> (1..often / 2).fold(0f) { pace, _ -> evened(pace, 4f / often, 1f / often) } }

        for (pace in paces) assertEquals("$paces", 4f, pace, 0.02f)
    }

    @Test
    fun aPieceThatWasInPlaceAndIsSetAnewStaysInSight() {
        show(set)
        compose.onNodeWithText("Bucket").performClick()
        after(300)
        drag(LoosePiece.BUCKET, by = 0.5f)

        compose.onNodeWithText("Bucket").assertIsSelected()
    }

    @Test
    fun theCrankGoesOnFromWhereTheHostShowsIt() {
        show(set)
        compose.change { trap = trap.copy(turned = 200, told = 9) }
        after(300)
        crank(turns = 0.25, pace = 1.0)
        assertTrue("${trap.turned}", trap.turned in 280..292)
    }
}
