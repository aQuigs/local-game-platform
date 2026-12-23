package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.thinice.ThinIce
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TissueHoop
import com.sqftware.gamenight.table.Tweezers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TissueHoopTest {
    @get:Rule
    val compose = createComposeRule()

    /** As the host has it, which answers each move as it comes. */
    private var match by mutableStateOf(Match.start(ThinIce, 2, Rules.DEFAULT, 1))
    private val holder = match.state.holds
    private val board: PileView = match.snapshot(holder).view.piles.single { it.pieces.firstOrNull() is Tweezers }
    private val played = mutableListOf<Tweezers>()

    private fun show(here: Seat) = compose.show {
        val snapshot = match.snapshot(here)
        val seats = listOf(Seat(0) to "Ann", Seat(1) to "Bob").map { (seat, name) -> SeatUi(seat, name, toAct = seat == holder, here = seat == here) }

        GameTable(TableUi(snapshot.view, seats, mapOf(here to snapshot.moves)), onMove = { seat, move ->
            played += (move as Move.Hold).held as Tweezers
            match = match.play(seat, move, match.version) ?: match
        })
    }

    private fun inWater(number: Int) = TissueHoop.slot(number).let { tissueSeenAt(it.x, it.y, 1.0) }

    /** A finger that comes down on the marble of that [number] in the water, carries it over the middle of the tissue, and rests there before it is lifted. */
    private fun carry(number: Int) = compose.onNodeWithTag(pileTag(board.id)).performTouchInput {
        val from = inWater(number) * width.toFloat()
        val to = tissueSeenAt(0.0, 0.0, TissueHoop.HELD + 3) * width.toFloat()

        down(from)
        for (step in 1..10) moveTo(from + (to - from) * (step / 10f), delayMillis = 40)
        repeat(10) { move(delayMillis = 20) }
        up()
    }

    @Test
    fun aMarbleTakenFromTheWaterIsCarriedAndLetGoGentlyOverTheTissue() {
        show(holder)
        carry(36)
        compose.waitForIdle()

        assertEquals(36, played.first().marble)
        assertNull(played.first().drop)
        val letGo = played.last()
        assertTrue("$letGo", letGo.isOverTissue && letGo.drop!! < Tweezers.HARD / 10)
    }

    @Test
    fun aMarbleIsSetDownAfterAnotherWasOnlyTappedAndSoPutBack() {
        show(holder)
        compose.onNodeWithTag(pileTag(board.id)).performTouchInput {
            down(inWater(30) * width.toFloat())
            up()
        }
        compose.waitForIdle()
        carry(36)
        compose.waitForIdle()

        assertEquals(setOf(36), match.state.laid.numbers)
    }

    /** As a phone too slow to tell of its way there. */
    @Test
    fun aMarbleIsSetDownWhereTheFingerIsLifted() {
        show(holder)
        compose.onNodeWithTag(pileTag(board.id)).performTouchInput {
            down(inWater(36) * width.toFloat())
            updatePointerTo(0, tissueSeenAt(0.0, 0.0, TissueHoop.HELD + 3) * width.toFloat())
            advanceEventTime(300)
            up()
        }
        compose.waitForIdle()

        assertEquals(setOf(36), match.state.laid.numbers)
    }

    @Test
    fun nobodyElseCanPickUpAMarble() {
        show(Seat(1 - holder.index))
        carry(36)
        compose.waitForIdle()

        assertEquals(emptyList<Tweezers>(), played)
    }
}
