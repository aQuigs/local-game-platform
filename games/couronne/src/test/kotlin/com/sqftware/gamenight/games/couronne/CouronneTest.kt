package com.sqftware.gamenight.games.couronne

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CouronneTest : GameContract<CouronneState>(Couronne) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)
    private val dan = Seat(3)

    override fun choose(snapshot: Snapshot, random: Random) = snapshot.sensibleMove(random)

    /** Right before the upper right pocket, so that a shot from [straight] sends it straight in, and one out of its way. */
    private val atPocket = Vector(0.22, 0.22)
    private val away = Vector(-0.2, 0.1)

    private fun lying(vararg rings: Pair<Int, Vector>, rules: Rules = Rules.DEFAULT, turn: Int = 0, sunk: List<Int> = emptyList()): CouronneState {
        val start = Couronne.start(2, rules, 1).copy(isBreak = false, turn = turn).let { it.copy(cue = it.cue.copy(seat = it.seat)) }
        val lies = rings.toMap()
        val placed = start.rings.filter { it.number in lies || it.number in sunk }.map { ring -> lies[ring.number]?.let { ring.copy(at = it) } ?: ring.copy(at = PocketBoard.POCKETS[0], pocket = 0, down = 0.03) }

        return start.copy(rings = placed)
    }

    private fun CouronneState.hold(cue: PoolCue) = Couronne.choices(this, seat).single { it.move is Move.Hold }.let { it.effect(Move.Hold(Couronne.board, cue)) }

    private fun CouronneState.settled() = generateSequence(this) { Couronne.onward(it) }.last()

    /** From straight behind [at], as seen from the pocket there is ahead of the line to its right. */
    private fun CouronneState.sinks(at: Vector, fast: Int = 2500): CouronneState {
        val pocket = PocketBoard.POCKETS.maxBy { (it - at).to(1.0) dot (at - PocketBoard.onLine(side, 0.0)).to(1.0) }
        val ghost = at - (pocket - at).to(PocketBoard.CUE_RING + PocketBoard.RING)
        val from = generateSequence(-PocketBoard.ASIDE) { it + 0.002 }.takeWhile { it < PocketBoard.ASIDE }.map { PocketBoard.onLine(side, it) }.maxBy { (ghost - it).to(1.0) dot (pocket - ghost).to(1.0) }

        return hold(cue.with(from).copy(toward = PocketBoard.toward(from, ghost), drawn = 300, fast = fast)).settled()
    }

    private fun CouronneState.misses() = hold(cue.copy(drawn = 100, fast = 300)).settled()

    /** Rings 1, 3, 5 are of the first team, 2, 4, 6 of the second. */
    @Test
    fun whoeverSinksTheirOwnGoesOnAndAMissHandsTheCueOver() {
        val state = lying(1 to atPocket, 3 to away, 2 to Vector(0.0, 0.2))
        val sunk = state.sinks(atPocket)

        assertEquals("${sunk.said}", 1, sunk.left(0))
        assertEquals("sinks a ring", sunk.said?.text)
        assertEquals(state.seat, sunk.seat)
        assertEquals(Couronne.start(2, Rules.DEFAULT, 1).teams[1].single(), sunk.misses().seat)
    }

    @Test
    fun theirsStaysDownAndEndsTheTurn() {
        val sunk = lying(2 to atPocket, 4 to away, 1 to Vector(0.0, 0.2)).sinks(atPocket)

        assertEquals(1, sunk.left(1))
        assertEquals("sinks one of theirs", sunk.said?.text)
        assertEquals(1, sunk.team)
    }

    /** A cue ring sent slowly over the edge of a pocket goes in. */
    @Test
    fun aSunkCueRingCostsARingOfOnesOwn() {
        fun scratched(sunk: List<Int>): CouronneState {
            val state = lying(1 to away, 2 to Vector(0.0, 0.2), sunk = sunk)
            val from = PocketBoard.onLine(0, -0.1)

            return state.hold(state.cue.with(from).copy(toward = PocketBoard.toward(from, PocketBoard.POCKETS[2]), drawn = 200, fast = 2200)).settled()
        }

        val paid = scratched(sunk = listOf(3, 5))
        assertEquals("sinks the cue ring and puts one back", paid.said?.text)
        assertEquals(2, paid.left(0))
        assertTrue("near the middle", paid.rings.filter { it.team == 0 && it.pocket == null && it.at != away }.single().at.length < PocketBoard.RING)
        assertEquals(1, paid.team)

        assertEquals("sinks the cue ring", scratched(sunk = emptyList()).said?.text)
    }

    @Test
    fun allThatAShotSankIsSeenLyingThereBeforeItsTurnEnds() {
        val state = lying(1 to away, 2 to Vector(0.0, 0.2), sunk = listOf(3, 5))
        val from = PocketBoard.onLine(0, -0.1)
        val shot = generateSequence(state.hold(state.cue.with(from).copy(toward = PocketBoard.toward(from, PocketBoard.POCKETS[2]), drawn = 200, fast = 2200))) { Couronne.onward(it) }.toList()
        val (last, over) = shot.takeLast(2)

        assertTrue("still under way", last.under != null && last.rings.none(Slider::isMoving))
        assertEquals("the cue ring lies in its pocket", 2, last.rings.single { it.number == 0 }.pocket)
        assertTrue("and is on the line of whoever is next", over.under == null && over.rings.none { it.number == 0 })
    }

    @Test
    fun sinkingBothColorsAtOnceCostsARingOnlyByAHouseRule() {
        // One behind the other, so that the first sends the second in and follows
        fun both(rules: Rules) = lying(1 to PocketBoard.POCKETS[2] - Vector(0.036, 0.036), 2 to PocketBoard.POCKETS[1] + Vector(0.036, -0.036), 3 to away, 4 to Vector(0.0, 0.0), rules = rules, sunk = listOf(5))
            .let { state -> state.copy(rings = state.rings.map { if (it.number <= 2) it.copy(speed = (PocketBoard.POCKETS[if (it.number == 1) 2 else 1] - it.at).to(0.6)) else it }, under = Under(isBlown = false, before = setOf(5))) }.settled()

        assertEquals("sinks a ring and one of theirs", both(Rules.DEFAULT).said?.text)
        assertEquals(1, both(Rules.DEFAULT).left(0))
        assertEquals(1, both(Rules.DEFAULT).team)
        assertEquals(2, both(Rules.DEFAULT.with(Couronne.costOption, true)).left(0))
    }

    @Test
    fun whoeverShotFirstAndIsDoneGivesTheOtherALastTurn() {
        val done = lying(1 to atPocket, 2 to Vector(-0.22, -0.22), 4 to Vector(-0.1, 0.0)).sinks(atPocket)

        assertNull(Couronne.outcome(done))
        assertEquals(1, done.team)
        assertTrue(done.isLast)

        val missed = done.misses()
        assertEquals(done.teams[0].toSet(), Couronne.outcome(missed)?.places?.first())

        val tied = done.copy(rings = done.rings.filter { it.number != 4 }).sinks(Vector(-0.22, -0.22))
        assertEquals("${tied.said}", setOf(0), Couronne.outcome(tied)?.tied)
    }

    @Test
    fun whoeverShotSecondAndIsDoneWinsAtOnceAndSoDoWhoseLastTheOtherSinks() {
        val won = lying(1 to Vector(0.2, 0.0), 2 to Vector(-0.22, -0.22), turn = 1).sinks(Vector(-0.22, -0.22))
        assertEquals("${won.said}", won.teams[1].toSet(), Couronne.outcome(won)?.places?.first())

        val given = lying(2 to atPocket, 1 to away).sinks(atPocket)
        assertEquals("${given.said}", given.teams[1].toSet(), Couronne.outcome(given)?.places?.first())

        val gaveBack = lying(1 to Vector(-0.22, -0.22), 2 to Vector(0.2, 0.0), turn = 1).sinks(Vector(-0.22, -0.22))
        assertEquals("both have shot as often: ${gaveBack.said}", gaveBack.teams[0].toSet(), Couronne.outcome(gaveBack)?.places?.first())
    }

    @Test
    fun theTeamsShootByTurnsFromAllSides() {
        fun CouronneState.turns(count: Int) = generateSequence(copy(isBreak = false)) { it.misses() }.take(count).map { it.seat to it.side }.toList()

        val two = Couronne.teamed(Couronne.start(4, Rules.DEFAULT, 1), listOf(0, 1, 0, 1)).turns(4)
        assertEquals(listOf(0, 1, 2, 3), two.map { it.second })
        assertEquals(setOf(ann, bob, cat, dan), two.map { it.first }.toSet())
        assertEquals("partners across", (two[0].first.index + 2) % 4, two[2].first.index)

        val alone = Couronne.teamed(Couronne.start(3, Rules.DEFAULT, 1), listOf(0, 1, 1)).turns(4)
        assertEquals(listOf(ann, ann), alone.filter { it.first == ann }.map { it.first })
        assertEquals("from both of the others' sides", 2, alone.filter { it.first == ann }.map { it.second }.distinct().size)
        assertEquals(setOf(bob, cat), alone.map { it.first }.toSet() - ann)
    }

    @Test
    fun aCueThatCannotBeHeldSoStaysAsItWas() {
        val state = lying(1 to atPocket, 2 to away)
        fun PoolCue.isTaken(rules: Rules = Rules.DEFAULT) = state.copy(rules = rules).hold(this).cue == this

        val straight = state.cue
        assertTrue(straight.with(PocketBoard.onLine(0, 0.1)).isTaken())
        assertTrue("off the line", !straight.with(Vector(0.0, 0.0)).isTaken())
        assertTrue("in a corner", !straight.with(PocketBoard.onLine(0, PocketBoard.ASIDE + 0.01)).isTaken())
        assertTrue("backward", !straight.copy(toward = PoolCue.HALF_TURN).isTaken())
        assertTrue("somebody else's", !straight.copy(seat = Seat(1 - state.seat.index)).isTaken())

        val flat = straight.copy(toward = 60_000)
        assertTrue(flat.isTaken())
        assertTrue(!flat.isTaken(Rules.DEFAULT.with(Couronne.straightOption, true)))

        val left = straight.with(PocketBoard.onLine(1, 0.0)).copy(toward = PocketBoard.QUARTER)
        assertTrue(!left.isTaken())
        assertTrue(left.isTaken(Rules.DEFAULT.with(Couronne.leftOption, true)))
    }

    @Test
    fun aRingThatHangsMayBeBlownAtOnceATurn() {
        val toward = Vector(1.0, 1.0).to(1.0)
        val hanging = PocketBoard.POCKETS[2] - toward * (PocketBoard.HOLE + 0.004)
        val blows = Move.Say("Blow on it")
        fun offered(state: CouronneState) = Couronne.choices(state, state.seat).any { it.move == blows }

        assertTrue(!offered(lying(1 to hanging, 2 to away)))
        val rules = Rules.DEFAULT.with(Couronne.blowOption, true)
        assertTrue("theirs", !offered(lying(2 to hanging, 1 to away, rules = rules)))

        val ends = (0 until 40).map { nth ->
            val state = lying(1 to hanging, 3 to Vector(-0.2, 0.001 * nth), 2 to away, rules = rules)
            assertTrue(offered(state))
            val blown = Couronne.choices(state, state.seat).single { it.move == blows }.let { it.effect(blows) }
            assertTrue("the cue ring stays on its line", with(Couronne) { blown.table }.isInHand)
            blown.settled().also {
                assertEquals("still theirs to shoot", state.seat, it.seat)
                assertTrue("once", !offered(it))
            }
        }
        assertEquals("it falls now and then", setOf(1, 2), ends.map { it.left(0) }.toSet())
    }
}
