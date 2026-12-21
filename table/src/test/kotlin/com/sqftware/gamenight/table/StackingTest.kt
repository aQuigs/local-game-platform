package com.sqftware.gamenight.table

import com.sqftware.gamenight.table.BlockTower.Stage
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StackingTest {
    private val tower = Stacking.built(Random(1))

    private fun hand(tower: BlockTower = this.tower) = SteadyHand(tower, Random(1))

    /** How far each block gives that a finger taps, with all its host is told of it. */
    private val felt by lazy { tower.spare.associateWith { block -> hand().run { feel(block) to told } } }

    private val loose get() = felt.filterValues { (gave) -> gave > 2 }.keys
    private val tight get() = felt.filterValues { (gave) -> gave < 0.1 }.keys

    /** How far the block that has gone the farthest beside the one in hand is from where it was, in millimeters. */
    private fun SteadyHand.swayed() = stacking.blocks.filter { it.at != shows.held }.maxOf { hypot(it.x - shows.rest[it.at][0] / 1000.0, it.y - shows.rest[it.at][1] / 1000.0) }

    @Test
    fun aNewTowerStandsStillAsItIsTouched() {
        val hand = hand()

        hand.feel(tight.first())
        hand.tick(300)
        assertEquals(Stage.TAKE, hand.stacking.stage)
        assertTrue("${hand.swayed()}", hand.swayed() < 0.3)
    }

    @Test
    fun aLooseBlockGivesWithAScrapeAndATightOneDoesNotWithAKnock() {
        assertTrue("${loose.size} of ${felt.size} are loose", loose.size in 5..30)
        assertTrue("${tight.size} of ${felt.size} are tight", tight.size in 5..30)

        for ((block, feels) in felt) {
            val (gave, told) = feels
            if (block in loose) assertTrue("$block gave $gave", told.maxOf { it.rubs } > 25 && told.last().stuck == 0)
            if (block in tight) assertTrue("$block gave $gave", told.maxOf { it.rubs } < 25 && told.first().stuck > 0)
        }
    }

    @Test
    fun woodIsHeardToSlideForAsLongAndAsLoudAsABlockDoesAndNotInTheAir() {
        val hand = hand()
        val held = hand.stacking.blocks[loose.first()]
        val (ax, ay) = held.axes[0] to held.axes[1]
        var far = 0.0
        fun pulled(ticks: Int, by: Double) = List(ticks) {
            val (x, y) = held.x to held.y

            far += by
            hand.drag(ax * far, ay * far)
            hand.tick()
            hypot(held.x - x, held.y - y) / Stacking.TICK to hand.stacking.rubs
        }

        hand.hold(held.at, listOf(-37.4, 0.0, 0.0))
        val (slow, rest, quick, still) = listOf(pulled(40, by = 0.3), pulled(20, by = 0.0), pulled(12, by = 1.5), pulled(20, by = 0.0))
        for (seen in listOf(slow, quick)) assertTrue("$seen", seen.all { (fast, loud) -> fast < 5 || loud > 0 } && seen.takeLast(5).all { (_, loud) -> loud > 0 })
        for (seen in listOf(rest, still)) assertTrue("$seen", seen.drop(10).all { (fast, loud) -> fast < 1 && loud == 0 })
        assertTrue("quicker is louder: $slow, $quick", quick.last().second > 1.3 * slow.last().second)

        val carried = hand().apply {
            feel(held.at)
            draw(held.at)
            tick(300) { stacking.isWaiting }
        }.told.filter { it.stage == Stage.LAY && it.moved.getValue(held.at)[2] > tower.levels.size * WoodBlock.THICK * BlockTower.FINE }
        assertTrue("$carried", carried.size > 2 && carried.all { it.rubs == 0 })
    }

    @Test
    fun aBlockIsHeardToKnockInTheTickItComesDownOnTheTop() {
        val hand = hand()
        val held = hand.stacking.blocks[loose.first()]

        hand.draw(held.at)
        hand.tick(300) { hand.stacking.isWaiting }
        val before = hand.stacking.heard.knocked
        hand.release()
        val seen = List(120) {
            hand.tick()
            held.z to hand.stacking.heard.knocked
        }

        val down = seen.indexOfFirst { (high) -> high < seen.last().first + 0.5 }
        assertTrue("down in tick $down of $seen", seen.indexOfFirst { (_, knocked) -> knocked > before } in down - 1..down + 1)
    }

    @Test
    fun aBlockDrawnOutByItsEndIsTakenUpBesideTheTopAndLaidOnItWithATurnForTheNextPlayer() {
        val hand = hand()
        val block = loose.first()

        hand.feel(block)
        hand.draw(block)
        assertEquals(Stage.LAY, hand.stacking.stage)
        hand.tick(300) { hand.stacking.isWaiting }
        val held = hand.stacking.blocks[block]
        assertTrue("above the top", held.z > hand.stacking.blocks.filter { it.at != block }.maxOf { it.z } + 25)
        assertTrue("beside it", hypot(held.x, held.y) > 60)

        hand.lay(along = 0.0, across = 25.0)
        assertEquals(Stage.STOOD, hand.shows.stage)
        assertTrue(hand.shows.knocked > 0)
        val next = hand.shows.next()
        assertEquals(listOf(block), next.levels.last())
        assertEquals(1 to 0, next.turn to next.told)
        assertTrue("${next.rest[block]}", next.rest[block][2] / 1000.0 in 275.0..279.0)
    }

    @Test
    fun whatIsLetGoBesideTheTopStaysInHand() {
        val hand = hand()

        hand.draw(loose.first())
        hand.tick(300) { hand.stacking.isWaiting }
        hand.aim(80.0, 80.0)
        hand.release()
        hand.tick(100)
        assertTrue(hand.stacking.isWaiting)
        hand.lay(0.0, 0.0)
        assertEquals(Stage.STOOD, hand.shows.stage)
    }

    @Test
    fun aLevelThatLosesTooMuchBringsTheTowerDownAndEveryScreenSeesTheSameFall() {
        val low = tower.levels[2]
        val hands = generateSequence(hand()) { hand -> hand.shows.takeIf { it.stage == Stage.STOOD }?.let { hand(it.next()) } }
            .onEach { hand -> hand.pushOver(low) }
            .take(9)
            .toList()
        val fallen = hands.last().shows

        assertEquals(Stage.FELL, fallen.stage)
        val screens = List(2) { Stacking(fallen).apply { repeat(150) { tick() } } }
        val (one, other) = screens.map { screen -> screen.blocks.map { Triple(it.x, it.y, it.z) } }
        assertEquals(one, other)
        assertTrue("${one.count { it.third < 40 }} of ${one.size} are down", one.count { it.third < 40 } > 20)
        assertTrue(screens.first().isSettled(fallen))
        assertEquals("nothing else is heard of it", Stacking(fallen).heard, screens.first().heard)
        assertNull("nothing more is told of it", screens.first().report(fallen))
    }

    @Test
    fun aFallIsHeardHitByHitInTheTickOfEach() {
        val seen = Stacking(tower.toppled(tower.spare.first())).fall()

        // Whatever comes to a halt, or is thrown up, has hit something
        val stopped = seen.filter { it.stopped > 1000 }
        assertTrue("$stopped", stopped.size > 3 && stopped.all { it.hits.isNotEmpty() })
        assertTrue("$seen", seen.all { it.hits.size <= 3 && it.hits.all { loud -> loud in 10..100 } } && seen.sumOf { it.hits.size } > 20)
        assertTrue("silent until the first comes down on something", seen.takeWhile { it.stopped < 50 }.all { it.hits.isEmpty() })
        assertTrue("silent once it lies still", seen.takeLast(30).all { it.hits.isEmpty() })
    }

    /** A tick of a fall: how loud its hits are, and how much more slowly the block goes down at its end that lost the most of that. */
    private data class Seen(val hits: List<Int>, val stopped: Double)

    private fun Stacking.fall() = List(300) {
        val fast = blocks.map { it.vz }

        tick()
        Seen(hits, blocks.maxOf { it.vz - fast[it.at] })
    }

    /** Pushes one side of the tower at so low a level with no care at all. */
    private fun SteadyHand.pushOver(low: List<Int>) {
        val block = low.first { stacking.mayTake(it) }
        val at = stacking.blocks[block]
        val (x, y) = at.axes[3] to at.axes[4]

        hold(block, listOf(0.0, -12.0, 0.0))
        for (each in 1..80) {
            if (stacking.stage != Stage.TAKE) break
            drag(x * each * 2, y * each * 2)
            tick()
        }
        if (stacking.stage == Stage.TAKE) release()
        tick(60)
        if (stacking.stage == Stage.LAY) lay(0.0, 0.0)
    }

    @Test
    fun aScreenThatStartsOverMidTurnGoesOnFromWhatItsHostWasTold() {
        val hand = hand()
        val block = loose.first()
        fun again() = hand(hand.shows)

        hand.draw(block, far = 40.0)
        hand.tick(3)
        val drawn = again()
        assertEquals("a block half out is still there", hand.stacking.blocks[block].let { it.x to it.y }.let { (x, y) -> hypot(x, y) }, drawn.stacking.blocks[block].let { hypot(it.x, it.y) }, 0.1)
        hand.release()

        hand.draw(block)
        hand.tick(30)
        assertEquals(Stage.LAY, hand.shows.stage)
        val held = again()
        held.tick(300) { held.stacking.isWaiting }
        held.lay(0.0, 0.0)
        assertEquals("one in hand waits over the top again", Stage.STOOD, held.shows.stage)

        hand.tick(300) { hand.stacking.isWaiting }
        hand.aim(0.0, 0.0)
        hand.tick(40)
        hand.release()
        hand.tick(300) { hand.shows.stage == Stage.LEFT }
        val left = again()
        left.tick(400)
        assertEquals("one just let go of is waited for", Stage.STOOD, left.shows.stage)
    }

    @Test
    fun itsHostIsToldEachSecondUntilItShowsWhatItWasTold() {
        val stacking = Stacking(tower)
        fun reports(ticks: Int, shows: BlockTower) = (1..ticks).mapNotNull {
            stacking.tick()
            stacking.report(shows)
        }

        assertEquals("nothing of a tower nobody has touched", emptyList<BlockTower>(), reports(100, tower))
        stacking.hold(loose.first(), listOf(-37.0, 0.0, 0.0))
        stacking.tap(1.0, 0.0)
        val told = reports(60, tower)
        val last = told.last()
        assertEquals((1..told.size).toList(), told.map { it.told })
        assertTrue(!stacking.isSettled(tower) && stacking.isSettled(last))

        assertEquals(listOf(last, last), reports(120, tower))
        assertEquals(emptyList<BlockTower>(), reports(120, last))
    }

    @Test
    fun aFingerHasNoSayInWhatItMayNotTouch() {
        val block = loose.first()
        val other = tower.spare.first { it != block }
        fun Stacking.pressed(block: Int) = apply {
            hold(block, listOf(-37.0, 0.0, 0.0))
            tap(1.0, 0.0)
            repeat(60) { tick() }
        }
        fun Stacking.places() = blocks.map { Triple(it.x, it.y, it.z) }
        fun held() = hand().apply { draw(block) }.stacking
        fun fallen() = Stacking(tower.toppled(block)).apply { repeat(6) { tick() } }

        assertEquals("one of the top", Stacking(tower).places(), Stacking(tower).pressed(tower.levels.last().first()).places())
        for (touched in listOf(block, other)) {
            assertEquals("while one is in hand", held().apply { repeat(60) { tick() } }.places(), held().pressed(touched).places())
            assertEquals("as it falls", fallen().apply { repeat(60) { tick() } }.places(), fallen().pressed(touched).places())
        }
    }

    @Test
    fun aBlockLetGoJustShortOfFreeThatSlidesPastThatIsTakenAsItIsTouchedAgain() {
        val taken = loose.mapNotNull { block ->
            val hand = hand()
            val at = hand.stacking.blocks[block]
            val (x, y) = at.x to at.y
            val (ax, ay) = at.axes[0] to at.axes[1]

            hand.hold(block, listOf(-37.4, 0.0, 0.0))
            for (each in 1..100) {
                if (hand.stacking.stage != Stage.TAKE || hypot(at.x - x, at.y - y) > 60) break
                hand.drag(ax * minOf(4.0 * each, 95.0), ay * minOf(4.0 * each, 95.0))
                hand.tick()
            }
            if (hand.stacking.stage != Stage.TAKE) return@mapNotNull null
            hand.release()
            hand.tick(30)

            // No finger has to go anywhere for it to be taken
            hand.hold(block, listOf(-37.4, 0.0, 0.0))
            hand.tick()
            hand.takeIf { it.stacking.stage == Stage.LAY }
        }

        assertTrue("none slid on", taken.isNotEmpty())
        for (hand in taken) {
            hand.lay(0.0, 0.0)
            assertEquals(Stage.STOOD, hand.shows.stage)
        }
    }

    @Test
    fun onlyTheBlockBeingTakenMayDropAndAnyOtherEndsTheGame() {
        val hanging = tower.spare.reversed().map { tower.drawn(it, 68.0) }.first { hanging -> hand(hanging).apply { tick(240) }.shows.stage == Stage.LAY }
        val left = hand(hanging).apply { feel(tight.first()) }.apply { tick(240) }

        assertEquals(Stage.FELL, left.shows.stage)
        val alone = Stacking(left.shows).fall()
        assertTrue("a block that comes down by itself is heard as it does", alone.first { it.stopped > 1000 }.hits.isNotEmpty() && alone.sumOf { it.hits.size } in 1..9)
    }
}
