package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.wonBy
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TableShuffleboardTest : ShuffleboardContract(TableShuffleboard, behind = Move.Shoot.ALONG - 1) {
    @Test
    fun aWeightSlowsEvenlyAndAMediumPushStopsInTheScoringZones() {
        val stopped = fresh().pushed(push(2_500))
        val weight = stopped.last

        assertEquals(Step.STOPPED, stopped.step)
        assertTrue("${weight.at}", end - weight.at.y in 0.1..1.8)
        assertEquals(0.0, weight.at.x, 1e-3)
        assertEquals(0.0, weight.down, 0.0)
    }

    @Test
    fun aHardPushFallsOffTheEndIntoTheGutterAndSoftOneIsTakenOffShortOfTheFoulLine() {
        val off = fresh().pushed(push(9_000))
        assertEquals(bed.deep, off.last.down, 0.0)
        assertEquals("puts a weight in the gutter", off.said?.text)

        val short = fresh().pushed(push(300))
        assertEquals("is short of the foul line, so the weight comes off", short.said?.text)
        assertEquals(bed.deep, short.disks[0].down, 0.0)
    }

    @Test
    fun theOnlyWeightsAtTheNearEndAreThoseYetToBeSlid() {
        val gutter = bed.half + bed.gutter / 2
        val fell = listOf(-gutter, gutter).map { Slider(0, Vector(it, 0.9), down = bed.deep) }
        val out = checkNotNull(game.onward(fresh().lying(*(fell + at(1, 4.0) + at(0, 4.0) + at(1, 1.0)).toTypedArray())))
        val (near, far) = out.disks.withIndex().partition { (_, weight) -> weight.at.y < bed.limit }

        assertEquals(listOf(5, 6, 7), near.map { it.index })
        assertTrue("${far.map { it.value }}", far.all { (_, weight) -> weight.at.y > end - bed.limit })
        assertEquals("the one on the 1 stays", listOf(4), far.filter { it.value.down == 0.0 }.map { it.index })
        assertTrue(far.all { (n, weight) -> far.all { (m, other) -> n == m || (weight.at - other.at).length >= 2 * bed.radius - 1e-9 } })
    }

    @Test
    fun aWeightThatFellPastTheFarFoulLineStaysWhereItLanded() {
        val fell = fresh().pushed(push(9_000)).last

        assertTrue("${fell.at}", fell.at.y > end)
        assertEquals(bed.deep, fell.down, 0.0)
    }

    @Test
    fun aWeightScoresTheZoneItIsWhollyInAndFourHangingOverTheEnd() {
        val r = bed.radius
        assertEquals(listOf(4, 3, 2, 2, 1, 1, 0), listOf(r / 2, 0.1, 6 * INCH + r + 0.001, 6 * INCH + r - 0.001, 0.5, 1.79, 1.81).map { worth(at(0, it)) })
        assertEquals(0, worth(at(0, 0.1).copy(down = bed.deep)))
    }

    @Test
    fun theTableIsMarkedWithTheLinesItIsScoredBy() {
        val marked = Regex("""const float (\w+) = ([\d.]+) \* INCH;""").findAll(bed.shader).associate { it.groupValues[1] to it.groupValues[2].toDouble() * INCH }

        assertEquals(ZONES.take(2).map { (_, reach) -> reach }, listOf("THREE", "TWO").map(marked::getValue))
    }

    @Test
    fun onlyTheSideNearestTheEndScoresForWhatIsAheadOfTheOthersBest() {
        assertEquals(listOf(3), scoring(listOf(at(0, 0.1), at(1, 0.25), at(0, 1.0))).map(::worth))
        assertEquals(listOf(4, 2), scoring(listOf(at(1, 0.01), at(1, 0.25), at(0, 1.0))).map(::worth))
        assertEquals(emptyList<Int>(), scoring(listOf(at(0, end - 1.0), at(1, end - 2.0))))
    }

    @Test
    fun aRoundIsScoredOnceAllEightAreSlidAndWhoeverScoredGoesFirstNext() {
        val near = List(6) { at(it % 2, end - 1.0 - it * 0.1, 0.1) }
        val last = fresh().lying(*(near + at(1, 0.1) + at(0, 0.5)).toTypedArray())

        val stopped = checkNotNull(game.onward(last))
        assertEquals(Step.STOPPED, stopped.step)
        val scored = checkNotNull(game.onward(stopped))
        assertEquals(Step.SCORED, scored.step)
        assertEquals(listOf(0, 3), scored.sides.map(scored.scores::getValue))
        assertEquals(bob, scored.said?.seat)
        assertEquals("scores 3", scored.said?.text)

        val next = checkNotNull(game.onward(scored))
        assertEquals(Step.AIM, next.step)
        assertEquals(bob, next.shooter())
        assertEquals(1, next.round)
    }

    @Test
    fun inAFreeForAllOnlyWhoeverIsNearestTheEndScoresForWhatIsAheadOfEveryoneElsesBest() {
        val out = List(12) { at(it % 4, end - 1.0 - it * 0.1, 0.1) }
        val scored = free().scoredWith(*(out + at(0, 0.5) + at(1, 0.25) + at(2, 0.1) + at(3, 1.0)).toTypedArray())

        assertEquals(listOf(0, 0, 3, 0), scored.sides.map(scored.scores::getValue))
        assertEquals(cat, scored.said?.seat)
        assertEquals(cat, checkNotNull(game.onward(scored)).shooter())
    }

    @Test
    fun nobodyScoringInAFreeForAllHasTheNextPlayerSlideFirst() {
        val scored = free().scoredWith(*List(16) { at(it % 4, end - 2.0 - it * 0.1) }.toTypedArray())

        assertEquals(bob, checkNotNull(game.onward(scored)).shooter())
    }

    @Test
    fun nobodyScoringChangesTheHammer() {
        val scored = fresh().scoredWith(*List(8) { at(it % 2, end - 2.0 - it * 0.1) }.toTypedArray())

        assertEquals("Nobody scores this round", scored.said?.text)
        assertEquals(1, scored.first)
    }

    @Test
    fun theFirstSideToFifteenWins() {
        val scored = fresh().copy(scores = mapOf(setOf(ann) to 13, setOf(bob) to 14)).scoredWith(*(List(7) { at(it % 2, end - 1.0 - it * 0.1) } + at(1, 0.1)).toTypedArray())

        assertEquals(wonBy(listOf(bob)), game.outcome(scored))
        assertNull(game.onward(scored))
    }

    @Test
    fun partnersStandAtOppositeEndsSoThatOneOfEachSideSlidesARound() {
        val four = fresh(4)
        assertEquals(listOf(listOf(0, 1), listOf(2, 3)), listOf(four, four.copy(round = 1)).map { state -> listOf(state.shooter(0), state.shooter(1)).map { it.index } })
        assertEquals(listOf(game.shoot), game.legalMoves(fresh(), ann))
        assertEquals(emptyList<Move>(), game.legalMoves(fresh(), bob))
    }

    @Test
    fun aWeightSlidAlongASideDriftsSomeSixInchesTowardTheMiddleAsItSlows() {
        val rail = bed.half - bed.radius
        val slid = rest(Vector(rail, START), FULL)

        assertEquals(6.0, (rail - slid.at.x) / INCH, 0.5)
        assertTrue("${slid.at}", end - slid.at.y < 0.2)
        assertEquals(0.0, rest(Vector(0.0, START), FULL).at.x, 1e-9)
    }

    @Test
    fun aWeightThatComesToRestOnTheHollowOfTheTableStaysThere() {
        val lying = rest(Vector(0.2, START), FULL / 2, turns = 2.0)

        assertTrue("${lying.at}", lying.at.x < 0.19)
        assertEquals(lying, game.glide.slid(listOf(lying)).disks.single())
    }

    @Test
    fun aSpinningWeightCurlsTheOtherWayFromItsSpinTheMoreAsItSlows() {
        // By the model of a disk whose leading edge bears more as it slows, worked out over its face, where nothing else pulls it aside
        val counterclockwise = slide(Vector(0.0, START), 5.9, turns = 4.0, isFlat = true).toList()
        val clockwise = rest(Vector(0.0, START), 5.9, turns = -4.0, isFlat = true)
        val (halfway, last) = counterclockwise.first { it.at.y > counterclockwise.last().at.y / 2 } to counterclockwise.last()

        assertEquals(0.6, last.at.x / INCH, 0.03)
        assertTrue("${halfway.at.x / INCH}", halfway.at.x < last.at.x / 4)
        assertEquals(-last.at.x, clockwise.at.x, 1e-9)
        assertEquals(0.0, last.spins, 0.0)
    }

    @Test
    fun noTwistCurlsAWeightMoreThanThreeInchesOverTheTable() {
        val most = Move.Shoot.radians(Move.Shoot.MOST_TWIST) / (2 * PI)

        assertTrue(abs(rest(Vector(0.0, START), 5.8, turns = most, isFlat = true).at.x) < 3 * INCH)
    }

    @Test
    fun aTwistOfTheFingerSpinsTheWeightAndNoMoreThanAFingerCan() {
        val twisted = push(2_500, twist = Move.Shoot.AROUND)

        assertEquals(-2 * PI, fresh().setOff(twisted).spins - fresh().setOff(twisted.copy(twist = 0)).spins, 1e-9)
        assertTrue(game.shoot.covers(twisted.copy(twist = -Move.Shoot.MOST_TWIST)))
        assertFalse(game.shoot.covers(twisted.copy(twist = Move.Shoot.MOST_TWIST + 1)))
    }

    @Test
    fun aWeightThatHitsAnotherHeadOnStopsAndSendsItOn() {
        val struck = fresh().lying(at(0, end - 4.0)).copy(step = Step.AIM).pushed(push(2_500))

        assertTrue(struck.strikes > 0)
        assertTrue("${struck.disks.take(2).map { it.at }}", struck.disks[0].at.y > struck.disks[1].at.y + 0.3)
    }

    /**
     * A lone weight slid from [at] straight up the table, as fast as goes so far [along] it but for spin, and turning so many [turns] a second, a tick at a time
     * on the table or a moment at a time as if it were not hollow, until it comes to rest.
     */
    private fun slide(at: Vector, along: Double, turns: Double = 0.0, isFlat: Boolean = false): Sequence<Slider> {
        val glide = game.glide
        val start = Slider(0, at, Vector(0.0, sqrt(2 * glide.slowing * along)), spins = 2 * PI * turns)
        val slid = generateSequence(start) { if (isFlat) it.slid(glide.slowing, bed.radius, glide.leans, Vector.NONE) else glide.slid(listOf(it)).disks.single() }

        return slid.take(LONGEST).let { moments -> moments.takeWhile { it.isMoving } + moments.first { !it.isMoving } }
    }

    private fun rest(at: Vector, along: Double, turns: Double = 0.0, isFlat: Boolean = false) = slide(at, along, turns, isFlat).last()
}

/** Where a weight starts, at the near end, and as far as one goes that is slid the length of the table. */
private const val START = 0.03
private const val FULL = 6.2

/** How many ticks or moments a lone weight is given to come to rest, far more than any takes. */
private const val LONGEST = 100_000
