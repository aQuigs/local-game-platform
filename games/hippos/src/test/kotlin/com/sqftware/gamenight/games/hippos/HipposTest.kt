package com.sqftware.gamenight.games.hippos

import com.sqftware.gamenight.table.Feeding
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Marble
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Pond
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.wonBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HipposTest : GameContract<HipposState>(Hippos) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val golden = Rules.DEFAULT.with(Hippos.golden, true)

    private val inReach = Vector(0.0, 115.0)
    private val outOfReach = Vector(200.0, 200.0)

    /** After Go, with marbles that lie still [at] these places, of which the bottom is Ann's. */
    private fun pond(vararg at: Vector, players: Int = 2, rules: Rules = Rules.DEFAULT) =
        Hippos.start(players, rules, seed = 1).feeding { copy(roll = at.withIndex().associate { (marble, at) -> marble to Marble(at, Vector.NONE) }, ticks = 45) }

    private fun HipposState.feeding(change: Feeding.() -> Feeding) = copy(feeding = feeding.change())

    private fun HipposState.chomped(seat: Seat) = Hippos.making(this, seat, Hippos.chomp)

    private fun HipposState.after(ticks: Int) = (1..ticks).fold(this) { state, _ -> Hippos.timeUp(state) }

    private fun HipposState.shown(seat: Seat = ann) = Hippos.view(this, seat).piles.single().pieces.single() as Pond

    @Test
    fun aHeadGoesOutSlapsDownOnWhatIsThereAndTakesItHome() {
        val steps = (0..4).map { pond(inReach, outOfReach).chomped(ann).after(it) }

        assertEquals(listOf(50 to true, 100 to true, 100 to false, 50 to false, 0 to false), steps.map { it.shown().heads.first().run { reach to isUp } })
        assertEquals(listOf(2, 2, 1, 1, 1), steps.map { it.feeding.roll.size })
        assertEquals(listOf(2), steps.map { it.shown().marbles.size }.distinct())
        assertEquals(1, steps.last().score(ann))
        assertEquals(1, steps.last().shown().eaten)
        // Beside the pond
        assertTrue(steps.last().shown().marbles.first().run { x * x + y * y } > 300 * 300)
    }

    @Test
    fun aHeadThatIsOutIsNotSentOutAgain() {
        val out = pond(inReach).chomped(ann)

        assertEquals(out, out.chomped(ann))
        assertEquals(1, out.chomped(bob).feeding.eaters.last().step)
    }

    @Test
    fun oneUnderTheEdgeOfAHeadIsKnockedAway() {
        val edge = Vector(60.0, 90.0)
        val knocked = pond(edge).chomped(ann).after(4)

        assertEquals(0, knocked.score(ann))
        assertTrue(knocked.feeding.roll.values.single().at.x > edge.x + 20)
    }

    @Test
    fun oneAcrossThePondIsTheOtherHipposToEat() {
        val far = Vector(0.0, -90.0)

        assertEquals(0, pond(far).chomped(ann).after(4).score(ann))
        assertEquals(1, pond(far).chomped(bob).after(4).score(bob))
        assertEquals(listOf(ann, null, bob, null), pond().shown().heads.map { it.seat })
        assertEquals(listOf(0, 1, 2).map(::Seat) + null, pond(players = 3).shown().heads.map { it.seat })
    }

    @Test
    fun marblesAreHeardToStrikeEachOtherOnlyWhenTheyDoSoHard() {
        fun strikes(speed: Double) = pond(Vector(-20.0, 0.0), Vector(20.0, 0.0)).feeding { copy(roll = roll + (0 to roll.getValue(0).pushed(Vector(speed, 0.0)))) }.after(1).shown().strikes

        assertEquals(listOf(0, 1), listOf(4.5, 20.0).map(::strikes))
    }

    @Test
    fun nobodyChompsUntilTheCountIsDownToGo() {
        val matches = Match.start(Hippos, 2, Rules.DEFAULT, seed = 1).onwards.toList()

        assertEquals(listOf("3", "2", "1", "Go!"), matches.map { it.snapshot(ann).view.notice?.text }.distinct())
        assertEquals(setOf(ann, bob), matches.single { it.able.isNotEmpty() }.able)
        assertNull(pond().after(15).let { Hippos.view(it, ann).notice })
    }

    @Test
    fun whoeverEatsMostWinsAndTheGoldenOneIsWorthTwo() {
        fun ended(rules: Rules, vararg trays: List<Int>) = pond(rules = rules).run { Hippos.outcome(feeding { copy(eaters = eaters.zip(trays) { hippo, tray -> hippo.copy(tray = tray) }) }) }

        assertEquals(wonBy(setOf(bob)), ended(Rules.DEFAULT, listOf(0, 1), listOf(2, 3, 4)))
        assertEquals(wonBy(setOf(ann, bob)), ended(golden, listOf(0, 1), listOf(2, 3, 4)))
    }

    @Test
    fun itIsOverOnceEveryHeadIsBackWithTheLast() {
        val last = pond(inReach).chomped(ann).after(1).chomped(bob).after(1)

        // However hard they go on chomping
        assertEquals(listOf(false, false, false, true), generateSequence(last) { it.chomped(ann).after(1) }.take(4).map { Hippos.outcome(it) != null }.toList())
    }

    @Test
    fun whatNobodyCanReachComesToWhereSomeoneCan() {
        val hungry = pond(outOfReach).chomped(ann).after(2)

        // It counts only while a head is out
        assertEquals(listOf(2, 3), listOf(hungry, hungry.after(5)).map { it.feeding.hungry })

        assertEquals(listOf(false, true), listOf(hungry, hungry.feeding { copy(hungry = 149) }).map { pond -> (1..60).map { pond.after(it).feeding }.any { it.eaters.first().bites(it.roll.values.single()) } })
    }

    @Test
    fun timeStopsUntilTheNextChompOnceNobodyHasForTenSeconds() {
        val idle = pond(outOfReach).after(150)

        assertEquals(listOf(true, false, true), listOf(pond(outOfReach).after(149), idle, idle.chomped(ann)).map { Hippos.timer(it) != null })
    }

    @Test
    fun everyMarbleStaysInThePondUntilItIsEaten() = everyMatch { match, told ->
        assertTrue(told, match.state.feeding.roll.values.all { it.at.length < 300 })
        assertEquals(told, 20, match.state.feeding.run { roll.size + eaters.sumOf { it.got.size } })
    }
}
