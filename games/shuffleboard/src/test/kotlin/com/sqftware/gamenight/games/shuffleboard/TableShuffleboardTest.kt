package com.sqftware.gamenight.games.shuffleboard

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.wonBy
import org.junit.Assert.assertEquals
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
    fun aWeightThatHitsAnotherHeadOnStopsAndSendsItOn() {
        val struck = fresh().lying(at(0, end - 4.0)).copy(step = Step.AIM).pushed(push(2_500))

        assertTrue(struck.strikes > 0)
        assertTrue("${struck.disks.take(2).map { it.at }}", struck.disks[0].at.y > struck.disks[1].at.y + 0.3)
    }
}
