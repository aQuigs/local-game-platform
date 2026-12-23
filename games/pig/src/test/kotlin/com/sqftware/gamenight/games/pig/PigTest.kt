package com.sqftware.gamenight.games.pig

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PigTest : GameContract<LuckState>(Pig) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val roll = Move.Roll(Pig.dice)

    /** Ann's turn, with [points] rolled in it so far, if any. */
    private fun turn(points: Int = 0, anns: Int = 0, bobs: Int = 0, rules: Rules = Rules.DEFAULT): LuckState {
        val start = Pig.start(2, rules, seed = 1)

        return start.copy(turn = ann, scores = mapOf(setOf(ann) to anns, setOf(bob) to bobs), points = points)
    }

    private val twoDice = Rules.DEFAULT.with(Pig.twoDiceOption, true)

    private fun LuckState.score(seat: Seat) = scores.getValue(setOf(seat))

    private fun LuckState.tally() = Pig.view(this, bob).piles.single().tally

    private fun LuckState.notice() = Pig.view(this, bob).notice

    /** Ann's roll, from whichever seed comes to [faces]. */
    private fun LuckState.rolling(vararg faces: Int) = (1L..5000).map { Pig.play(copy(seed = it), ann, roll) }.first { it.dice == faces.map(::Die) }

    @Test
    fun aTurnStartsWithARoll() = assertEquals(listOf(roll), Pig.legalMoves(turn(), ann))

    @Test
    fun onlyTheSeatInTurnMayMove() = assertEquals(emptyList<Move>(), Pig.legalMoves(turn(points = 5), bob))

    @Test
    fun aRollAddsToTheTurnAndTheSeatMayRollOrHold() {
        val rolled = turn(points = 10).rolling(4)
        assertEquals("+10", rolled.tally())

        val counted = checkNotNull(Pig.onward(rolled))
        assertEquals("+14", counted.tally())
        assertEquals(0, counted.score(ann))
        assertEquals(listOf(Pig.hold, roll), Pig.legalMoves(counted, ann))
        assertEquals(Notice("rolls a 4", ann), counted.notice())
    }

    @Test
    fun holdingScoresTheTurnAndPassesIt() {
        val held = Pig.making(turn(points = 14, anns = 20), ann, Pig.hold)

        assertEquals(34, held.score(ann))
        assertEquals(listOf(roll), Pig.legalMoves(held, bob))
        assertEquals(Notice("holds and scores 14", ann), held.notice())
    }

    @Test
    fun aOneIsSeenBeforeItLosesTheTurn() {
        val rolled = turn(points = 14, anns = 20).rolling(1)
        assertEquals(ann, rolled.turn)
        assertEquals(Notice("is rolling", ann), rolled.notice())

        val lost = checkNotNull(Pig.onward(rolled))
        assertEquals(20, lost.score(ann))
        assertEquals(listOf(roll), Pig.legalMoves(lost, bob))
        assertEquals(Notice("rolls a 1 and loses 14", ann, Sound.BUST), lost.notice())
        assertEquals("", lost.tally())
    }

    @Test
    fun withTwoDiceARollAddsBothAndOneOneLosesTheTurn() {
        assertEquals(19, Pig.onward(turn(points = 10, rules = twoDice).rolling(4, 5))?.points)

        val lost = checkNotNull(Pig.onward(turn(points = 10, anns = 30, rules = twoDice).rolling(1, 5)))
        assertEquals(30, lost.score(ann))
        assertEquals(bob, lost.turn)
    }

    @Test
    fun twoOnesLoseTheWholeScore() {
        val lost = checkNotNull(Pig.onward(turn(points = 10, anns = 30, rules = twoDice).rolling(1, 1)))

        assertEquals(0, lost.score(ann))
        assertEquals(Notice("rolls two 1s and loses everything", ann, Sound.BUST), lost.notice())
    }

    @Test
    fun aSeatWithEnoughToWinHoldsOrRollsOn() {
        val enough = turn(points = 25, anns = 80, bobs = 90)
        assertEquals(listOf(Pig.hold, roll), Pig.legalMoves(enough, ann))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Pig.outcome(Pig.making(enough, ann, Pig.hold)))
    }

    @Test
    fun anySeatMayBeFirst() = assertEquals((0..7).toSet(), (1L..200).map { Pig.start(8, Rules.DEFAULT, it).turn.index }.toSet())

    @Test
    fun aLowerTargetWinsSooner() = assertNotNull(Pig.outcome(turn(anns = 50, rules = Rules.DEFAULT.with(Pig.targetOption, 50))))

    @Test
    fun aTurnThatIsLostCostsWhatWasRolledAndWithTwoOnesTheScoreToo() {
        val last = turn(points = 10, anns = 30, bobs = 95, rules = twoDice).copy(dice = listOf(Die(1), Die(1)), isRolling = true)
        // For Bob to win at once
        val seed = (1L..100).first { seed -> Pig.making(last.copy(turn = bob, points = 0, isRolling = false, seed = seed), bob, roll).points >= 5 }
        val results = Pig.results(last.copy(seed = seed), players = 2, bob to roll, bob to Pig.hold)

        assertEquals(listOf(40, 0), results.line("Points lost"))
        assertEquals(listOf(1, 0), results.line("Turns lost"))
        assertEquals(null, results.line("Best turn")?.first())
    }
}
