package com.sqftware.gamenight.games.farkle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoringTest {
    private val boxed = Scoring(threeOnes = 300)

    private fun Scoring.points(vararg dice: Int) = of(dice.asList())?.points

    @Test
    fun onesAndFivesScoreByThemselves() {
        assertEquals(listOf(100, 200, 50, 100, 150), listOf(boxed.points(1), boxed.points(1, 1), boxed.points(5), boxed.points(5, 5), boxed.points(1, 5)))
    }

    @Test
    fun threeOfAKindScoreAHundredTimesTheirNumber() = assertEquals(listOf(300, 200, 300, 400, 500, 600), (1..6).map { boxed.points(it, it, it) })

    @Test
    fun largerSetsScoreTheSameWhateverTheirNumber() {
        for (face in 1..6) {
            assertEquals(listOf(1_000, 2_000, 3_000), (4..6).map { count -> boxed.of(List(count) { face })?.points })
        }
    }

    @Test
    fun allSixDiceCanScoreTogether() {
        assertEquals(Haul(1_500, "a straight"), boxed.of(listOf(3, 1, 6, 2, 5, 4)))
        assertEquals(Haul(1_500, "three pairs"), boxed.of(listOf(2, 3, 6, 2, 3, 6)))
        assertEquals(Haul(1_500, "four of a kind and a pair"), boxed.of(listOf(4, 4, 6, 4, 6, 4)))
        assertEquals(Haul(2_500, "two triplets"), boxed.of(listOf(2, 3, 2, 3, 2, 3)))
    }

    @Test
    fun setsAndSinglesOfOneRollAddUp() = assertEquals(Haul(550, "a 1, three 4s and a 5"), boxed.of(listOf(4, 1, 4, 5, 4)))

    @Test
    fun aDieThatScoresNothingIsWorthNothingWithOthersEither() {
        assertNull(boxed.points(2))
        assertNull(boxed.points(1, 2))
        assertNull(boxed.points(6, 6))
        assertNull(boxed.points(4, 4, 4, 6))
    }

    @Test
    fun whereThreeOnesScoreAThousandAFourthAddsToThem() {
        val generous = Scoring(threeOnes = 1_000)

        assertEquals(listOf(1_000, 1_100, 2_000), listOf(generous.points(1, 1, 1), generous.points(1, 1, 1, 1), generous.points(1, 1, 1, 1, 1)))
    }
}
