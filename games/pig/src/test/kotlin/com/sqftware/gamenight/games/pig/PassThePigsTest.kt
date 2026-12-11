package com.sqftware.gamenight.games.pig

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Pig as LittlePig
import com.sqftware.gamenight.table.PigPose
import com.sqftware.gamenight.table.PigPose.DOT
import com.sqftware.gamenight.table.PigPose.JOWLER
import com.sqftware.gamenight.table.PigPose.PLAIN
import com.sqftware.gamenight.table.PigPose.RAZORBACK
import com.sqftware.gamenight.table.PigPose.SNOUTER
import com.sqftware.gamenight.table.PigPose.TROTTER
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.play
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PassThePigsTest : GameContract<LuckState>(PassThePigs) {
    private val ann = Seat(0)

    private fun count(one: PigPose, other: PigPose, isTouching: Boolean = false) = PassThePigs.count(PassThePigs.pigs(listOf(one, other), isTouching))

    private fun rolls(rules: Rules) = (1L..3000).map { seed -> PassThePigs.play(PassThePigs.start(2, rules, seed).copy(turn = ann), ann, Move.Roll(PassThePigs.dice)).dice.map { it as LittlePig } }

    @Test
    fun aPigInAPoseScoresForItWhateverSideTheOtherIsOn() {
        val rolls = listOf(RAZORBACK, TROTTER, SNOUTER, JOWLER).map { listOf(count(it, DOT), count(PLAIN, it)).distinct().single() }

        val expected = listOf(5 to "Razorback", 5 to "Trotter", 10 to "Snouter", 15 to "Leaning Jowler").map { (points, word) -> Roll.Scores(points, "rolls a $word, for $points") }
        assertEquals(expected, rolls)
    }

    @Test
    fun twoOfAPoseScoreDouble() {
        assertEquals(listOf(20, 20, 40, 60), listOf(RAZORBACK, TROTTER, SNOUTER, JOWLER).map { (count(it, it) as Roll.Scores).points })
        assertEquals("rolls a Double Snouter, for 40", count(SNOUTER, SNOUTER).said)
    }

    @Test
    fun twoPosesScoreBoth() = assertEquals(Roll.Scores(20, "rolls a Leaning Jowler and a Trotter, for 20"), count(JOWLER, TROTTER))

    @Test
    fun twoPigsOnTheSameSideAreASider() = assertEquals(listOf(1, 1), listOf(DOT, PLAIN).map { (count(it, it) as Roll.Scores).points })

    @Test
    fun oppositeSidesLoseTheTurn() = assertEquals(Roll.LosesTurn("pigs out"), count(DOT, PLAIN))

    @Test
    fun pigsThatTouchLoseTheWholeScore() = assertEquals(Roll.LosesAll("is makin' bacon"), count(SNOUTER, SNOUTER, isTouching = true))

    @Test
    fun whatEachRollIsWorthCanBeLookedUp() {
        val worths = PassThePigs.worths(Rules.DEFAULT)
        val expected = listOf(
            "Sider: 1", "Razorback: 5, two for 20", "Trotter: 5, two for 20", "Snouter: 10, two for 40", "Leaning Jowler: 15, two for 60",
            "Pig out: Lose the turn", "Makin' bacon: Lose it all",
        )

        assertEquals(expected, worths.map { "${it.name}: ${it.worth}" })
        assertEquals(worths.dropLast(1), PassThePigs.worths(Rules.DEFAULT.with(PassThePigs.touchingOption, false)))
    }

    @Test
    fun pigsLandOnTheirSidesMoreThanInAnyPoseAndOnTheirJowlsLeast() {
        val landed = rolls(Rules.DEFAULT).flatten().groupingBy { it.pose }.eachCount()

        assertEquals(listOf(DOT, PLAIN, RAZORBACK, TROTTER, SNOUTER, JOWLER), landed.entries.sortedByDescending { it.value }.map { it.key })
    }

    @Test
    fun pigsTouchOnlyNowAndThenAndOnlyWhereThatCounts() {
        assertTrue(rolls(Rules.DEFAULT).count { pigs -> pigs.any { it.isTouching } } in 10..60)
        assertEquals(0, rolls(Rules.DEFAULT.with(PassThePigs.touchingOption, false)).count { pigs -> pigs.any { it.isTouching } })
    }
}
