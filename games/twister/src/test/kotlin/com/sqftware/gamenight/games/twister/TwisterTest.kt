package com.sqftware.gamenight.games.twister

import com.sqftware.gamenight.games.twister.Twister.way
import com.sqftware.gamenight.table.Contenders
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
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sharers
import com.sqftware.gamenight.table.wonBy
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TwisterTest : GameContract<TwisterState>(Twister) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cy = Seat(2)

    /** Mostly as players hold on, each landing the finger called, until one lets go now and then or time runs out. */
    override fun next(match: Match<TwisterState>, random: Random): Pair<Seat, Move>? {
        if (random.nextInt(40) == 0) return super.next(match, random)

        return match.seats.flatMap { seat -> match.snapshot(seat).moves.filter { it is Move.Touch && it.isDown }.map { seat to it } }.randomOrNull(random)
    }

    private val red = (0 until Mat.DOTS).filter { Mat.colorOf(it) == Dye.RED }
    private val empty = List(Mat.DOTS) { null }

    private fun rules(way: Mats) = Rules.DEFAULT.with(Twister.mats, way.ordinal)

    /** The call of [finger] on [dye] for those [called], with these fingers [held] where they are on the mat that everyone plays on. */
    private fun calling(called: Set<Seat>, finger: Finger, dye: Dye, vararg held: Pair<Int, Fingertip>, way: Mats = Mats.ONE, players: Int = 2) =
        TwisterState(way, Contenders(players), mapOf(null to List(Mat.DOTS, held.toMap()::get)), Spin(Call(finger, dye), degrees = 0), called, spins = called.first().index + 1, isSpinning = false, seed = 1)

    private fun calling(seat: Seat, finger: Finger, dye: Dye, vararg held: Pair<Int, Fingertip>) = calling(setOf(seat), finger, dye, *held)

    private fun TwisterState.pile(seat: Seat) = Twister.board(seat.takeIf { way == Mats.EACH })

    private fun TwisterState.touched(seat: Seat, dot: Int, isDown: Boolean = true) = Twister.making(this, seat, Move.Touch(pile(seat), dot, isDown))

    /** The dots [seat] may put a finger down on, or lift one from. */
    private fun TwisterState.dots(seat: Seat, isDown: Boolean = true) = Twister.legalMoves(this, seat).filterIsInstance<Move.Touch>().filter { it.isDown == isDown }.map { it.spot }

    private val TwisterState.mat get() = mats.values.single()

    @Test
    fun theArrowSpinsFirstAndThenTheCallStandsForTheFirstSeatWithItsClock() {
        val spinning = Twister.start(2, Rules.DEFAULT, seed = 1)
        val called = Twister.timeUp(spinning)
        val (finger, dye) = called.spin.call

        assertEquals(emptyList<Move>(), Twister.legalMoves(spinning, ann))
        assertNull(Twister.view(spinning, ann).notice)
        assertEquals(listOf(false, true), listOf(spinning, called).map(Twister::showsTimer))
        assertEquals(called.mat.free(dye), called.dots(ann))
        assertEquals(emptyList<Int>(), called.dots(bob))
        assertEquals("{0}: ${finger.name.lowercase()}, ${dye.name.lowercase()}", Twister.view(called, ann).notice?.text)
    }

    @Test
    fun theArrowComesToRestOnTheDotOfItsCallInTheQuarterOfItsFinger() {
        for (seed in 1L..40) {
            val (call, degrees) = spin(listOf(empty), seed, spins = 1)
            val quarter = listOf(Finger.MIDDLE, Finger.PINKY, Finger.RING, Finger.INDEX).indexOf(call.finger)
            val dot = listOf(Dye.RED, Dye.GREEN, Dye.YELLOW, Dye.BLUE).indexOf(call.dye)

            assertTrue("$call at $degrees", abs(degrees - 90 * quarter - 22.5 * (dot + 0.5)) <= 7.5)
        }
    }

    @Test
    fun aFingerPutDownStaysThereAndTheNextSpinIsForTheOtherSeat() {
        val after = calling(ann, Finger.RING, Dye.BLUE).touched(ann, 5)

        assertEquals(Fingertip(ann, Finger.RING), after.mat[5])
        assertEquals(setOf(bob), after.called)
        assertEquals(2, after.spins)
        assertTrue(after.isSpinning)
        assertEquals(listOf(5), after.dots(ann, isDown = false))
        assertEquals("and then Ann's again", setOf(ann), Twister.timeUp(after).run { touched(bob, dots(bob).first()) }.called)
    }

    @Test
    fun aFingerOnTheColorCalledAlreadyMovesToAnotherDotOfIt() {
        val index = Fingertip(ann, Finger.INDEX)
        val state = calling(ann, Finger.INDEX, Dye.RED, red[0] to index)

        val moved = state.touched(ann, red[1]).mat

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
        assertTrue((1L..60).none { spin(listOf(held), it, spins = 1).call.dye == Dye.RED })
    }

    @Test
    fun lettingGoOfAFingerNotCalledPutsItsPlayerOutWhoeverIsCalled() {
        val state = calling(ann, Finger.INDEX, Dye.GREEN, 0 to Fingertip(ann, Finger.MIDDLE), 1 to Fingertip(bob, Finger.RING))

        for ((seat, dot) in listOf(ann to 0, bob to 1)) {
            val out = state.touched(seat, dot, isDown = false)

            assertEquals(wonBy(setOf(seat.other)), Twister.outcome(out))
            assertNull(out.mat[dot])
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

    @Test
    fun onOnePhoneOnlyTwoPlayAndOnlyThere() {
        assertEquals(listOf(2), Twister.sharers())
        assertEquals(listOf(Mats.ONE, Mats.SHARED, Mats.SHARED, Mats.EACH), listOf(2, 3, 4, 5).map { Rules.DEFAULT.fitted(Twister.options, it).way })
        assertEquals(listOf(true, false, false), Mats.entries.map { Twister.isPlayedOnTheHost(rules(it)) })
    }

    @Test
    fun onASharedMatASpinCallsEveryoneAndTheFirstToADotHasIt() {
        val called = Twister.timeUp(Twister.start(3, rules(Mats.SHARED), seed = 1))
        val dot = called.dots(ann).first()

        val taken = called.touched(ann, dot)

        assertEquals(seats(3).toSet(), called.called)
        assertEquals(setOf(bob, cy), taken.called)
        assertFalse(dot in taken.dots(bob))
        assertEquals("the call still stands", listOf(called.spins, false), listOf(taken.spins, taken.isSpinning))
        assertEquals(listOf("Waiting on {1} and {2}", ""), listOf(ann, bob).map { Twister.view(taken, it).ask })
        assertEquals("a finger that has landed is held", listOf(dot), taken.dots(ann, isDown = false))

        val all = listOf(bob, cy).fold(taken) { state, seat -> state.touched(seat, state.dots(seat).first()) }
        assertEquals(called.spins + 1, all.spins)
        assertEquals(seats(3).toSet(), all.called)
    }

    @Test
    fun onceEveryDotOfTheColorIsCoveredTheArrowIsSpunAgainForWhoeverIsLeft() {
        val covered = red.take(5).zip(Finger.entries.map { Fingertip(cy, it) } + Fingertip(bob, Finger.INDEX)).toTypedArray()
        val state = calling(setOf(ann, bob), Finger.RING, Dye.RED, *covered, 1 to Fingertip(bob, Finger.RING), way = Mats.SHARED, players = 3)

        val after = state.touched(ann, red.last())

        assertTrue(after.isSpinning)
        assertEquals(seats(3).toSet(), after.contenders.stillIn)
        assertNull("lifted to land, so held no longer", after.mat[1])
        assertEquals(Fingertip(bob, Finger.INDEX), after.mat[red[4]])
    }

    @Test
    fun whoeverGoesOutLeavesTheMatToTheOthersUntilOneIsLeft() {
        val held = arrayOf(0 to Fingertip(ann, Finger.MIDDLE), 1 to Fingertip(bob, Finger.RING), 2 to Fingertip(cy, Finger.RING), 6 to Fingertip(cy, Finger.PINKY))
        val state = calling(setOf(ann, bob), Finger.INDEX, Dye.GREEN, *held, way = Mats.SHARED, players = 3)

        val two = state.touched(cy, 2, isDown = false)
        assertEquals(listOf(null, null), listOf(two.mat[2], two.mat[6]))
        assertNull(Twister.outcome(two))
        assertEquals("let go!", Twister.view(two, ann).notice?.text)
        assertEquals(false, (Twister.view(two, ann).piles.single().pieces.single() as Mat).isPlayedBy(cy))

        assertEquals(listOf(setOf(bob), setOf(ann), setOf(cy)), Twister.outcome(two.touched(ann, 0, isDown = false))?.places)
    }

    @Test
    fun thoseWhoRunOutOfTimeTogetherShareAPlace() {
        val state = calling(setOf(bob, cy), Finger.INDEX, Dye.GREEN, 0 to Fingertip(ann, Finger.MIDDLE), way = Mats.SHARED, players = 3)
        val nobody = calling(seats(3).toSet(), Finger.INDEX, Dye.GREEN, way = Mats.SHARED, players = 3)

        val out = Twister.timeUp(state)

        assertEquals("{1} and {2} ran out of time", Twister.view(out, ann).notice?.text)
        assertEquals(listOf(setOf(ann), setOf(bob, cy)), Twister.outcome(out)?.places)
        assertEquals("a tie for first", listOf(seats(3).toSet()), Twister.outcome(Twister.timeUp(nobody))?.places)
    }

    @Test
    fun withAMatEachNobodyTakesAnothersDot() {
        val called = Twister.timeUp(Twister.start(5, rules(Mats.EACH), seed = 1))
        val dot = called.dots(ann).first()

        val after = called.touched(ann, dot)
        val piles = Twister.view(after, bob).piles

        assertTrue(dot in after.dots(bob))
        assertEquals(seats(5).map(Twister::board), piles.map { it.id })
        assertEquals(listOf(emptySet(), setOf(bob)), piles.take(2).map { (it.pieces.single() as Mat).landing })
        assertEquals("the mat of one who is out stays, empty", listOf(ann), Twister.view(after.touched(ann, dot, isDown = false), bob).piles.map { it.pieces.single() as Mat }.zip(seats(5)).filterNot { (mat, seat) -> mat.isPlayedBy(seat) }.map { it.second })
    }

    @Test
    fun aFingerLandedOnPhonesApartGoesStaleForNothingAnotherDoes() {
        val match = Match.start(Twister, 3, rules(Mats.SHARED), seed = 1).timeUp()
        val (dot, other) = match.state.dots(ann)

        val first = checkNotNull(match.play(bob, Move.Touch(Twister.board(), dot), seen = match.version))

        assertTrue(match.isRace)
        assertNull("Bob has it", first.play(ann, Move.Touch(Twister.board(), dot), seen = match.version))
        assertEquals(Fingertip(ann, match.state.spin.call.finger), first.play(ann, Move.Touch(Twister.board(), other), seen = match.version)?.state?.mat?.get(other))
    }
}
