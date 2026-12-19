package com.sqftware.gamenight.games.twister

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Finger
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.Mat.Call
import com.sqftware.gamenight.table.Mat.Fingertip
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.wonBy
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TwisterTest : GameContract<TwisterState>(Twister) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    /** Mostly as players hold on, each landing the finger called, until one lets go now and then or time runs out. */
    override fun next(match: Match<TwisterState>, random: Random): Pair<Seat, Move>? {
        if (random.nextInt(40) == 0) return super.next(match, random)

        val seat = match.toAct.singleOrNull() ?: return null
        return match.snapshot(seat).moves.filter { it is Move.Touch && it.isDown }.randomOrNull(random)?.let { seat to it }
    }

    private val red = (0 until Mat.DOTS).filter { Mat.colorOf(it) == Dye.RED }

    /** Called for [seat] to put [finger] on [dye], with these fingers [held] where they are. */
    private fun calling(seat: Seat, finger: Finger, dye: Dye, vararg held: Pair<Int, Fingertip>) =
        TwisterState(Mat(List(Mat.DOTS) { dot -> held.toMap()[dot] }, seat, Call(finger, dye), degrees = 0), spins = 3, isSpinning = false, seed = 1)

    private fun TwisterState.touched(seat: Seat, dot: Int, isDown: Boolean = true) = Twister.making(this, seat, Move.Touch(Twister.board, dot, isDown))

    /** The dots [seat] may put a finger down on, or lift one from. */
    private fun TwisterState.dots(seat: Seat, isDown: Boolean = true) = Twister.legalMoves(this, seat).filterIsInstance<Move.Touch>().filter { it.isDown == isDown }.map { it.spot }

    @Test
    fun theArrowSpinsFirstAndThenTheCallStandsForTheFirstSeatWithItsClock() {
        val spinning = Twister.start(2, Rules.DEFAULT, seed = 1)
        val called = Twister.timeUp(spinning)

        assertEquals(emptyList<Move>(), Twister.legalMoves(spinning, ann))
        assertNull(Twister.view(spinning, ann).notice)
        assertEquals(listOf(false, true), listOf(spinning, called).map(Twister::showsTimer))
        assertEquals(called.mat.held.free(called.mat.call.dye), called.dots(ann))
        assertEquals(emptyList<Int>(), called.dots(bob))
        assertEquals("{0}: ${called.mat.call.finger.name.lowercase()}, ${called.mat.call.dye.name.lowercase()}", Twister.view(called, ann).notice?.text)
    }

    @Test
    fun theArrowComesToRestOnTheDotOfItsCallInTheQuarterOfItsFinger() {
        for (seed in 1L..40) {
            val (_, _, call, degrees) = spin(List(Mat.DOTS) { null }, ann, seed, spins = 1)
            val quarter = listOf(Finger.MIDDLE, Finger.PINKY, Finger.RING, Finger.INDEX).indexOf(call.finger)
            val dot = listOf(Dye.RED, Dye.GREEN, Dye.YELLOW, Dye.BLUE).indexOf(call.dye)

            assertTrue("$call at $degrees", abs(degrees - 90 * quarter - 22.5 * (dot + 0.5)) <= 7.5)
        }
    }

    @Test
    fun aFingerPutDownStaysThereAndTheNextSpinIsForTheOtherSeat() {
        val after = calling(ann, Finger.RING, Dye.BLUE).touched(ann, 5)

        assertEquals(Fingertip(ann, Finger.RING), after.mat.held[5])
        assertEquals(bob, after.mat.turn)
        assertEquals(4, after.spins)
        assertTrue(after.isSpinning)
        assertEquals(listOf(5), after.dots(ann, isDown = false))
    }

    @Test
    fun aFingerOnTheColorCalledAlreadyMovesToAnotherDotOfIt() {
        val index = Fingertip(ann, Finger.INDEX)
        val state = calling(ann, Finger.INDEX, Dye.RED, red[0] to index)

        val moved = state.touched(ann, red[1]).mat.held

        assertEquals(red - red[0], state.dots(ann))
        assertEquals(listOf(null, index), listOf(moved[red[0]], moved[red[1]]))
    }

    @Test
    fun aDotTakesOneFinger() {
        val state = calling(bob, Finger.PINKY, Dye.RED, red[0] to Fingertip(ann, Finger.INDEX), red[3] to Fingertip(bob, Finger.MIDDLE))

        assertEquals(red - red[0] - red[3], state.dots(bob))
    }

    @Test
    fun theArrowIsSpunAgainUntilItStopsOnAColorWithADotFree() {
        val covering = Finger.entries.map { Fingertip(ann, it) } + listOf(Finger.INDEX, Finger.MIDDLE).map { Fingertip(bob, it) }
        val held = List(Mat.DOTS) { dot -> red.indexOf(dot).takeIf { it >= 0 }?.let(covering::get) }
        assertTrue((1L..60).none { spin(held, bob, it, spins = 1).call.dye == Dye.RED })
    }

    @Test
    fun lettingGoOfAFingerNotCalledPutsItsPlayerOutWhoeverIsCalled() {
        val state = calling(ann, Finger.INDEX, Dye.GREEN, 0 to Fingertip(ann, Finger.MIDDLE), 1 to Fingertip(bob, Finger.RING))

        for ((seat, dot) in listOf(ann to 0, bob to 1)) {
            val out = state.touched(seat, dot, isDown = false)

            assertEquals(wonBy(setOf(seat.other)), Twister.outcome(out))
            assertNull(out.mat.held[dot])
            assertEquals("let go!", Twister.view(out, ann).notice?.text)
        }
    }

    @Test
    fun theFingerCalledLetsGoFreelyEvenAsTheArrowComesToRest() {
        val held = calling(ann, Finger.INDEX, Dye.GREEN, 0 to Fingertip(ann, Finger.INDEX), 1 to Fingertip(ann, Finger.MIDDLE), 2 to Fingertip(bob, Finger.INDEX))

        for (state in listOf(held, held.copy(isSpinning = true))) {
            assertEquals(listOf(1), state.dots(ann, isDown = false))
            assertEquals(listOf(2), state.dots(bob, isDown = false))
        }
    }

    @Test
    fun runningOutOfTimePutsThePlayerCalledOut() {
        val out = Twister.timeUp(calling(bob, Finger.PINKY, Dye.YELLOW))

        assertEquals(wonBy(setOf(ann)), Twister.outcome(out))
        assertEquals("ran out of time", Twister.view(out, ann).notice?.text)
    }
}
