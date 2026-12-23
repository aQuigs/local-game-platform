package com.sqftware.gamenight.games.thinice

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TissueHoop
import com.sqftware.gamenight.table.TissueHoop.Companion.ALL
import com.sqftware.gamenight.table.TissueHoop.Companion.fine
import com.sqftware.gamenight.table.Tweezers
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.sensibleMove
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.system.measureNanoTime
import kotlin.system.measureTimeMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** As films of the toy have a turn: about two seconds from one set-down to the next. */
private const val TURN = 30

private const val MINUTE = 60_000 / TICK_MILLIS

/** Over the base, as only a marble still on the tissue is. */
private const val HIGH = 500

class ThinIceTest : GameContract<ThinIceState>(ThinIce) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cy = Seat(2)

    // With eight seats, a game is some twenty tissues of hundreds of ticks
    override val seeds = 1L..2L

    /** Tweezers that are offered are yet to be moved. */
    override fun choose(snapshot: Snapshot, random: Random) = snapshot.sensibleMove(random)

    private fun game(players: Int = 3, seed: Long = 1) = ThinIce.start(players, Rules.DEFAULT, seed).copy(tweezers = Tweezers(ann))

    private fun ThinIceState.passed(to: Seat): ThinIceState = ThinIce.choices(this, holds).single { it.move == Move.Point(to) }.let { it.effect(it.move) }

    /** Where a hand sets the marble of that number down at random, within so far of the middle. */
    private fun spot(random: Random, within: Double = 6.5) = Vector(within * sqrt(random.nextDouble()), 0.0).spun(2 * PI * random.nextDouble())

    @Test
    fun theTweezersArePassedOnlyOnceTheMarbleIsDownAndItsPressIsOverHoweverHardItWasDropped() {
        val down = game().setDown(0)
        val hard = game().setDown(0, drop = Tweezers.HARD)

        assertTrue(ThinIce.choices(game(), ann).single().move is Move.Hold)
        assertEquals(emptyList<Move>(), ThinIce.choices(down, ann).map { it.move })
        assertEquals(listOf(Move.Point(bob), Move.Point(cy)), ThinIce.choices(down.waited(3), ann).map { it.move })
        assertEquals(Tweezers(bob, grips = 1), down.waited(3).passed(bob).tweezers)
        assertEquals(emptyList<Move>(), ThinIce.choices(hard.waited(3), ann).map { it.move })
        assertEquals(2, ThinIce.choices(hard.waited(5), ann).size)
    }

    @Test
    fun aTapThatLiftsAMarbleWhereItLayOrALetGoAnywhereOffTheTissuePutsTheMarbleBack() {
        val gripped = game().tweezers.gripping(40)

        for (letGo in listOf(gripped.copy(z = 1800, drop = 0), gripped.copy(x = fine(9.5), y = 0, z = 1800, drop = 0), gripped.copy(x = 0, y = fine(-37.0), z = 1800, drop = 0), gripped.copy(x = Int.MAX_VALUE, y = Int.MIN_VALUE, drop = 0))) {
            val back = game().hold(gripped).hold(letGo)

            assertEquals(Tweezers(ann, grips = 1), back.tweezers)
            assertTrue(back.paper.isInWater(40))
            assertEquals(1, back.setDown(40).laid.numbers.size)
        }
    }

    @Test
    fun aNewGripWhileCarryingAsAfterALetGoThatNeverCamePutsTheCarriedMarbleBack() {
        val carrying = game().hold(game().tweezers.gripping(40))
        val again = carrying.hold(carrying.tweezers.gripping(41))

        assertEquals(41, again.tweezers.marble)
        assertEquals(2, again.tweezers.grips)
        assertEquals(setOf(41), again.setDown(41).laid.numbers)
    }

    @Test
    fun aGameResumedWhileAMarbleWasCarriedPutsItBackAndTakesTheNextGrip() {
        val carrying = game().hold(game().tweezers.gripping(40))
        val resumed = ThinIce.resumed(carrying)

        assertEquals(Tweezers(ann, grips = 1), resumed.tweezers)
        assertEquals(setOf(40), resumed.setDown(40).laid.numbers)
        assertEquals(game().setDown(0), ThinIce.resumed(game().setDown(0)))
    }

    @Test
    fun aForgedReportIsRefused() {
        val carrying = game().hold(game().tweezers.gripping(40))
        val down = game().setDown(0)
        val forged = listOf(
            game() to game().tweezers.gripping(40).copy(marble = ALL),
            game() to game().tweezers.gripping(40).copy(marble = -1),
            game() to game().tweezers.gripping(40).copy(marble = 999, drop = 0),
            game() to game().tweezers.gripping(40).copy(grips = 5),
            down.waited(3).passed(bob) to Tweezers(bob, marble = 0, grips = 2),
            carrying to carrying.tweezers.copy(x = Int.MAX_VALUE),
            carrying to carrying.tweezers.copy(y = Int.MIN_VALUE),
            carrying to carrying.tweezers.copy(z = -1),
            carrying to carrying.tweezers.copy(drop = Tweezers.HARD + 1),
            carrying to carrying.tweezers.copy(drop = -1),
            carrying to carrying.tweezers.copy(marble = 41),
            carrying to carrying.tweezers.copy(seat = bob),
        )

        for ((state, held) in forged) assertEquals("$held", state, state.hold(held))
    }

    @Test
    fun whoeverHoldsTheTweezersAsTheTissueTearsGetsALetterAndStartsTheNext() {
        val torn = tornOn(game(), ann)
        val fresh = ThinIce.onward(torn.waited(100))

        assertEquals(listOf(1, 0, 0), torn.letters)
        assertNotNull(fresh)
        assertEquals(ann, fresh!!.holds)
        assertEquals(1, fresh.tissue)
        assertEquals(TissueHoop.ALL, (0 until TissueHoop.ALL).count { fresh.paper.isInWater(it) })
    }

    @Test
    fun aTearUnderAMarbleBeingCarriedPutsDownTheTweezersAndTheMarbleBackInTheWater() {
        val tearing = beforeTearing(game())
        val carrying = tearing.copy(tweezers = Tweezers(bob, 0, 0, 2000, ALL - 1, grips = 7))
        val torn = ThinIce.timeUp(carrying)

        assertEquals(listOf(0, 1, 0), torn.letters)
        assertEquals(Tweezers(bob, grips = 7), torn.tweezers)
        assertTrue(torn.paper.isInWater(ALL - 1))
    }

    @Test
    fun eachSeatIsToldTheLettersOfIceItHasOrThatItIsOut() {
        val facts = ThinIce.view(game().copy(letters = listOf(2, 3, 0), out = listOf(bob)), cy).facts

        assertEquals(listOf("Letters" to "I C", "Out" to ""), facts.map { it.label to it.value })
        assertEquals(listOf(setOf(ann), setOf(bob)), facts.map { it.seats })
    }

    @Test
    fun aSeatThatSpellsIceIsOutAndNeverPassedToAndTheLastLeftWins() {
        val out = tornOn(game().copy(letters = listOf(2, 0, 0)), ann).waited(100)
        val next = ThinIce.onward(out)!!

        assertEquals(listOf(ann), out.out)
        assertEquals(bob, next.holds)
        assertEquals(listOf(Move.Point(cy)), ThinIce.choices(next.setDown(0).waited(3), bob).map { it.move })

        val over = tornOn(next.copy(letters = listOf(3, 0, 2), out = listOf(ann), tweezers = Tweezers(cy)), cy).waited(100)
        assertEquals(listOf(setOf(bob), setOf(cy), setOf(ann)), ThinIce.outcome(over)?.places)
    }

    /** Set-downs in the middle by that seat, so hard, one after another, until the tissue tears under its next tick. */
    private fun beforeTearing(state: ThinIceState, seat: Seat = state.holds, drop: Int = Tweezers.HARD): ThinIceState {
        var at = state.copy(tweezers = state.tweezers.laidDown(seat))
        for (number in 0 until TissueHoop.ALL) {
            at = at.copy(tweezers = at.tweezers.laidDown()).setDown(number, Vector(0.3 * (number % 3), 0.0), drop)
            repeat(TURN) { if (at.laid.at(at.ticks + 1).isTorn) return at else if (!at.isStill) at = ThinIce.timeUp(at) }
        }
        throw AssertionError("It never tore")
    }

    private fun tornOn(state: ThinIceState, seat: Seat) = ThinIce.timeUp(beforeTearing(state, seat))

    @Test
    fun aSetDownIsLaidWhenItComesSoThatWhatComesOfItIsAsFarFromItHoweverSlowItsLine() {
        val passed = (0 until 10).fold(game()) { state, number -> state.setDown(number, spot(Random(number))).waited(TURN).passed(if (state.holds == ann) bob else ann) }
        val late = passed.waited(6)
        val down = late.setDown(10)

        assertEquals(late.tick, down.tick)
        assertEquals(late.laid, down.laid.before)
        assertEquals(late.ticks, down.laid.after)
    }

    @Test
    fun aTearIsADeadlineOnlyWhileItsHolderCouldPass() {
        val tearing = listOf(0, Tweezers.HARD).flatMap { drop -> (1L..4L).map { beforeTearing(game(seed = it), drop = drop) } }

        for (each in tearing) assertEquals(!each.isPressing, ThinIce.isDeadline(each))
        assertTrue(tearing.any { ThinIce.isDeadline(it) })
        assertFalse(ThinIce.isDeadline(game().setDown(0, drop = Tweezers.HARD)))
        assertFalse(ThinIce.isDeadline(tearing.first().run { copy(tweezers = tweezers.laidDown()) }))
    }

    @Test
    fun theTissueWaitsForWhoeverIsPassedTheTweezersToSeeThemSoASlowLineHasItNoLongerUnderItsMarble() {
        val passed = game().setDown(0).waited(3).passed(bob)

        assertTrue(ThinIce.isDeadline(passed))
        assertTrue(ThinIce.isDeadline(passed.hold(passed.tweezers.gripping(1))))
        assertFalse(ThinIce.isDeadline(ThinIce.timeUp(passed)))
    }

    /** Whether by a press or by itself long after one: the paper goes on until the slit has run, though its marbles hardly moved as it started. */
    @Test
    fun aTearRunsUntilTheMarblesFallThroughHoweverGentlyItStarts() {
        val left = (1L..40L).associateWith { seed ->
            val random = Random(seed)
            var paper = Paper.fresh(seed, 0)
            while (!paper.isTorn) {
                spot(random).let { paper = paper.placed(paper.placed, fine(it.x), fine(it.y), random.nextInt(300)) }
                repeat(TURN) { if (!paper.isTorn) paper = paper.ticked() }
            }
            val torn = generateSequence(paper) { it.ticked() }.take(MINUTE).first { it.isStill }

            torn.hoop.marbles.count { it.z > HIGH } to torn.placed
        }

        assertTrue("$left", left.values.all { (over, all) -> over < all / 2 })
    }

    @Test
    fun aMarbleSetDownTouchingAnotherKnocksItAsHardAsItWasDroppedAndOneApartIsSilent() {
        val one = Paper.fresh(1, 0).placed(0, 0, 0, 0).ticked(TURN)
        fun knocks(x: Double, drop: Int) = one.placed(1, fine(x), 0, drop).hoop.knocks

        assertEquals(listOf(TissueHoop.Hit(0, 100)), knocks(2 * TissueHoop.MARBLE, Tweezers.HARD))
        assertEquals(listOf(TissueHoop.Hit(0, 17)), knocks(2 * TissueHoop.MARBLE, 0))
        assertEquals(emptyList<TissueHoop.Hit>(), knocks(4.0, Tweezers.HARD))
    }

    @Test
    fun aTissueLeftAloneSoonLiesStillAndStopsTicking() {
        val down = (0 until 12).fold(game()) { state, number -> state.setDown(number, spot(Random(number))).waited(TURN).passed(if (state.holds == ann) bob else ann) }
        val ticks = generateSequence(down) { ThinIce.timeUp(it) }.take(MINUTE).takeWhile { !it.isStill }.count()

        assertTrue("$ticks", ticks < MINUTE)
        assertNull(ThinIce.timer(down.waited(MINUTE)))
    }

    @Test
    fun aTissueLongAfterItWasLaidIsWorkedOutFromCloseByEvenOnceOthersHaveBeenSince() {
        val long = (1..2_000).fold(game().setDown(0).waited(3).passed(bob)) { state, _ -> ThinIce.timeUp(state) }
        (1..20).fold(game(seed = 2).setDown(0)) { state, _ -> ThinIce.timeUp(state) }
        val millis = measureTimeMillis { ThinIce.timeUp(long).paper.hoop }
        val setDown = measureTimeMillis { long.setDown(1).paper.hoop }

        assertTrue("$millis, $setDown", millis + setDown < 100)
    }

    @Test
    fun aChannelThatRunsDryGetsAFreshTissueWithNoLetter() {
        val dry = game().copy(laid = (0 until TissueHoop.ALL).fold(Laid(1, 0)) { laid, number -> Laid(1, 0, laid, 0, number, 0, 0, 0) }, ticks = 0, isStill = true)

        assertTrue(dry.isDry)
        assertEquals(emptyList<Move>(), ThinIce.choices(dry, ann).map { it.move })
        assertEquals(listOf(0, 0, 0), ThinIce.onward(dry)?.letters)
        assertEquals(ann, ThinIce.onward(dry)?.holds)
    }

    @Test
    fun aGentleSetDownHoldsWhereAHardOneTears() {
        assertNull(soaked().played(gently = true).tornAt)
        assertNotNull(soaked().played(gently = false).tornAt)
    }

    @Test
    fun aTissueIsToldByHowItWasLaidAndNothingOfWhereItIsKept() {
        val told = game().setDown(0).waited(3).passed(bob).setDown(1).toString()

        assertTrue(told, "Laid(" !in told && "@" !in told && told.length < 400)
    }

    @Test
    fun theClosestEscapeIsHowLongBeforeTheTearItsSeatPassedTheTweezers() {
        val start = soaked().copy(letters = listOf(2, 2))
        val (first, second) = start.holds to Seat(1 - start.holds.index)
        var match = ThinIce.matchFrom(start, 2)
        fun play(seat: Seat, move: Move) {
            match = checkNotNull(match.play(seat, move, match.version)) { "$seat cannot make $move" }
        }
        fun setDown(number: Int, drop: Int) {
            val gripped = match.state.tweezers.gripping(number)
            play(gripped.seat, Move.Hold(ThinIce.board, gripped))
            play(gripped.seat, Move.Hold(ThinIce.board, gripped.copy(x = 50, y = 50, z = 1800, drop = drop)))
        }

        setDown(ON_IT, drop = 0)
        repeat(3) { match = match.timeUp() }
        play(first, Move.Point(second))
        val passedAt = match.state.tick
        setDown(ON_IT + 1, drop = Tweezers.HARD)
        while (match.outcome == null) match = match.onward ?: match.timeUp()

        val escaped = (match.state.tornAt!! - passedAt) * TICK_MILLIS
        assertEquals(listOf(escaped, null).let { if (first.index == 0) it else it.reversed() }, match.results()?.line("Closest escape"))
    }

    @Test
    fun theTissueTearsAfterTwentyThreeToTwentyNineMarblesSetDownGentlyAtTheFilmsPace() {
        val counts = (1L..60L).map { seed ->
            val random = Random(seed)
            var paper = Paper.fresh(seed, 0)
            while (!paper.isTorn && paper.placed < TissueHoop.ALL) spot(random).let { paper = paper.placed(paper.placed, fine(it.x), fine(it.y), random.nextInt(300)).ticked(TURN) }
            paper.placed
        }
        println("Marbles on a tissue as it tore: ${counts.groupingBy { it }.eachCount().toSortedMap()}")

        assertTrue(counts.toString(), counts.count { it in 23..29 } >= counts.size * 0.9)
    }

    @Test
    fun aTickTakesAFractionOfAMillisecond() {
        val random = Random(1)
        var ticks = 0
        val nanos = measureNanoTime {
            var paper = Paper.fresh(1, 0)
            while (!paper.isTorn && paper.placed < 30) {
                spot(random).let { paper = paper.placed(paper.placed, fine(it.x), fine(it.y), 100) }
                repeat(TURN) { paper = paper.ticked().also { ticks++ } }
            }
        }
        println("A tick takes ${nanos / ticks / 1000} microseconds")

        assertTrue(nanos / ticks < 1_000_000)
    }

    @Test
    fun anEightPlayerGamePlayedAgainFromItsMovesTakesSeconds() {
        val random = Random(8)
        val steps = mutableListOf<Match<ThinIceState>.() -> Match<ThinIceState>>()
        var match = Match.start(ThinIce, 8, Rules.DEFAULT, 8)
        while (match.outcome == null) {
            val seat = match.able.firstOrNull()
            val move = seat?.let { match.snapshot(it).sensibleMove(random) }
            val step: Match<ThinIceState>.() -> Match<ThinIceState> = when {
                match.onward != null -> { { onward!! } }
                match.timer != null && (move == null || random.nextBoolean()) -> { { timeUp() } }
                else -> { { checkNotNull(play(seat!!, move!!, version)) } }
            }
            steps += step
            match = match.step()
        }

        val millis = measureTimeMillis { steps.fold(Match.start(ThinIce, 8, Rules.DEFAULT, 8)) { played, step -> played.step() } }
        println("An eight player game of ${steps.size} steps played again in $millis ms")

        assertTrue(millis < 10_000)
    }
}
