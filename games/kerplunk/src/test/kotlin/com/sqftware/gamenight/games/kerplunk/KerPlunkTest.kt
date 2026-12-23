package com.sqftware.gamenight.games.kerplunk

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stick
import com.sqftware.gamenight.table.Stick.Hole
import com.sqftware.gamenight.table.Tube
import com.sqftware.gamenight.table.Vector3
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.settled
import com.sqftware.gamenight.table.wonBy
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KerPlunkTest : GameContract<KerPlunkState>(KerPlunk) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    // Each takes a thousand steps of falling marbles or more
    override val seeds = 1L..2L

    /** Side by side from front to back, with less than a marble between them. */
    private val rails = listOf(-1, 1).map { Stick(Hole(30 + it, 2), Hole(10 - it, 2), Dye.RED) }
    private val across = Stick(Hole(5, 0), Hole(15, 0), Dye.YELLOW)

    /** Ann's turn, with marbles at rest [at] these places. */
    private fun tube(sticks: List<Stick>, vararg at: Vector3, players: Int = 2) =
        KerPlunk.start(players, Rules.DEFAULT, seed = 1).copy(turn = ann, sticks = sticks, marbles = at.map(::Marble), isFilling = false, isMoving = false)

    private fun KerPlunkState.pulled(seat: Seat, stick: Int) = KerPlunk.making(this, seat, KerPlunk.pull(stick))

    private val over = Vector3(0.0, 0.0, 3.8)

    @Test
    fun aMarbleRestsOnTwoSticksUntilOneOfThemIsPulled() {
        val resting = tube(rails + across, over)

        val spare = resting.pulled(ann, 2)
        assertEquals(listOf(0, 0), listOf(ann, bob).map(spare::score))
        assertEquals("drops none" to ann, spare.said?.run { text to seat })
        assertEquals(bob, spare.turn)
        assertEquals(rails, spare.sticks)

        val dropped = spare.pulled(bob, 0)
        assertEquals(listOf(0, 1), listOf(ann, bob).map(dropped::score))
        assertEquals("drops a marble" to bob, dropped.said?.run { text to seat })
    }

    @Test
    fun aMarbleRollsOffALoneStickUnlessTheWallHoldsItThere() {
        val middle = Stick(Hole(0, 2), Hole(20, 2), Dye.YELLOW)
        val side = Stick(Hole(5, 2), Hole(15, 2), Dye.YELLOW)

        fun left(stick: Stick, vararg at: Vector3) = KerPlunk.settled(tube(listOf(stick), *at).copy(isMoving = true)).marbles.count { it.tray == null }

        assertEquals("beside its top", 0, left(middle, Vector3(1.0, 0.2, 3.7)))
        assertEquals("one on another", 0, left(middle, Vector3(-1.0, 0.1, 3.7), Vector3(-1.0, 0.1, 5.7)))
        assertEquals("against the wall", 1, left(side, Vector3(0.0, 4.3, 3.7)))
    }

    @Test
    fun aMarbleLetGoFallsToTheTrayOfWhoeverPulled() {
        val heights = generateSequence(KerPlunk.play(tube(rails, over), ann, KerPlunk.pull(0))) { KerPlunk.onward(it) }.map { it.marbles.single().at.z }.toList()

        assertTrue("$heights", heights.zipWithNext().all { (before, after) -> after <= before + 0.05 })
        assertEquals(Tube.FLOOR, heights.last(), 0.0)
    }

    @Test
    fun aMarbleIsTurnedByWhatItFallsAgainstAndLiesStillOnceItRests() {
        val start = tube(rails, Vector3(0.3, 0.0, 8.0)).copy(isMoving = true)
        val fallen = generateSequence(start) { KerPlunk.onward(it) }.map { it.marbles.single() }.toList()

        assertTrue("$fallen", fallen.any { it.spins.length > 1 })
        assertTrue("$fallen", fallen.last().turned != start.marbles.single().turned)
        assertEquals(Vector3.NONE, fallen.last().spins)
    }

    @Test
    fun aMarbleIsHeardWhereItHitsSomethingAndNotWhereItLies() {
        val landing = generateSequence(tube(rails, Vector3(0.0, 0.0, 8.0)).copy(isMoving = true)) { KerPlunk.onward(it) }.map { it.hits }.toList()

        assertEquals("$landing", 1, landing.count { it.isNotEmpty() })
        assertEquals(emptyList<Int>(), landing.last())
    }

    @Test
    fun fiveInOneTurnAreAKerPlunk() {
        val many = tube(rails, *Array(5) { Vector3(0.0, it * 2.0 - 4, 3.8) }).pulled(ann, 1)

        assertEquals("KerPlunk! {0} drops 5 marbles", many.said?.text)
        assertEquals(5, many.marbles.map { it.at }.distinct().size)
    }

    @Test
    fun theFewestWinOnceAllHaveFallen() {
        fun ended(trays: List<Seat?>) = KerPlunk.outcome(tube(rails).copy(marbles = trays.map { Marble(over, tray = it) }))

        assertEquals(null, ended(listOf(ann, bob, null)))
        assertEquals(wonBy(setOf(bob)), ended(listOf(ann, bob, ann)))
        assertEquals(wonBy(setOf(ann, bob)), ended(listOf(ann, bob)))
    }

    @Test
    fun twoPlayersHaveTraysAcrossFromEachOther() {
        fun sides(players: Int) = (KerPlunk.view(tube(rails, over, players = players), ann).piles.first().pieces.first() as Tube).sides

        assertEquals(listOf(ann, null, bob, null), sides(players = 2))
        assertEquals(listOf(0, 1, 2).map(::Seat) + null, sides(players = 3))
        // The first is nearest, and the next is clockwise from there, to the left
        assertTrue(spot(side = 0, index = 0).y < 0 && spot(side = 1, index = 0).x < 0)
    }

    @Test
    fun everyTrayHasRoomForAllTheMarbles() {
        val lying = (0..3).flatMap { side -> List(MARBLES) { spot(side, it) } }

        for ((index, one) in lying.withIndex()) for (other in lying.take(index)) assertTrue("$one, $other", (one - other).length > 1.9)
    }

    @Test
    fun theSticksOfAWebAtMostBrush() = repeat(50) { seed ->
        val sticks = web(Random(seed))

        assertEquals(STICKS, sticks.size)
        assertEquals(2 * STICKS, sticks.flatMap { listOf(it.from, it.to) }.distinct().size)
        for ((index, one) in sticks.withIndex()) for (other in sticks.take(index)) assertTrue(one.rod.apartFrom(other.rod) > 1.3 * Stick.THICK)
    }

    @Test
    fun everyMarbleIsPouredInBeforeTheFirstTurnAndNoneIsLostAfter() = everyMatch { match, told ->
        val state = match.state
        val loose = state.marbles.filter { it.isLoose }

        assertEquals(told, MARBLES, state.marbles.size)
        assertTrue(told, loose.all { hypot(it.at.x, it.at.y) < Stick.RADIUS })
        if (match.able.isNotEmpty()) {
            assertTrue("$told: $loose", loose.all { it.at.z > 0 })
            assertEquals("$told: none falls unless a stick is pulled", state.marbles, state.marbles.fallen(state.sticks).marbles)
        }
        if (state.isFilling) assertEquals(told, emptySet<Seat>(), match.able)
    }

    @Test
    fun theMarblesAreSoonPouredIn() {
        val ticks = (1L..40L).map { seed -> generateSequence(KerPlunk.start(2, Rules.DEFAULT, seed)) { KerPlunk.onward(it) }.count() }

        // Of 66 milliseconds each, but for the few pours that start over, once at most
        assertTrue("$ticks", ticks.count { it >= PATIENCE } <= 2)
        assertTrue("$ticks", ticks.max() < 2 * PATIENCE)
    }

    @Test
    fun aPourThatDoesNotEndStartsOverWithOtherSticks() {
        fun KerPlunkState.over() = checkNotNull(KerPlunk.onward(copy(ticks = PATIENCE)))

        val first = KerPlunk.start(2, Rules.DEFAULT, seed = 1)
        val again = first.over()

        assertEquals(3, listOf(first, again, again.over()).map { it.sticks }.distinct().size)
        assertTrue(again.marbles.none { it.isLoose })
        assertEquals(emptyList<Marble>(), KerPlunk.settled(again).marbles.filterNot { it.isLoose })
    }

    @Test
    fun whatFallsCountsForWhoeverPulled() {
        val results = KerPlunk.results(tube(rails + across, over), players = 2, ann to KerPlunk.pull(2), bob to KerPlunk.pull(0))

        assertEquals(listOf(1, 0), results.line("Safe pulls"))
        assertEquals(listOf(0, 1), results.line("Most in one pull"))
    }
}
