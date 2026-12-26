package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.pool.EightBall
import com.sqftware.gamenight.games.pool.Pool
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Vector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** How a finger handles the cue on the board itself: the rules of the game are for its own tests. */
@RunWith(AndroidJUnit4::class)
class PoolBoardTest {
    @get:Rule
    val compose = createComposeRule()

    /** As the host has it, which answers each move as it comes. */
    private var match by mutableStateOf(Match.start(EightBall, 2, Rules.DEFAULT, 1))
    private val shooter = match.state.seat
    private val played = mutableListOf<PoolCue>()
    private val cue get() = played.last()

    private fun show(here: Seat = shooter) = compose.show {
        val snapshot = match.snapshot(here)
        val seats = listOf(Seat(0) to "Ann", Seat(1) to "Bob").map { (seat, name) -> SeatUi(seat, name, toAct = seat == shooter, here = seat == here) }

        GameTable(TableUi(snapshot.view, seats, mapOf(here to snapshot.moves)), onMove = { seat, move ->
            played += (move as Move.Hold).held as PoolCue
            match = match.play(seat, move, match.version) ?: match
        })
    }

    /** The same table to break at again, once the last shot there was seen. */
    private fun again(rules: Rules = Rules.DEFAULT) {
        compose.waitForIdle()
        match = Match.start(EightBall, 2, rules, 1)
        compose.waitForIdle()
    }

    private val board get() = compose.onNodeWithTag(pileTag(EightBall.board))

    private fun drag(from: Offset, to: Offset) = board.performTouchInput {
        fun at(share: Offset) = Offset(share.x * width, share.y * height)

        down(at(from))
        for (step in 1..10) moveTo(at(from + (to - from) * (step / 10f)), delayMillis = 20)
        up()
    }

    /** From a place on the face of the cue ball that is off its middle, by so many dp. */
    private fun dragTip(right: Int = 0, down: Int = 0) = compose.onNodeWithTag("pool spin").performTouchInput {
        down(Offset(width * 0.3f, height * 0.6f))
        repeat(10) { moveBy(Offset(right.dp.toPx(), down.dp.toPx()) / 10f, delayMillis = 20) }
        up()
    }

    /** Draws the cue back and pushes it on for so many milliseconds, back to where it was but for so many dp [aside], or as far as [until], a share of the way there. */
    private fun stroke(millis: Int, aside: Int = 0, until: Float = 1f, slips: Int = 0) = compose.onNodeWithTag("pool stroke").performTouchInput {
        val (ball, back) = Offset(centerX, height * 0.2f) to Offset(centerX, height * 0.7f)

        down(ball)
        for (step in 1..10) moveTo(ball + (back - ball) * (step / 10f), delayMillis = 20)
        for (step in 1..10) moveTo(back + (ball + Offset(aside.dp.toPx(), 0f) - back) * (until * step / 10f), delayMillis = millis / 10L)
        // As a finger does that settles before it lifts
        if (slips > 0) for (by in listOf(1, -slips)) moveBy(Offset(0f, by.dp.toPx()), delayMillis = 16)
        up()
    }

    @Test
    fun aFingerTurnsTheCueTheWayItGoesFromEitherView() {
        show()

        drag(Offset(0.3f, 0.2f), Offset(0.5f, 0.2f))
        assertTrue("to the right of straight up: $cue", cue.toward in 1..PoolCue.HALF_TURN / 2)

        compose.onNodeWithText("Top view").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        val was = cue.toward
        // Over the top of the cue ball, which lies in the lower half
        drag(Offset(0.6f, 0.5f), Offset(0.2f, 0.5f))
        assertTrue("back to the left: $cue", cue.toward < was || cue.toward > PoolCue.HALF_TURN)
    }

    @Test
    fun theFasterTheCueIsPushedTheHarderItStrikesAndWhereItsTipWasPut() {
        show()

        val struck = listOf(500, 250, 120).map { millis ->
            again()
            dragTip(down = 30)
            assertTrue("$cue", abs(cue.aside) < 20 && cue.above in -PoolCue.FARTHEST..-100)
            val low = cue.above
            stroke(millis)

            assertEquals(low, cue.above)
            assertTrue(match.state.isRolling)
            cue.fast
        }

        assertEquals("twice as fast as before, or about: $struck", listOf(2.0, 2.0), struck.zipWithNext { slow, fast -> fast.toDouble() / slow }.map { Math.round(it).toDouble() })
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun aStrokeOnAPhoneThatDrawsSlowlyIsReadInFull() {
        show()
        stroke(200, until = 1.1f)
        val drawnOften = cue.fast

        again()
        val groove = compose.onNodeWithTag("pool stroke")
        // What is told of a history is not turned into places on the node, as all else is
        val root = groove.fetchSemanticsNode().positionInRoot
        groove.performTouchInput {
            val (ball, back) = Offset(centerX, height * 0.2f) to Offset(centerX, height * 0.7f)
            val moves = (1..10).map { ball + (back - ball) * (it / 10f) } + (1..10).map { back + (ball - back) * (it * 0.11f) }

            down(ball)
            // All that the finger did comes at once, as of one frame
            updatePointerTo(0, moves.last())
            moveWithHistory(moves.dropLast(1).indices.map { (it - moves.lastIndex) * 20L }, moves.dropLast(1).map { it + root }, delayMillis = 400)
            up()
        }

        assertEquals(drawnOften, cue.fast)
    }

    @Test
    fun aPushStraightBackIsTrueAndACrookedOneIsOff() {
        show()
        val aimed = match.state.cue.toward
        stroke(200)
        assertEquals(aimed, cue.toward)

        again()
        stroke(200, aside = 40)
        assertTrue("a little to the right: $cue", cue.toward - aimed in 300..1500)
    }

    @Test
    fun aCrookedPushMissesByAsMuchAsTheHouseRuleHasIt() {
        show()

        val (high, low, off) = listOf(Pool.HIGH, Pool.LOW, Pool.OFF).map { stray ->
            again(Rules.DEFAULT.with(Pool.strayOption, stray))
            val aimed = match.state.cue.toward
            stroke(200, aside = 40)
            cue.toward - aimed
        }

        assertEquals(0, off)
        assertEquals(high * Pool.LOW / 100.0, low.toDouble(), 30.0)
        assertTrue("$high", high >= 300)
    }

    @Test
    fun theTipGoesFromWhereItWasSlowerThanAFingerAndBackToTheMiddle() {
        show()
        val center = compose.onNodeWithText("Center")
        center.assertIsNotEnabled()
        compose.onNodeWithTag("pool spin").performTouchInput { click(Offset(width * 0.8f, centerY)) }
        assertEquals("a touch alone leaves it", Vector.NONE, match.state.cue.tip)

        dragTip(right = 20)
        val once = cue.aside
        assertTrue("$cue", once in 100..200 && abs(cue.above) < 10)
        dragTip(right = 20)
        assertEquals("on from there", 2.0 * once, cue.aside.toDouble(), 10.0)
        dragTip(right = 200)
        assertEquals("no farther than it holds", PoolCue.FARTHEST, cue.aside)

        center.performClick()
        assertEquals(Vector.NONE, cue.tip)
        center.assertIsNotEnabled()
    }

    @Test
    fun aCueLetGoOnItsWayStillStrikesButOneThatIsNotPushedOnGoesBack() {
        show()
        stroke(200, until = 0f, slips = 8)
        assertFalse(match.state.isRolling)
        assertEquals(0, cue.drawn)

        stroke(200, until = 0.6f)
        assertTrue(match.state.isRolling)
        assertTrue(compose.onAllNodesWithTag("pool stroke").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun allOfTheAimIsKeptAsTheViewIsTurned() {
        show()
        drag(Offset(0.3f, 0.2f), Offset(0.4f, 0.2f))
        val held = cue

        compose.onNodeWithText("Top view").performClick()
        compose.onNodeWithText("Cue view").performClick()
        stroke(200)

        assertEquals(held.toward, cue.toward)
    }

    @Test
    fun aCueBallInHandIsPutWhereAFingerCarriesItButNotPastTheLine() {
        show()
        compose.onNodeWithText("Top view").performClick()
        compose.mainClock.advanceTimeBy(1_000)

        val from = cueBallAt()
        drag(from, from + Offset(-0.1f, 0.05f))
        assertTrue("to the left and back: $cue", cue.at.x < -0.05 && cue.at.y < PoolTable.HEAD_STRING - 0.05)

        drag(cueBallAt(), Offset(0.4f, 0.2f))
        assertEquals(PoolTable.Reach.BEHIND_LINE.up, cue.at.y, 0.001)
    }

    /** Where the board shows it from above, in shares of it, which is how far across and down the table it is. */
    private fun cueBallAt(): Offset {
        val at = (match.snapshot(shooter).view.piles.single().pieces.first() as PoolCue).at
        var seen = Offset.Zero
        board.performTouchInput {
            val beside = 72.dp.toPx()
            val scale = minOf(height / 2 / PoolView.HALF_LONG, (width - beside) / 2 / PoolView.HALF_WIDE)
            seen = Offset(((width - beside) / 2 + at.x * scale).toFloat() / width, (height / 2 - at.y * scale).toFloat() / height)
        }

        return seen
    }

    @Test
    fun whoeverDoesNotShootOnlyLooks() {
        show(here = Seat(1 - shooter.index))
        drag(Offset(0.3f, 0.2f), Offset(0.5f, 0.2f))

        assertTrue(played.isEmpty())
        compose.onNodeWithText("Top view").performClick()
        assertTrue(compose.onAllNodesWithTag("pool stroke").fetchSemanticsNodes().isEmpty())
    }
}
