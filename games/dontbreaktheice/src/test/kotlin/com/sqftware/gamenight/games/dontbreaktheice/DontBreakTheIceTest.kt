package com.sqftware.gamenight.games.dontbreaktheice

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import kotlin.system.measureTimeMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DontBreakTheIceTest : GameContract<IceState>(DontBreakTheIce) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cy = Seat(2)

    // Each is hundreds of ticks of ice
    override val seeds = 1L..2L

    /** A strike that is offered is yet to be given its place and speed. */
    override fun choose(snapshot: Snapshot, random: Random) = snapshot.sensibleMove(random)

    /** Ice that has settled, for Ann to strike. */
    private fun ice(seed: Long = 1, players: Int = 2, rules: Rules = Rules.DEFAULT) = DontBreakTheIce.settled(DontBreakTheIce.start(players, rules, seed)).copy(turn = ann)

    private fun strike(state: IceState, block: Int, fast: Int, aside: Int = 0, away: Int = 0) =
        state.ice.pose(block).let { Move.Strike(DontBreakTheIce.tray, block + 1, it.x + aside, it.y + away, fast) }

    /** Once struck, and all lies still again, with the figure fallen or not. */
    private fun IceState.struck(move: Move.Strike): IceState =
        generateSequence(DontBreakTheIce.play(this, turn, move)) { DontBreakTheIce.onward(it) }.first { it.stage == Stage.AIMING || it.stage == Stage.BROKEN }

    /** Once [block] is struck so far from its middle, in thousandths of a block. */
    private fun IceState.struck(block: Int, fast: Int, aside: Int = 0, away: Int = 0) = struck(strike(this, block, fast, aside, away))

    private fun IceState.down(block: Int) = ice.pose(block).down

    private fun IceState.left() = (0 until BIG).filterNot { ice.bodies[it].isOut }

    private class Struck(val before: IceState, val move: Move.Strike, val after: IceState)

    /** A round played by seats with some sense: each strike of it, up to the one that drops the figure. */
    private fun round(seed: Long, players: Int = 2, rules: Rules = Rules.DEFAULT): List<Struck> = buildList {
        val random = Random(seed)
        var state = ice(seed, players, rules)

        while (state.stage == Stage.AIMING) {
            val move = strike(state, state.target ?: state.left().random(random), random.nextInt(3_000, 9_000), random.nextInt(-250, 251), random.nextInt(-250, 251))

            add(Struck(state, move, state.struck(move)))
            state = last().after
        }
    }

    @Test
    fun aGentleStrikeSinksABlockPartwayAndAHardOneDropsIt() {
        for (seed in 1L..6L) for (block in listOf(0, 7, 14, 29)) {
            val sunk = listOf(1_500, 3_000, 4_500).map { ice(seed).struck(block, it).down(block) }

            assertEquals("seed $seed, block $block: $sunk", sunk.sorted(), sunk)
            assertTrue("seed $seed, block $block: $sunk", sunk[0] in 1..100 && sunk[1] in 40..400 && sunk[2] > sunk[1] + 50)
            assertTrue("seed $seed, block $block", ice(seed).struck(block, 9_000).ice.bodies[block].isOut)
        }
    }

    @Test
    fun aBlockOnceStruckIsTheOnlyOneToStrikeUntilItHasFallenThrough() {
        val fresh = ice()
        assertEquals((0 until BIG).map(DontBreakTheIce::strike), DontBreakTheIce.legalMoves(fresh, ann))
        assertEquals(emptyList<Move>(), DontBreakTheIce.legalMoves(fresh, bob))

        val sunk = fresh.struck(7, 2_500)
        assertEquals(ann, sunk.turn)
        assertEquals(listOf(DontBreakTheIce.strike(7)), DontBreakTheIce.legalMoves(sunk, ann))
        assertEquals("Flick down to strike it again", DontBreakTheIce.view(sunk, ann).ask)

        val through = sunk.struck(7, 9_000)
        assertEquals(bob, through.turn)
        assertEquals("knocks out a block" to ann, through.said?.run { text to seat })
        assertEquals((0 until BIG).filter { it != 7 }.map(DontBreakTheIce::strike), DontBreakTheIce.legalMoves(through, bob))
    }

    @Test
    fun aGentleStrikeHardlyMovesTheBlocksAround() {
        val sunk = ice().struck(7, 3_000)

        // It drags those beside it down by a millimeter at most
        assertTrue("${sunk.left().map { sunk.down(it) }}", (sunk.left() - 7).all { sunk.down(it) < 40 })
    }

    @Test
    fun aMalletOverASeamComesDownOnBothBlocks() {
        val sunk = ice().struck(7, 6_000, aside = 500)

        assertTrue("${sunk.down(7)}, ${sunk.down(8)}", sunk.down(7) > 50 && sunk.down(8) > 50)
        assertEquals("the one aimed at", 7, sunk.target)
    }

    @Test
    fun aBlockBesideAHoleHangsTiltedAndAStrikeOnItsHighSideTurnsItBack() {
        val holed = ice().struck(7, 9_000).copy(turn = ann)
        // Toward the hole to its left, where nothing holds that side up
        val hanging = holed.struck(8, 3_500, aside = -300)
        val lean = hanging.ice.pose(8).lean
        assertTrue("it leans by $lean, down ${hanging.down(8)}", lean < -40 && !hanging.ice.bodies[8].isOut)

        val back = hanging.struck(8, 1_500, aside = 300).ice.pose(8).lean
        assertTrue("from $lean to $back", back > lean)
    }

    /** However a block hangs, and whatever is left around it. */
    @Test
    fun theHardestStrikeOnItsMiddleAlwaysDropsABlock() {
        for (seed in 1L..8L) for (state in round(seed).map { it.before }) {
            val random = Random(state.ice.fallen)
            val blocks = listOfNotNull(state.target) + List(2) { state.left().random(random) }

            for (block in blocks) {
                assertTrue("seed $seed, ${state.ice.fallen} fallen, block $block at ${state.ice.pose(block)}", state.copy(target = null).struck(block, Move.Flick.FASTEST).ice.bodies[block].isOut)
            }
        }
    }

    @Test
    fun theFigureStandsUntilMuchOfTheIceIsGone() {
        val gone = (1L..12L).map { seed -> round(seed).last().before.ice.fallen }

        assertTrue("$gone", gone.all { it in 5..28 } && gone.average() in 12.0..22.0)
    }

    @Test
    fun whoeverDropsTheFigureIsOutAndTheNextPlayerStartsOnNewIce() {
        val broken = round(seed = 3, players = 3).last().after
        val dropped = broken.turn
        assertEquals(Stage.BROKEN, broken.stage)
        assertEquals(listOf(dropped), broken.out)
        assertEquals("drops the ice man, and is out" to dropped, broken.said?.run { text to seat })
        assertEquals(null, DontBreakTheIce.outcome(broken))
        assertTrue(DontBreakTheIce.view(broken, ann).piles.single().pieces.first().toString(), broken.ice.figurePose != null)

        val next = DontBreakTheIce.settled(broken)
        assertEquals(Stage.AIMING, next.stage)
        assertEquals(listOf(ann, bob, cy).let { it[(dropped.index + 1) % 3] }, next.turn)
        assertEquals(0, next.ice.fallen)
        assertNotEquals(broken.ice.fit, next.ice.fit)
        assertEquals(emptyList<Move>(), DontBreakTheIce.legalMoves(next, dropped))
    }

    @Test
    fun theLastPlayerLeftWinsAndTheRestPlaceInReverseOrderOfGoingOut() {
        val over = ice(players = 3).copy(stage = Stage.BROKEN, out = listOf(bob, ann))

        assertEquals(listOf(setOf(cy), setOf(ann), setOf(bob)), DontBreakTheIce.outcome(over)?.places)
        assertEquals(null, DontBreakTheIce.onward(over))
        assertEquals(null, DontBreakTheIce.outcome(over.copy(out = listOf(bob))))
    }

    @Test
    fun withOneRoundTheGameEndsAtTheFirstFallAndEveryoneElseWins() {
        val over = ice(players = 3, rules = Rules.DEFAULT.with(DontBreakTheIce.oneRoundOption, true)).copy(stage = Stage.BROKEN, out = listOf(bob))

        assertEquals(listOf(setOf(ann, cy), setOf(bob)), DontBreakTheIce.outcome(over)?.places)
    }

    @Test
    fun iceThatSlipsAsItGoesInIsPutInAgainToFitAnotherWay() {
        val slipped = DontBreakTheIce.start(2, Rules.DEFAULT, seed = 1).let { it.copy(ice = it.ice.copy(bodies = it.ice.bodies.map { body -> body.copy(down = 0.002) })) }
        val again = checkNotNull(DontBreakTheIce.onward(slipped))

        assertEquals(Stage.SETTLING to 2, again.stage to again.packs)
        assertNotEquals(slipped.ice.fit, again.ice.fit)
        assertEquals(0, again.ice.fallen)
    }

    @Test
    fun theIceIsSoonInAndATurnSoonOver() {
        val settling = (1L..40L).map { seed -> generateSequence(DontBreakTheIce.start(2, Rules.DEFAULT, seed)) { DontBreakTheIce.onward(it) }.count() }
        // Of 66 milliseconds each
        assertTrue("$settling", settling.max() < 30)

        val turns = (1L..6L).flatMap { seed -> round(seed).map { it.after.ticks } }
        assertTrue("$turns", turns.max() < PATIENCE)
    }

    @Test
    fun aGameOfFourIsPlayedAgainAlikeInAFewSeconds() {
        fun played() = generateSequence(DontBreakTheIce.start(4, Rules.DEFAULT, seed = 5) to Random(5)) { (state, random) ->
            val next = DontBreakTheIce.onward(state) ?: DontBreakTheIce.legalMoves(state, state.turn).takeIf { DontBreakTheIce.outcome(state) == null }?.let { moves ->
                val block = moves.random(random) as Move.Strike

                DontBreakTheIce.play(state, state.turn, strike(state, block.position - 1, random.nextInt(3_000, 9_000), random.nextInt(-250, 251), random.nextInt(-250, 251)))
            }

            next?.let { it to random }
        }.map { (state) -> state.toString().hashCode() }.toList()

        lateinit var again: List<Int>
        val first = played()
        val millis = measureTimeMillis { again = played() }

        assertEquals(first, again)
        assertTrue("${first.size} steps in $millis ms", millis < 5_000)
    }

    @Test
    fun whatFallsCountsForWhoeverStruck() {
        val oneRound = Rules.DEFAULT.with(DontBreakTheIce.oneRoundOption, true)
        val strikes = round(seed = 1, rules = oneRound)
        val results = DontBreakTheIce.results(ice(seed = 1, rules = oneRound), players = 2, *strikes.map { it.before.turn to it.move }.toTypedArray(), rules = oneRound)
        // Each turn: whose it was, how many blocks it knocked out, and whether it dropped the figure
        val turns = strikes.filter { it.after.target == null || it.after.stage == Stage.BROKEN }.map { Triple(it.before.turn, it.after.ice.fallen - it.before.had, it.after.stage == Stage.BROKEN) }
        fun each(count: (List<Triple<Seat, Int, Boolean>>) -> Int) = listOf(ann, bob).map { seat -> count(turns.filter { it.first == seat }) }

        assertEquals(each { own -> own.sumOf { it.second } }, results.line("Blocks knocked out"))
        assertEquals(each { own -> own.maxOf { it.second } }, results.line("Most in one turn"))
        assertEquals(each { own -> own.count { it.second == 1 && !it.third } }, results.line("Clean turns"))
    }
}
