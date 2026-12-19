package com.sqftware.gamenight.games.dontbreaktheice

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.IceTray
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
import kotlin.math.abs
import kotlin.random.Random
import kotlin.system.measureTimeMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The speed of an ordinary flick, which is a light tap, and of a fast one, which is a whack. */
private const val LIGHT = 5_000
private const val HARD = 12_000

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

    /** All that a strike brings about, until everything lies still again, with the figure fallen or not. */
    private fun IceState.striking(move: Move.Strike): List<IceState> =
        generateSequence(DontBreakTheIce.play(this, turn, move)) { state -> DontBreakTheIce.onward(state).takeIf { state.isStruck } }.toList()

    private fun IceState.struck(move: Move.Strike): IceState = striking(move).last()

    /** Once [block] is struck so far from its middle, in thousandths of a block. */
    private fun IceState.struck(block: Int, fast: Int, aside: Int = 0, away: Int = 0) = struck(strike(this, block, fast, aside, away))

    /** Once [block] is struck on its middle until it has fallen through, or the figure has, and how many taps that took. */
    private fun IceState.knocked(block: Int, fast: Int): IndexedValue<IceState> =
        generateSequence(this) { it.struck(block, fast) }.withIndex().first { (_, state) -> state.stage != Stage.AIMING || state.ice.bodies[block].isOut }

    /** With only these small blocks left around the big one, the rest taken out one by one. */
    private fun IceState.leaving(kept: Set<Int>): IceState = (0 until BIG).filter { it !in kept }.fold(ice) { ice, gone ->
        generateSequence(ice.copy(bodies = ice.bodies.mapIndexed { block, body -> if (block == gone) body.copy(down = FLOOR) else body })) { it.ticked().ice }.drop(1).first { it.isStill }
    }.let { copy(ice = it) }

    private fun IceState.down(block: Int) = ice.pose(block).down

    /** How far a block tilts, in degrees. */
    private fun IceState.tilt(block: Int) = ice.pose(block).let { maxOf(abs(it.lean), abs(it.tip)) / 10 }

    private fun IceState.left() = (0 until BIG).filterNot { ice.bodies[it].isOut }

    private fun column(block: Int) = middleX[block].toInt()

    private fun row(block: Int) = middleY[block].toInt()

    /** The lines of small blocks through the big one that are whole from wall to wall. */
    private fun IceState.wholeLines(): List<List<Int>> =
        listOf(2, 3).flatMap { line -> listOf((0 until BIG).filter { row(it) == line }, (0 until BIG).filter { column(it) == line }) }.filter { blocks -> blocks.none { ice.bodies[it].isOut } }

    /** As someone who looks at the ice picks: a block of no line that holds the big one up, and of the last such line only once there is nothing else. */
    private fun IceState.careful(random: Random): Int {
        val whole = wholeLines()

        return left().filter { block -> whole.none { block in it } }.ifEmpty { (left() - whole.last().toSet()).ifEmpty { left() } }.random(random)
    }

    private class Struck(val before: IceState, val move: Move.Strike, val after: IceState)

    /** A round of light taps, a little off the middle of a block that [pick] chooses: each strike of it, up to the one that drops the figure. */
    private fun round(seed: Long, players: Int = 2, rules: Rules = Rules.DEFAULT, pick: IceState.(Random) -> Int = { left().random(it) }): List<Struck> = buildList {
        val random = Random(seed)
        var state = ice(seed, players, rules)

        while (state.stage == Stage.AIMING) {
            val move = strike(state, state.target ?: state.pick(random), random.nextInt(3_000, 6_000), random.nextInt(-250, 251), random.nextInt(-250, 251))

            add(Struck(state, move, state.struck(move)))
            state = last().after
        }
    }

    /** As in films of the toy: a light tap moves a block down by a quarter to a third of its height, and only a fast flick is a real whack. */
    @Test
    fun anOrdinaryFlickIsALightTapThatSinksABlockPartwayAndAFastOneDropsIt() {
        for (seed in 1L..6L) for (block in listOf(0, 7, 14, 29)) {
            val sunk = listOf(2_500, LIGHT, 7_000).map { ice(seed).struck(block, it).down(block) }

            assertTrue("seed $seed, block $block: $sunk", sunk[0] in 30..130 && sunk[1] in 220..380 && sunk[2] >= 450)
            assertTrue("seed $seed, block $block", ice(seed).struck(block, HARD).ice.bodies[block].isOut)
        }
    }

    /** The films count 4 to 16 taps to a block. */
    @Test
    fun aBlockGoesDownInStepsOverSeveralTaps() {
        val taps = (1L..4L).flatMap { seed -> listOf(0, 7, 14, 29).flatMap { block -> listOf(3_500, 4_000).map { ice(seed).knocked(block, it).index } } }

        assertTrue("$taps", taps.all { it in 3..16 } && taps.average() in 4.0..10.0)
    }

    /** Films show about 15 degrees half down and 20 to 25 a whole side down. A tap near the middle of a block leaves it short of the room it has, so less on average. */
    @Test
    fun aBlockTiltsMoreTheFurtherItSinks() {
        val tilts = (1L..8L).flatMap { seed -> round(seed).map { it.after }.flatMap { state -> state.left().map { state.down(it) to state.tilt(it) } } }
        val (half, whole) = listOf(400..600, 800..1_200).map { deep -> tilts.filter { it.first in deep }.map { it.second } }

        assertTrue("half down: $half", half.size > 20 && half.average() in 6.0..18.0)
        assertTrue("a side down: $whole", whole.size > 5 && whole.average() in 13.0..30.0)
        assertTrue("${tilts.filter { it.second > 40 }}", tilts.all { it.second <= 45 })
    }

    @Test
    fun aBlockOnceStruckIsTheOnlyOneToStrikeUntilItHasFallenThrough() {
        val fresh = ice()
        assertEquals((0 until BIG).map(DontBreakTheIce::strike), DontBreakTheIce.legalMoves(fresh, ann))
        assertEquals(emptyList<Move>(), DontBreakTheIce.legalMoves(fresh, bob))

        val sunk = fresh.struck(7, LIGHT)
        assertEquals(ann, sunk.turn)
        assertEquals(listOf(DontBreakTheIce.strike(7)), DontBreakTheIce.legalMoves(sunk, ann))
        assertEquals("Flick down to strike it again", DontBreakTheIce.view(sunk, ann).ask)

        val through = sunk.struck(7, HARD)
        assertEquals(bob, through.turn)
        assertEquals("knocks out a block" to ann, through.said?.run { text to seat })
        assertEquals((0 until BIG).filter { it != 7 }.map(DontBreakTheIce::strike), DontBreakTheIce.legalMoves(through, bob))
    }

    @Test
    fun aLightTapHardlyMovesTheBlocksAround() {
        val sunk = ice().struck(7, LIGHT)

        // It drags those beside it down by a millimeter at most
        assertTrue("${sunk.left().map { sunk.down(it) }}", (sunk.left() - 7).all { sunk.down(it) < 40 })
    }

    @Test
    fun aMalletOverASeamComesDownOnBothBlocksAndOneOffTheMiddleTiltsItsBlock() {
        val seam = ice().struck(7, 6_000, aside = 500)
        assertTrue("${seam.down(7)}, ${seam.down(8)}", seam.down(7) > 100 && seam.down(8) > 100)
        assertEquals("the one aimed at", 7, seam.target)

        val off = ice().struck(7, LIGHT, aside = 300)
        assertTrue("${off.ice.pose(7)}", off.ice.pose(7).lean > 30)
    }

    @Test
    fun aBlockBesideAHoleLeansIntoItAndAStrikeOnItsHighSideTurnsItBack() {
        val holed = ice().struck(7, HARD).copy(turn = ann)
        // Toward the hole to its left, where nothing holds that side up
        val hanging = holed.struck(8, LIGHT, aside = -300)
        val lean = hanging.ice.pose(8).lean
        assertTrue("it leans by $lean, down ${hanging.down(8)}", lean < -80 && !hanging.ice.bodies[8].isOut)

        val back = hanging.struck(8, 2_500, aside = 300).ice.pose(8).lean
        assertTrue("from $lean to $back", back > lean + 50)
    }

    /** However a block hangs, and whatever is left around it. */
    @Test
    fun theHardestStrikeOnItsMiddleAlwaysDropsABlock() {
        for (seed in 1L..6L) for (state in round(seed).map { it.before }) {
            val random = Random(state.ice.fallen)
            val blocks = listOfNotNull(state.target) + List(2) { state.left().random(random) }

            for (block in blocks) {
                assertTrue("seed $seed, ${state.ice.fallen} fallen, block $block at ${state.ice.pose(block)}", state.copy(target = null).struck(block, Move.Flick.FASTEST).ice.bodies[block].isOut)
            }
        }
    }

    /** In both games counted in films, 28 of the 32 small blocks were out before the figure fell. */
    @Test
    fun theFigureStandsUntilAllButAStripOfTheIceIsGoneWhereNobodyStrikesWhatHoldsItUp() {
        val gone = (1L..8L).map { seed -> round(seed) { careful(it) }.last { it.before.target == null }.before.ice.fallen }

        assertTrue("$gone", gone.all { it in 24..28 } && gone.average() >= 26.5)
    }

    @Test
    fun whereBlocksAreStruckAtRandomTheFigureFallsSooner() {
        val gone = (1L..8L).map { seed -> round(seed).last { it.before.target == null }.before.ice.fallen }

        assertTrue("$gone", gone.all { it in 3..28 } && gone.average() in 10.0..24.0)
    }

    /** The last thing standing in the films: four small blocks and the big one from wall to wall, straight or with the big block between two halves that are a column apart. */
    @Test
    fun aStripOneBlockWideHoldsTheBigBlockUntilOneOfItsBlocksIsStruckAndThenDropsAsOnePiece() {
        val straight = (0 until BIG).filter { column(it) == 2 }.toSet()
        val jogged = (0 until BIG).filter { column(it) == 2 && row(it) < 2 || column(it) == 3 && row(it) > 3 }.toSet()

        for (seed in 1L..4L) for (strip in listOf(straight, jogged)) {
            val standing = ice(seed).leaving(strip)
            assertEquals("seed $seed", strip.sorted(), standing.left())
            assertTrue("seed $seed: the big block is ${standing.down(BIG)} down, tilted ${standing.tilt(BIG)}", standing.down(BIG) < 150 && standing.tilt(BIG) < 5)

            val (taps, dropped) = standing.knocked(strip.first(), LIGHT)
            assertTrue("seed $seed, after $taps taps: ${dropped.left()}", dropped.stage == Stage.BROKEN && dropped.left().isEmpty())
        }
    }

    @Test
    fun whoeverDropsTheFigureIsOutAndTheNextPlayerStartsOnNewIce() {
        val last = round(seed = 3, players = 3).last()
        val broken = last.after
        val dropped = broken.turn
        assertEquals(Stage.BROKEN, broken.stage)
        assertEquals(listOf(dropped), broken.out)
        assertEquals("drops the ice man, and is out" to dropped, broken.said?.run { text to seat })
        assertEquals(null, DontBreakTheIce.outcome(broken))

        // The big block is heard as it lands, with the figure in its slot, and every small one that came down is
        val falling = last.before.striking(last.move)
        val crashed = falling.single { it.crash != null }
        assertEquals(IceTray.FLOOR, crashed.down(BIG))
        assertEquals(crashed.crash, (DontBreakTheIce.view(crashed, ann).piles.single().pieces.first() as IceTray).crash)
        assertEquals(broken.ice.fallen - last.before.ice.fallen, falling.sumOf { it.hits.size })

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
        val settling = (1L..40L).map { seed -> generateSequence(DontBreakTheIce.start(2, Rules.DEFAULT, seed)) { DontBreakTheIce.onward(it) }.onEach { assertEquals(1, it.packs) }.count() }
        // Of 66 milliseconds each
        assertTrue("$settling", settling.max() < 12)

        val turns = (1L..4L).flatMap { seed -> round(seed).map { it.after.ticks } }
        assertTrue("$turns", turns.max() < 40 && turns.average() < 12)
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
        assertTrue("${first.size} steps in $millis ms", first.size > 300 && millis < 5_000)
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
