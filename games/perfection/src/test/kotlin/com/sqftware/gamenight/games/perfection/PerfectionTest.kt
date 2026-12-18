package com.sqftware.gamenight.games.perfection

import com.sqftware.gamenight.games.perfection.Perfection.fit
import com.sqftware.gamenight.games.perfection.Perfection.hole
import com.sqftware.gamenight.games.perfection.Perfection.spot
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.inHand
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfectionContractTest : GameContract<PerfectionState>(Perfection)

class PerfectionTest {
    private val ann = Seat(0)
    private val bea = Seat(1)

    private fun racing(players: Int = 2) = Perfection.start(players, Rules.DEFAULT, seed = 1).copy(phase = Phase.RACING)

    /** With the first [count] of the shapes that [seat] has left in their holes. */
    private fun PerfectionState.fitting(seat: Seat, count: Int = 1) = left(seat).take(count).fold(this) { state, shape -> Perfection.making(state, seat, fit(shape)) }

    private fun PerfectionState.seen(seat: Seat) = Perfection.view(this, seat).piles.associate { it.id to it.pieces.singleOrNull() }

    private fun PerfectionState.inHoles(seat: Seat) = seen(seat).let { seen -> Shape.entries.filter { seen[hole(it)] != null } }

    private fun PerfectionState.dial(seat: Seat = ann) = (seen(seat).values.first() as Panel).words

    /** With every shape that [seat] has left in its hole, which [took] them so long. */
    private fun PerfectionState.done(seat: Seat, took: Duration) = Perfection.clocked(fitting(seat, count = left(seat).size), seat, took)

    @Test
    fun theTimerStartsOnceEveryoneIsReady() {
        val annReady = Perfection.making(Perfection.start(2, Rules.DEFAULT, seed = 1), ann, Perfection.go)

        assertNull(Perfection.timer(annReady))
        assertEquals(emptyList<Move>(), Perfection.legalMoves(annReady, ann))
        assertEquals(60.seconds, Perfection.timer(Perfection.making(annReady, bea, Perfection.go)))
    }

    @Test
    fun everyoneHasTheSameTray() = assertEquals(racing().seen(ann), racing().seen(bea))

    @Test
    fun theShapesLieTippedOverAndTurnedUntilTheyArePicked() {
        val start = racing()
        val lying = start.lying.map { (shape, turn) -> shape to start.seen(ann)[spot(shape)] as Token }

        assertTrue(lying.map { (_, token) -> token.turn }.distinct().size > Shape.entries.size / 2)
        for ((shape, token) in lying) {
            assertNotEquals(shape.token.picture, token.picture)
            assertEquals(shape.token.copy(turn = token.turn), token.inHand)
        }
    }

    @Test
    fun aShapeGoesFromWhereItLiesToItsHoleOnTheTrayOfItsPlayerAlone() {
        val before = racing()
        val shape = before.left(ann).first()
        val fitted = before.fitting(ann)

        assertEquals(before.seen(ann) + mapOf(spot(shape) to null, hole(shape) to shape.token), fitted.seen(ann))
        assertEquals(before.seen(bea), fitted.seen(bea))
    }

    @Test
    fun anyShapeMayBeTriedInAnyEmptyHole() {
        val fitted = racing().fitting(ann)
        val left = fitted.left(ann)
        val tries = Perfection.tries(fitted, ann)

        assertEquals(left.flatMap { shape -> left.map { fit(shape, into = it) } }, tries.map { it.move })
        assertEquals("That doesn't fit", tries.first().run { refusal(move) })
    }

    @Test
    fun theFirstToFitThemAllWinsAndTheOthersPlayOnForThePlaces() {
        val last = racing().fitting(bea, count = 3).fitting(ann, count = Shape.entries.size - 1)
        val annDone = last.done(ann, took = 41.7.seconds)
        val allDone = annDone.done(bea, took = 52.seconds)

        assertTrue(Perfection.isContested(last))
        assertFalse(Perfection.isContested(racing()))
        assertNull(Perfection.outcome(annDone))
        assertEquals(emptyList<Move>(), Perfection.legalMoves(annDone, ann))
        assertEquals(Shape.entries.size - 3, Perfection.legalMoves(annDone, bea).size)
        assertEquals(Notice("fits them all in 41 seconds!", ann, Sound.CHEER), Perfection.view(annDone, bea).notice)
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bea)), mapOf(0 to "less time")), Perfection.outcome(allDone))
        assertEquals("${ann.named} wins in 41 seconds", Perfection.view(allDone, bea).notice?.text)
    }

    @Test
    fun theDialOfWhoeverIsDoneStopsAtTheirTimeWhileTheOthersRunOn() {
        val annDone = racing().done(ann, took = 41.7.seconds)

        assertEquals(listOf(false, true), listOf(ann, bea).map { Perfection.showsTimerTo(annDone, it) })
        assertEquals(listOf(null, 1_000), listOf(ann, bea).map { Perfection.view(annDone, it).ticks })
        assertEquals(60.seconds, Perfection.timer(annDone))
        assertEquals(listOf("41", "0"), listOf(ann, bea).map { annDone.dial(it) })
        assertEquals(listOf("41", "60"), listOf(ann, bea).map { Perfection.timeUp(annDone).dial(it) })
    }

    /** As in a game cut short, where the time from before counts as well as the minute after. */
    @Test
    fun aDialStopsAtTheEndOfItsScaleForLongerThanTheTimer() {
        val annDone = racing().done(ann, took = 70.seconds)

        assertEquals("60", annDone.dial())
        assertEquals(Notice("fits them all in 70 seconds!", ann, Sound.CHEER), Perfection.view(annDone, bea).notice)
    }

    @Test
    fun onlyThoseWithARivalAreToldHowManyTheyFittedFirst() {
        fun firsts(players: Int) = Perfection.results(racing(players), players, *seats(players).flatMap { seat -> Shape.entries.map { seat to fit(it) } }.toTypedArray()).line("Fitted first")

        assertNull(firsts(players = 1))
        assertEquals(listOf(Shape.entries.size, 0), firsts(players = 2))
    }

    @Test
    fun whenTimeRunsOutEveryShapePopsOutAndTheMostFittedWins() {
        val popped = Perfection.timeUp(racing(players = 3).fitting(bea, count = 4).fitting(ann, count = 2))

        assertEquals(outcomeOf(listOf(setOf(bea), setOf(ann), setOf(Seat(2)))), Perfection.outcome(popped))
        assertEquals(emptyList<Shape>(), popped.inHoles(bea))
        assertEquals("4", Perfection.view(popped, ann).facts.single { it.seats == setOf(bea) }.value)
        assertEquals("Pop! ${bea.named} wins with 4 fitted", Perfection.view(popped, ann).notice?.text)
        assertEquals("60", popped.dial())
    }

    @Test
    fun theTrayOfWhoeverIsDoneDoesNotPopAndTheyPlaceAheadOfTheRest() {
        val popped = Perfection.timeUp(racing(players = 3).fitting(bea, count = 4).done(ann, took = 50.seconds))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bea), setOf(Seat(2)))), Perfection.outcome(popped))
        assertEquals(Shape.entries, popped.inHoles(ann))
        assertEquals(emptyList<Shape>(), popped.inHoles(bea))
        assertEquals("Pop! ${ann.named} wins in 50 seconds", Perfection.view(popped, bea).notice?.text)
    }

    @Test
    fun onlyWhatWasFittedIsThrownAnywhereOnTheBoardAndTheRestStaysWhereItLay() {
        val before = racing().fitting(ann, count = 9)
        val after = Perfection.view(Perfection.timeUp(before), ann).piles.filter { it.pieces.singleOrNull() is Token }
        val (landed, lying) = after.partition { (it.place as PilePlace.Cell).turn != 0 }
        val places = landed.map { it.place as PilePlace.Cell }

        assertEquals(before.fitted[ann.index].map { it.token }.toSet(), landed.map { it.pieces.single() }.toSet())
        assertEquals(before.left(ann).map { spot(it) }.toSet(), lying.map { it.id }.toSet())
        assertTrue(Perfection.view(before, ann).piles.containsAll(lying))
        assertEquals(9, places.distinct().size)
        assertTrue(places.all { it.column + it.columns <= PrintedBoard.PERFECTION.columns && it.row + it.rows <= PrintedBoard.PERFECTION.rows })
    }
}
