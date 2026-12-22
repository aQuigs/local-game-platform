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

/** The speed of a gentle swing, which is a light tap, of a firm one, of a hard one, which is a whack, and of the fastest there is. */
private const val LIGHT = 2_800
private const val FIRM = 5_000
private const val HARD = 10_000
private const val HARDEST = Move.Flick.FASTEST

class DontBreakTheIceTest : GameContract<IceState>(DontBreakTheIce) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cy = Seat(2)

    // With eight seats, a game is seven rounds of hundreds of ticks of ice
    override val seeds = 1L..1L

    /** A strike that is offered is yet to be given its place and speed. */
    override fun choose(snapshot: Snapshot, random: Random) = snapshot.sensibleMove(random)

    /** Ice that has settled, for Ann to strike. */
    private fun ice(seed: Long = 1, players: Int = 2, rules: Rules = Rules.DEFAULT) = DontBreakTheIce.settled(DontBreakTheIce.start(players, rules, seed)).copy(turn = ann)

    private fun strike(state: IceState, block: Int, fast: Int, aside: Int = 0, away: Int = 0) =
        state.ice.pose(block).let { Move.Strike(DontBreakTheIce.tray, block + 1, it.x + aside, it.y + away, fast) }

    /** All that a strike brings about, until everything lies still again, with the bear fallen or not. */
    private fun IceState.striking(move: Move.Strike): List<IceState> =
        generateSequence(DontBreakTheIce.play(this, turn, move)) { state -> DontBreakTheIce.onward(state).takeIf { state.isStruck } }.toList()

    private fun IceState.struck(move: Move.Strike): IceState = striking(move).last()

    /** Once [block] is struck so far from its middle, in thousandths of a block. */
    private fun IceState.struck(block: Int, fast: Int, aside: Int = 0, away: Int = 0) = struck(strike(this, block, fast, aside, away))

    /** With only these small blocks left around the big one, the rest taken out one by one. */
    private fun IceState.leaving(kept: Set<Int>): IceState = (0 until BIG).filter { it !in kept }.fold(ice) { ice, gone ->
        generateSequence(ice.copy(bodies = ice.bodies.mapIndexed { block, body -> if (block == gone) gone(block) else body })) { it.ticked().ice }.drop(1).first { it.isStill }
    }.let { copy(ice = it) }

    /** A block that lies on the table under where it was. */
    private fun gone(block: Int) = Body(loose = Loose.leaving(block, Body(down = TABLE - SIDE)).copy(going = Loose.STILL, spinning = Loose.STILL, hasLanded = true))

    private fun IceState.down(block: Int) = ice.pose(block).down

    /** The frame as everyone is shown it, with where the last mallet came down. */
    private fun IceState.tray() = DontBreakTheIce.view(this, ann).piles.single().pieces.first() as IceTray

    /** How far a block tilts, in degrees. */
    private fun IceState.tilt(block: Int) = ice.pose(block).let { maxOf(abs(it.lean), abs(it.tip)) / 10.0 }

    private fun IceState.left() = (0 until BIG).filterNot { ice.bodies[it].isOut }

    private fun column(block: Int) = middleX[block].toInt()

    private fun row(block: Int) = middleY[block].toInt()

    /** What is to the left, the right, the near and the far side of a small block: another, whether it is out or not, or the frame as [FRAME]. */
    private fun around(block: Int) = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1).map { (aside, away) -> blockAt(column(block) + aside, row(block) + away) }

    private fun IceState.isThere(it: Int) = it == FRAME || !ice.bodies[it].isOut

    /** What is beside a block that still lies in the ice. */
    private fun IceState.beside(block: Int): List<Int> = around(block).filter { isThere(it) }

    /** The lines of small blocks through the big one that are whole from wall to wall. */
    private fun IceState.wholeLines(): List<List<Int>> =
        listOf(2, 3).flatMap { line -> listOf((0 until BIG).filter { row(it) == line }, (0 until BIG).filter { column(it) == line }) }.filter { blocks -> blocks.none { ice.bodies[it].isOut } }

    /** The blocks beside this one that would be left with nothing on two sides that meet once it is gone. */
    private fun IceState.leaning(gone: Int) = beside(gone).filter { it < BIG }.count { block ->
        val (left, right, near, far) = around(block).map { it != gone && isThere(it) }

        !(left && right) && !(near && far)
    }

    /**
     * As someone who looks at the ice picks: a block that no other leans on, of no line that holds the big one up, and of the last such line only once
     * there is nothing else.
     */
    private fun IceState.careful(random: Random): Int {
        val whole = wholeLines()
        val spare = left().filter { block -> whole.none { block in it } }.ifEmpty { (left() - whole.last().toSet()).ifEmpty { left() } }

        return spare.groupBy { leaning(it) }.minBy { it.key }.value.random(random)
    }

    private class Struck(val before: IceState, val move: Move.Strike, val after: IceState)

    /** A round of flicks as a phone gets them, a little off the middle of the block that [pick] chooses each time, up to the one that drops the bear. */
    private fun round(seed: Long, players: Int = 2, rules: Rules = Rules.DEFAULT, pick: IceState.(Random) -> Int = { target ?: left().random(it) }): List<Struck> = buildList {
        val random = Random(seed)
        var state = ice(seed, players, rules)

        while (state.stage == Stage.AIMING) {
            val move = strike(state, state.pick(random), random.nextInt(1_700, 4_800), random.nextInt(-250, 251), random.nextInt(-250, 251))

            add(Struck(state, move, state.struck(move)))
            state = last().after
        }
    }

    /** A turn that got a block through: what it started from, how many taps it took, and what it left. */
    private class Turn(val before: IceState, val block: Int, val taps: Int, val after: IceState)

    private fun List<Struck>.turns(): List<Turn> = filter { it.after.stage == Stage.AIMING && it.after.target == null }.map { last ->
        val strikes = filter { it.before.had == last.before.had }

        Turn(strikes.first().before, last.move.position - 1, strikes.size, last.after)
    }

    companion object {
        /** Rounds where nobody strikes what holds the bear up while there is anything else, and of blocks struck at random, each kept at or not: played once for all the tests. */
        private val carefully by lazy { with(DontBreakTheIceTest()) { (1L..8L).map { seed -> round(seed) { target ?: careful(it) } } } }
        private val atRandom by lazy { with(DontBreakTheIceTest()) { (1L..8L).map { seed -> round(seed) } } }
        private val switching by lazy { with(DontBreakTheIceTest()) { (1L..4L).map { seed -> round(seed) { left().random(it) } } } }
    }

    /** As in films of the toy, where a tap from a block or two up moves a block down a little, and by a quarter to a third of its height at most. */
    @Test
    fun aGentleSwingIsALightTapAndAHardOneDropsABlockAtOnce() {
        for (seed in 1L..6L) for (block in listOf(0, 7, 14, 29)) {
            val sunk = listOf(LIGHT, FIRM, 6_000).map { ice(seed).struck(block, it).down(block) }

            assertTrue("seed $seed, block $block: $sunk", sunk[0] in 40..160 && sunk[1] in 160..400 && sunk[2] in 240..<IceTray.BLOCK)
            assertTrue("seed $seed, block $block", ice(seed).struck(block, HARD).ice.bodies[block].isOut)
        }
    }

    /** The films count 4 to 16 taps to a block. One with a gap beside it is held by less, and one that already hangs takes a tap or two. */
    @Test
    fun aBlockGoesDownInStepsOverSeveralTaps() {
        val taps = carefully.flatMap { it.turns() }.filter { it.after.ice.bodies[it.block].isOut }.groupBy({ it.before.beside(it.block).size }, { it.taps })
        val (whole, beside) = taps.getValue(4) to taps.getValue(3)

        assertTrue("held on every side: $whole", whole.all { it in 4..20 } && whole.average() in 6.0..13.0)
        assertTrue("with a gap beside it: $beside", beside.all { it <= 16 } && beside.average() in 3.5..8.0)
        assertTrue("${taps.mapValues { it.value.average() }}", taps.values.flatten().average() in 4.0..8.0)
    }

    /** In films, mostly one block falls at a time, or one with it that has nothing across from what still touches it, and what is left beside a gap often tilts. */
    @Test
    fun aBlockFallsAloneOrWithOneThatLeanedOnItAndWhatIsLeftBesideAGapHangsTilted() {
        val turns = carefully.flatMap { it.turns() }
        val fell = turns.map { it.after.ice.fallen - it.before.ice.fallen }
        assertTrue("${fell.groupingBy { it }.eachCount()}", fell.all { it in 1..2 } && fell.count { it == 1 } >= fell.size * 2 / 5)

        // Whenever a turn is over: the blocks with two blocks beside them at most, the frame aside
        val hanging = turns.flatMap { turn -> turn.after.left().filter { block -> turn.after.beside(block).count { it != FRAME } <= 2 }.map { turn.after.tilt(it) } }
        assertTrue("${hanging.count { it > 10 }} of ${hanging.size} tilt, by ${hanging.max()} at most", hanging.count { it > 10 } >= hanging.size / 20 && hanging.max() in 25.0..40.0)
    }

    /** The ice does not stay up by its corners: whatever holds a block squeezes it between two sides across from each other, over enough of its height to see. */
    @Test
    fun whateverStaysUpIsHeldFromTwoSidesAcrossFromEachOther() {
        for (state in (carefully + atRandom + switching).flatten().map { it.after }.filter { it.stage == Stage.AIMING }) for (block in state.left() + BIG) {
            val (left, right, near, far) = state.ice.shared(block)

            assertTrue("seed ${state.seed}, ${state.ice.fallen} fallen, block $block at ${state.ice.pose(block)}: ${state.ice.shared(block)}", maxOf(minOf(left, right), minOf(near, far)) > 0.1)
        }
    }

    /** How much of its height a block shares with what is on each side of it, where it shares the most of it there. */
    private fun Ice.shared(block: Int): List<Double> = sides[block].map { side ->
        side.maxOf { at ->
            val joint = joints[at]
            fun down(one: Int, x: Double, y: Double) = if (one == FRAME) 0.0 else bodies[one].downAt(x * SIDE, y * SIDE)

            if (listOf(joint.low, joint.high).any { it != FRAME && bodies[it].isOut }) 0.0
            else (0..1).maxOf { end -> 1 - abs(down(joint.low, joint.lowX[end], joint.lowY[end]) - down(joint.high, joint.highX[end], joint.highY[end])) / SIDE }
        }
    }

    /** Films show about 15 degrees half down and 20 to 25 a whole side down, and blocks that hang at up to 45. */
    @Test
    fun aBlockTiltsMoreTheFurtherItSinks() {
        val tilts = (carefully + atRandom).flatten().map { it.after }.mapNotNull { state -> state.target?.takeUnless { state.ice.bodies[it].isOut }?.let { state.down(it) to state.tilt(it) } }
        val (half, whole) = listOf(400..600, 800..1_200).map { deep -> tilts.filter { it.first in deep }.map { it.second } }

        assertTrue("half down: ${half.average()} of ${half.size}", half.size > 100 && half.average() in 9.0..18.0)
        assertTrue("a side down: ${whole.average()} of ${whole.size}", whole.size > 50 && whole.average() in 20.0..35.0)
        assertTrue("${tilts.filter { it.second > 40 }}", tilts.any { it.second > 30 } && tilts.all { it.second <= 40 })
    }

    @Test
    fun aPlayerMayTurnToAnotherBlockUntilOneFallsThrough() {
        val fresh = ice()
        assertEquals((0 until BIG).map(DontBreakTheIce::strike), DontBreakTheIce.legalMoves(fresh, ann))
        assertEquals(emptyList<Move>(), DontBreakTheIce.legalMoves(fresh, bob))

        val sunk = fresh.struck(7, LIGHT)
        assertEquals(ann, sunk.turn)
        assertEquals(DontBreakTheIce.legalMoves(fresh, ann), DontBreakTheIce.legalMoves(sunk, ann))
        assertEquals("Swipe onto the rings, or tap another block", DontBreakTheIce.view(sunk, ann).ask)

        val both = sunk.struck(29, LIGHT)
        assertEquals("the rings go along", ann to DontBreakTheIce.strike(29).position, both.turn to both.tray().target)
        assertEquals("the one left is as low as it was", sunk.down(7).toDouble(), both.down(7).toDouble(), 5.0)

        val through = both.struck(7, HARDEST)
        assertEquals(bob, through.turn)
        assertEquals("knocks out a block" to ann, through.said?.run { text to seat })
        assertEquals((0 until BIG).filter { it != 7 }.map(DontBreakTheIce::strike), DontBreakTheIce.legalMoves(through, bob))
    }

    @Test
    fun aTurnIsOverOnceAnyBlockFallsThoughTheOneItWasForStillHangs() {
        // For the block in the near left corner, but on the middle of the one diagonal to it
        val missed = ice().struck(0, HARDEST, aside = IceTray.BLOCK, away = IceTray.BLOCK)

        assertEquals(listOf(7), (0 until BIG) - missed.left().toSet())
        assertEquals("knocks out a block" to ann, missed.said?.run { text to seat })
        assertEquals("with no rings around the one it was for", bob to null, missed.turn to missed.tray().target)
        assertEquals(missed.left().map(DontBreakTheIce::strike), DontBreakTheIce.legalMoves(missed, bob))
    }

    @Test
    fun aMalletComesDownWhereItIsSaidToAndTheRingsStayOnTheBlockItWasFor() {
        // For the block in the near left corner, but on the far right one
        val far = ice().struck(Move.Strike(DontBreakTheIce.tray, 1, 5_500, 5_500, LIGHT))

        assertEquals(5_500 to 5_500, far.tray().run { x to y })
        assertTrue("${far.down(0)}, ${far.down(31)}", far.down(0) < 10 && far.down(31) in 40..160)
        assertEquals("still to go on", ann to DontBreakTheIce.strike(0).position, far.turn to far.tray().target)
    }

    /** However far past the ice, as a guest may say anything. */
    @Test
    fun aMalletInAHoleOrOnTheFrameMovesNothingAndTheTurnGoesOn() {
        val holed = ice().struck(7, HARDEST).copy(turn = ann)

        for ((said, lands) in listOf((1_500 to 1_500) to (1_500 to 1_500), (2_500 to 0) to (2_500 to -325), (0 to Move.Strike.FARTHEST) to (-325 to 6_325))) {
            val missed = holed.struck(Move.Strike(DontBreakTheIce.tray, 9, said.first, said.second, HARDEST))

            assertEquals(lands, missed.tray().run { x to y })
            assertEquals(ann to holed.left(), missed.turn to missed.left())
            assertTrue("$lands: ${missed.left().map { missed.down(it) - holed.down(it) }}", missed.left().all { abs(missed.down(it) - holed.down(it)) < 10 })
        }
    }

    @Test
    fun aMalletOnTheBearsOwnBlockSinksItAndTheHardestDropsHim() {
        fun struck(fast: Int) = ice().struck(Move.Strike(DontBreakTheIce.tray, 9, 3_000, 3_000, fast))

        assertTrue("${struck(FIRM).down(BIG)}", struck(FIRM).down(BIG) in 40..200)
        assertEquals(Stage.BROKEN to listOf(ann), struck(HARDEST).run { stage to out })
    }

    /** A block mid-air would otherwise come down in the next turn, and the big one put out whoever only came after. */
    @Test
    fun whatStillFallsWhenPatienceRunsOutLandsBeforeTheTurnPasses() {
        val bare = ice().let { it.copy(ice = it.ice.copy(bodies = it.ice.bodies.mapIndexed { block, body -> if (block == BIG) body else gone(block) })) }
        val falling = checkNotNull(DontBreakTheIce.onward(bare.copy(stage = Stage.MOVING, ticks = PATIENCE)))
        assertEquals("not down within a tick", Stage.MOVING to null, falling.stage to falling.crash)

        val landed = generateSequence(falling) { state -> DontBreakTheIce.onward(state).takeIf { state.isStruck } }.last()
        assertEquals(Stage.BROKEN to listOf(ann), landed.stage to landed.out)
    }

    @Test
    fun aBlockThatNeverQuiteLiesStillInTheHeapHoldsUpATurnNoLongerThanPatienceLasts() {
        val jammed = ice().let { it.copy(ice = it.ice.copy(bodies = listOf(gone(0).run { copy(loose = loose?.copy(going = listOf(1.0, 0.0, 0.0))) }) + it.ice.bodies.drop(1)), target = 0) }
        fun after(ticks: Int) = checkNotNull(DontBreakTheIce.onward(jammed.copy(stage = Stage.MOVING, ticks = ticks)))

        assertEquals(Stage.MOVING to false, after(ticks = 0).run { stage to ice.isStill })
        assertEquals(Stage.AIMING to true, after(ticks = PATIENCE).run { stage to ice.isStill })
    }

    /** It has hardly moved in what is left of the tick, but hangs in the air. */
    @Test
    fun aBlockThatComesOutAsATickEndsStillFalls() {
        val heap = Heap(List(BLOCKS) { Body() }).apply {
            add(0, Body(down = SIDE))
            rest()
        }

        assertEquals(false, heap.loose(0)?.isAtRest)
        assertTrue(heap.isFalling)
    }

    @Test
    fun nothingHangsInTheAirOnceATurnIsOver() {
        for (struck in (carefully + atRandom + switching).flatten()) {
            assertEquals(emptyList<Int>(), struck.after.ice.bodies.indices.filter { block -> struck.after.ice.bodies[block].loose?.hasLanded == false })
        }
    }

    @Test
    fun aLightTapHardlyMovesTheBlocksAround() {
        val sunk = ice().struck(7, LIGHT)

        // It drags those beside it down by a millimeter at most
        assertTrue("${sunk.left().map { sunk.down(it) }}", (sunk.left() - 7).all { sunk.down(it) < 40 })
    }

    @Test
    fun aMalletOverASeamComesDownOnBothBlocksAndOneOffTheMiddleTiltsItsBlock() {
        val seam = ice().struck(7, FIRM, aside = 500)
        assertTrue("${seam.down(7)}, ${seam.down(8)}", seam.down(7) > 60 && seam.down(8) > 60)
        assertEquals("the one aimed at", 7, seam.target)

        val off = ice().struck(7, FIRM, aside = 300)
        assertTrue("${off.ice.pose(7)}", off.ice.pose(7).lean > 30)
    }

    @Test
    fun aBlockBesideAHoleLeansIntoItAndAStrikeOnItsHighSideTurnsItBack() {
        val holed = ice().struck(7, HARDEST).copy(turn = ann)
        // Toward the hole to its left, where nothing holds that side up
        val hanging = holed.struck(8, 4_000, aside = -300)
        val lean = hanging.ice.pose(8).lean
        assertTrue("it leans by $lean, down ${hanging.down(8)}", lean < -80 && !hanging.ice.bodies[8].isOut)

        val back = hanging.struck(8, 4_000, aside = 300).ice.pose(8).lean
        assertTrue("from $lean to $back", back > lean + 30)
    }

    /** However a block hangs, and whatever is left around it. */
    @Test
    fun theHardestStrikeOnItsMiddleAlwaysDropsABlock() {
        for (state in atRandom.flatMap { round -> round.map { it.before }.filterIndexed { strike, _ -> strike % 3 == 0 } }) {
            val random = Random(state.ice.fallen)
            val blocks = listOfNotNull(state.target) + List(2) { state.left().random(random) }

            for (block in blocks) {
                assertTrue("seed ${state.seed}, ${state.ice.fallen} fallen, block $block at ${state.ice.pose(block)}", state.copy(target = null).struck(block, HARDEST).ice.bodies[block].isOut)
            }
        }
    }

    /** In both games counted in films, 28 of the 32 small blocks were out before the bear fell. */
    @Test
    fun theBearStandsUntilAllButAStripOfTheIceIsGoneWhereNobodyStrikesWhatHoldsItUp() {
        val gone = carefully.map { round -> round.last { it.before.target == null }.before.ice.fallen }

        assertTrue("$gone", gone.all { it in 24..28 } && gone.average() >= 27)
    }

    @Test
    fun whereBlocksAreStruckAtRandomTheBearFallsSooner() {
        val gone = atRandom.map { round -> round.last { it.before.target == null }.before.ice.fallen }

        assertTrue("$gone", gone.all { it in 3..28 } && gone.average() in 10.0..24.0)
    }

    /** The last thing standing in the films: four small blocks and the big one from wall to wall, straight or with the big block between two halves that are a column apart. */
    @Test
    fun aStripOneBlockWideHoldsTheBigBlockUntilOneOfItsBlocksIsTappedThroughAndThenDropsAsOnePiece() {
        val straight = (0 until BIG).filter { column(it) == 2 }.toSet()
        val jogged = (0 until BIG).filter { column(it) == 2 && row(it) < 2 || column(it) == 3 && row(it) > 3 }.toSet()

        for (seed in 1L..4L) for (strip in listOf(straight, jogged)) {
            val standing = ice(seed).leaving(strip)
            assertEquals("seed $seed", strip.sorted(), standing.left())
            assertTrue("seed $seed: the big block is ${standing.down(BIG)} down, tilted ${standing.tilt(BIG)}", standing.down(BIG) < 150 && standing.tilt(BIG) < 5)

            val taps = generateSequence(standing) { it.struck(strip.first(), 1_700) }.takeWhile { it.stage == Stage.AIMING }.toList()
            val dropped = taps.last().struck(strip.first(), 1_700)
            assertTrue("seed $seed, after ${taps.size} taps: ${dropped.left()}", taps.size in 4..16 && dropped.stage == Stage.BROKEN && dropped.left().isEmpty())
        }
    }

    /** In films the big block sags before it falls, to 30 degrees and more over the last taps, with the bear leaning. */
    @Test
    fun theBigBlockSagsOverTheTapsThatBringItDown() {
        val sagged = carefully.map { round -> round.filter { it.before.had == round.last().before.had }.dropLast(1).maxOfOrNull { it.after.tilt(BIG) } ?: 0.0 }

        assertTrue("$sagged", sagged.count { it >= 15 } >= sagged.size / 2 && sagged.all { it <= 40 })
    }

    @Test
    fun whoeverDropsTheBearIsOutAndTheNextPlayerStartsOnNewIce() {
        val last = round(seed = 3, players = 3).last()
        val broken = last.after
        val dropped = broken.turn
        assertEquals(Stage.BROKEN, broken.stage)
        assertEquals(listOf(dropped), broken.out)
        assertEquals("drops the bear, and is out" to dropped, broken.said?.run { text to seat })
        assertEquals(null, DontBreakTheIce.outcome(broken))

        // The big block is heard as it lands, with the bear in its slot, and every small one that came down is
        val falling = last.before.striking(last.move)
        val crashed = falling.single { it.crash != null }
        assertEquals(crashed.crash, crashed.tray().crash)
        assertEquals(broken.ice.fallen - last.before.ice.fallen, falling.sumOf { it.hits.size })
        // Each tick tells of as many more on the table as it brought down, which is how two that land at the same moment of two ticks are both heard
        for ((before, after) in falling.zipWithNext()) assertEquals(after.hits.size + if (after.crash == null) 0 else 1, after.tray().landed - before.tray().landed)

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

        val turns = atRandom.flatMap { round -> round.map { it.after.ticks } }
        assertTrue("${turns.max()} at most, ${turns.average()}", turns.max() < 75 && turns.average() < 8)
    }

    /** Each step is shown for 66 milliseconds, and a phone may take a few times as long over one as this does. */
    @Test
    fun aGameOfFourIsPlayedAgainAlikeWithEachStepWorkedOutLongBeforeTheNext() {
        fun played() = generateSequence(DontBreakTheIce.start(4, Rules.DEFAULT, seed = 5) to Random(5)) { (state, random) ->
            val next = DontBreakTheIce.onward(state) ?: DontBreakTheIce.legalMoves(state, state.turn).takeIf { DontBreakTheIce.outcome(state) == null }?.let { moves ->
                val block = moves.random(random) as Move.Strike

                DontBreakTheIce.play(state, state.turn, strike(state, block.position - 1, random.nextInt(1_700, 5_000), random.nextInt(-250, 251), random.nextInt(-250, 251)))
            }

            next?.let { it to random }
        }.map { (state) -> state.toString().hashCode() }.toList()

        lateinit var again: List<Int>
        val first = played()
        val millis = measureTimeMillis { again = played() }

        assertEquals(first, again)
        assertTrue("${first.size} steps in $millis ms", first.size > 300 && millis < first.size * 15)
    }

    @Test
    fun whatFallsCountsForWhoeverStruck() {
        val oneRound = Rules.DEFAULT.with(DontBreakTheIce.oneRoundOption, true)
        val strikes = round(seed = 1, rules = oneRound)
        val results = DontBreakTheIce.results(ice(seed = 1, rules = oneRound), players = 2, *strikes.map { it.before.turn to it.move }.toTypedArray(), rules = oneRound)
        // Each turn: whose it was, how many blocks it knocked out, and whether it dropped the bear
        val turns = strikes.filter { it.after.target == null || it.after.stage == Stage.BROKEN }.map { Triple(it.before.turn, it.after.ice.fallen - it.before.had, it.after.stage == Stage.BROKEN) }
        fun each(count: (List<Triple<Seat, Int, Boolean>>) -> Int) = listOf(ann, bob).map { seat -> count(turns.filter { it.first == seat }) }

        assertEquals(each { own -> own.sumOf { it.second } }, results.line("Blocks knocked out"))
        assertEquals(each { own -> own.maxOf { it.second } }, results.line("Most in one turn"))
        assertEquals(each { own -> own.count { it.second == 1 && !it.third } }, results.line("Clean turns"))
    }
}
