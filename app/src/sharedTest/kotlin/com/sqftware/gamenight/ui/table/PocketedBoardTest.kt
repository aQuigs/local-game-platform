package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.couronne.Couronne
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PocketView
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** How a finger handles the cue on a board with pockets, where that differs from a pool table: the rules of the game are for its own tests. */
@RunWith(AndroidJUnit4::class)
class PocketedBoardTest {
    @get:Rule
    val compose = createComposeRule()

    /** As the host has it, which answers each move as it comes. */
    private var match by mutableStateOf(Match.start(Couronne, 2, Rules.DEFAULT, 1))
    private val shooter = match.state.seat
    private val cue get() = match.state.cue

    private fun show(here: Seat = match.state.seat) = compose.show {
        val snapshot = match.snapshot(here)
        val seats = listOf(Seat(0) to "Ann", Seat(1) to "Bob").map { (seat, name) -> SeatUi(seat, name, toAct = seat == match.state.seat, here = seat == here) }

        GameTable(TableUi(snapshot.view, seats, mapOf(here to snapshot.moves)), onMove = { seat, move -> match = match.play(seat, move as Move.Hold, match.version) ?: match })
    }

    private fun lookFromAbove() {
        compose.onNodeWithText("Top view").performClick()
        compose.mainClock.advanceTimeBy(1_000)
    }

    private fun drag(from: Offset, to: Offset) = compose.onNodeWithTag(pileTag(Couronne.board)).dragged(from, to)

    /** Where the board shows the cue ring from above, in shares of it, from its shooter's own side. */
    private fun ringAt(): Offset {
        val side = match.state.side
        val (far, near) = (cue.at dot PocketBoard.aside(side)) to (cue.at dot PocketBoard.ahead(side))
        var seen = Offset.Zero
        compose.onNodeWithTag(pileTag(Couronne.board)).performTouchInput {
            val beside = 72.dp.toPx()
            val scale = minOf(height / 2f, (width - beside) / 2) / PocketView.HALF
            seen = Offset(((width - beside) / 2 + far * scale).toFloat() / width, (height / 2 - near * scale).toFloat() / height)
        }

        return seen
    }

    private fun shoot() {
        compose.onNodeWithTag("cue stroke").stroke(200)
        assertTrue(match.state.under != null)
    }

    /** Has the match go on until somebody is to shoot. */
    private fun settle() {
        match = match.settled()
        compose.waitForIdle()
    }

    @Test
    fun theCueRingIsCarriedAlongItsLineAndNoFarther() {
        show()
        lookFromAbove()

        drag(ringAt(), ringAt() + Offset(0.15f, -0.2f))
        assertTrue("to the right: $cue", cue.at.x > 0.05)
        assertEquals("on its line", -PocketBoard.LINE, cue.at.y, 0.0002)

        drag(ringAt(), Offset(0f, 0.9f))
        assertEquals("short of the circle at its end", -PocketBoard.ASIDE, cue.at.x, 0.0002)
    }

    @Test
    fun theCueIsTurnedToNeitherSidePastForward() {
        show()
        drag(Offset(0.1f, 0.2f), Offset(0.3f, 0.2f))
        assertTrue("a little: $cue", cue.toward in 1..PocketBoard.WIDEST)

        repeat(5) { drag(Offset(0.05f, 0.2f), Offset(0.75f, 0.2f)) }
        assertEquals(PocketBoard.WIDEST, cue.toward)
    }

    @Test
    fun aPushShootsTheRingAndTheOtherPlayerThenShootsFromTheirOwnSideWhichIsNearestThem() {
        val other = Seat(1 - shooter.index)
        show(other)
        assertTrue("nothing to shoot with", compose.onAllNodesWithTag("cue stroke").fetchSemanticsNodes().isEmpty())

        while (match.state.seat == shooter) {
            match = match.play(shooter, Move.Hold(Couronne.board, cue.copy(fast = 400)), match.version) ?: error("refused")
            settle()
        }
        assertEquals(2, match.state.side)
        lookFromAbove()
        drag(ringAt(), ringAt() + Offset(0.15f, 0f))
        assertTrue("to their right, which is the first one's left: $cue", cue.at.x < -0.05)
        shoot()
    }

    @Test
    fun theBoardTellsHowManyRingsEachHasLeftUnderTheirName() {
        show()

        val board = match.snapshot(shooter).view.piles.single().pieces.filterIsInstance<PocketBoard>().single()
        assertEquals(listOf(15, 15), listOf(board.left(0), board.left(1)))
        assertEquals(2, compose.onAllNodesWithTag("rings left", useUnmergedTree = true).fetchSemanticsNodes().size)
        shoot()
    }
}
