package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Finger
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.Mat.Call
import com.sqftware.gamenight.table.Mat.Fingertip
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Test

class GripsTest {
    private val board = PileId("board")
    private val ann = Seat(0)
    private val bea = Seat(1)

    // A dot is at (its number, 0), and a finger is on it within a half, and still on it within one
    private val dots = object : Dots {
        override fun under(at: Offset) = at.x.toInt().takeIf { kotlin.math.abs(at.x - it) < 0.5f && at.y == 0f }

        override fun isOn(at: Offset, spot: Int) = kotlin.math.abs(at.x - spot) < 1f && at.y == 0f
    }
    private val grips = Grips(board, dots, slop = 0.15f)

    private fun on(dot: Int) = Offset(dot.toFloat(), 0f)

    private fun mat(vararg held: Pair<Int, Fingertip>, turn: Seat = ann, call: Call = Call(Finger.RING, Dye.GREEN)) =
        Mat(List(Mat.DOTS) { dot -> held.toMap()[dot] }, turn, call, degrees = 0)

    /** What every seat may make on [mat]: the dots of its color that are free for the seat whose turn it is, and letting go of any of its own but that one. */
    private fun live(mat: Mat, isCalled: Boolean): Map<Seat, List<Move>> = listOf(ann, bea).associateWith { seat ->
        val downs = if (isCalled && seat == mat.turn) mat.held.indices.filter { Mat.colorOf(it) == mat.call.dye && mat.held[it] == null }.map { Move.Touch(board, it) } else emptyList()
        val lifts = mat.held.indices.filter { mat.held[it]?.seat == seat && mat.held[it] != mat.called }.map { Move.Touch(board, it, isDown = false) }
        downs + lifts
    }

    private fun moves(mat: Mat, now: Long, isCalled: Boolean = true) = grips.moves(mat, live(mat, isCalled), now)

    private val green = 3
    private val otherGreen = 7
    private val lastGreen = 11

    @Test
    fun aFingerThatComesDownOnAFreeDotOfTheColorCalledIsThatFinger() {
        val mat = mat()
        moves(mat, now = 0)
        grips.down(1, on(green), now = 10)

        assertEquals(listOf(ann to Move.Touch(board, green)), moves(mat, now = 10))
        assertEquals("made once on one mat", emptyList<Any>(), moves(mat, now = 20))
    }

    @Test
    fun aFingerPutDownAsTheArrowSpinsCountsOnceTheCallStands() {
        val mat = mat()
        moves(mat, now = 0, isCalled = false)
        grips.down(1, on(green), now = 5)

        assertEquals(emptyList<Any>(), moves(mat, now = 5, isCalled = false))
        assertEquals(listOf(ann to Move.Touch(board, green)), moves(mat, now = 10))
    }

    @Test
    fun aPointerAlreadyDownBeforeTheArrowWasSpunCountsForNothing() {
        grips.down(1, on(green), now = 0)
        moves(mat(), now = 5, isCalled = false)

        assertEquals(emptyList<Any>(), moves(mat(), now = 10))
    }

    @Test
    fun aMoveIsMadeAgainOnceWhatCanBeMadeChangesSinceItMayHaveBeenTooLate() {
        val mat = mat(0 to Fingertip(bea, Finger.PINKY))
        moves(mat, now = 0, isCalled = false)
        grips.down(1, on(0), now = 0)
        moves(mat, now = 0, isCalled = false)
        grips.up(listOf(1), now = 10)
        val lift = listOf(bea to Move.Touch(board, 0, isDown = false))

        assertEquals(lift, moves(mat, now = 10, isCalled = false))
        assertEquals(lift, moves(mat, now = 20))
    }

    @Test
    fun liftingAFingerNotCalledLetsGoAndTheOneCalledMayMove() {
        val annsIndex = Fingertip(ann, Finger.INDEX)
        val annsRing = Fingertip(ann, Finger.RING)
        val mat = mat(0 to annsIndex, 1 to annsRing, 2 to Fingertip(bea, Finger.INDEX))
        moves(mat, now = 0)
        grips.down(1, on(0), now = 0)
        grips.down(2, on(1), now = 0)
        grips.down(3, on(2), now = 0)
        moves(mat, now = 0)

        grips.up(listOf(2), now = 50)
        assertEquals("the ring is called", emptyList<Any>(), moves(mat, now = 50))

        grips.up(listOf(3), now = 60)
        assertEquals(listOf(bea to Move.Touch(board, 2, isDown = false)), moves(mat, now = 60))
    }

    @Test
    fun aFingerSlidOffItsDotHasLetGo() {
        val mat = mat(0 to Fingertip(bea, Finger.PINKY))
        moves(mat, now = 0)
        grips.down(1, on(0), now = 0)
        moves(mat, now = 0)

        grips.moved(1, Offset(0.7f, 0f), now = 10)
        assertEquals("still on it", emptyList<Any>(), moves(mat, now = 10))
        grips.moved(1, Offset(1.5f, 0f), now = 20)
        assertEquals(listOf(bea to Move.Touch(board, 0, isDown = false)), moves(mat, now = 20))
    }

    @Test
    fun theCalledFingerCountsOnlyOnceItLeavesItsDotOrSlidesToAFreeOne() {
        val ring = Fingertip(ann, Finger.RING)
        val mat = mat(green to ring)
        moves(mat, now = 0)
        grips.down(1, on(green), now = 0)
        moves(mat, now = 0)

        grips.down(2, on(otherGreen), now = 10)
        assertEquals("not while the ring is still down", emptyList<Any>(), moves(mat, now = 10))

        grips.moved(1, on(otherGreen), now = 20)
        assertEquals("not before it stops there", emptyList<Any>(), moves(mat, now = 20))
        assertEquals(20 + Grips.STOP, grips.due)
        assertEquals(listOf(ann to Move.Touch(board, otherGreen)), moves(mat, now = 20 + Grips.STOP))
    }

    /** Slides the only pointer from short of [otherGreen] slowly over it, and then on to [lastGreen], and says it lands only there. */
    private fun slidesOverOneGreenToTheNext(mat: Mat) {
        for ((step, at) in listOf(6.6f, 7f, 7.2f, 7.4f, 9f, 11f).withIndex()) {
            val now = 1_000 + step * 100L
            grips.moved(1, Offset(at, 0f), now)
            assertEquals("crossing at $at", emptyList<Any>(), moves(mat, now))
        }
        grips.moved(1, Offset(11.1f, 0f), now = 1_600)

        assertEquals("it rolls a little even as it rests", listOf(ann to Move.Touch(board, lastGreen)), moves(mat, now = 1_500 + Grips.STOP))
    }

    @Test
    fun theCalledFingerLandsWhereItStopsAndNotOnAnotherDotOfItsColorOnTheWay() {
        val mat = mat(green to Fingertip(ann, Finger.RING))
        moves(mat, now = 0)
        grips.down(1, on(green), now = 0)
        moves(mat, now = 0)

        slidesOverOneGreenToTheNext(mat)
    }

    @Test
    fun aFingerThatComesDownShortOfItsDotLandsWhereItStopsToo() {
        val mat = mat()
        moves(mat, now = 0)
        grips.down(1, on(5), now = 10)
        moves(mat, now = 10)

        slidesOverOneGreenToTheNext(mat)
    }

    @Test
    fun theCalledFingerMayLeaveItsDotWhileTheArrowStillTurns() {
        val mat = mat(0 to Fingertip(ann, Finger.RING))
        moves(mat, now = 0, isCalled = false)
        grips.down(1, on(0), now = 0)
        moves(mat, now = 0, isCalled = false)

        grips.up(listOf(1), now = 10)
        assertEquals(emptyList<Any>(), moves(mat, now = 10, isCalled = false))
        grips.down(2, on(green), now = 20)
        assertEquals("not before the call stands", emptyList<Any>(), moves(mat, now = 20, isCalled = false))
        assertEquals(listOf(ann to Move.Touch(board, green)), moves(mat, now = 30))
    }

    @Test
    fun aFingerOnTheMatWithNoPointerHereHasAWhileToBePutBack() {
        val mat = mat(0 to Fingertip(bea, Finger.INDEX), 1 to Fingertip(bea, Finger.MIDDLE))
        assertEquals(emptyList<Any>(), moves(mat, now = 0))

        grips.down(1, on(0), now = 1_000)
        assertEquals(emptyList<Any>(), moves(mat, now = 1_000))
        assertEquals("the middle finger never came back", listOf(bea to Move.Touch(board, 1, isDown = false)), moves(mat, now = Grips.GRACE))
    }

    @Test
    fun fingersAllLetGoAtOnceAreTakenBySomethingElseAndHaveAWhileToComeBack() {
        val mat = mat(0 to Fingertip(bea, Finger.INDEX), 1 to Fingertip(bea, Finger.MIDDLE))
        moves(mat, now = 0)
        grips.down(1, on(0), now = 0)
        grips.down(2, on(1), now = 0)
        moves(mat, now = 0)

        grips.up(listOf(1, 2), now = 100)
        assertEquals(emptyList<Any>(), moves(mat, now = 100))
        grips.down(3, on(0), now = 200)
        grips.down(4, on(1), now = 200)
        assertEquals(emptyList<Any>(), moves(mat, now = 100 + Grips.GRACE))
    }
}
