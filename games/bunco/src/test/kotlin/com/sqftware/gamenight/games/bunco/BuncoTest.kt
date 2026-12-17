package com.sqftware.gamenight.games.bunco

import com.sqftware.gamenight.table.Fact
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
import com.sqftware.gamenight.table.results
import org.junit.Assert.assertEquals
import org.junit.Test

class BuncoTest : GameContract<BuncoState>(Bunco) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)

    /** Ann's turn in [round] of a game of three, with these points in it. */
    private fun turn(round: Int = 3, anns: Int = 0, bobs: Int = 0, turnPoints: Int = 0) =
        Bunco.start(3, Rules.DEFAULT, seed = 1).copy(turn = ann, won = List(round - 1) { cat }, points = mapOf(setOf(ann) to anns, setOf(bob) to bobs, setOf(cat) to 0), turnPoints = turnPoints)

    /** Ann's dice, still, once they come to [faces]. */
    private fun BuncoState.rolling(vararg faces: Int) = checkNotNull(Bunco.onward(copy(dice = faces.toList(), isRolling = true)))

    private fun BuncoState.view() = Bunco.view(this, bob)

    private fun BuncoState.fact(label: String, seat: Seat) = view().facts.single { it.label == label && seat in it.seats }.value

    @Test
    fun onlyTheSeatInTurnRolls() {
        assertEquals(listOf(Bunco.roll), Bunco.legalMoves(turn(), ann))
        assertEquals(emptyList<Move>(), Bunco.legalMoves(turn(), bob))
    }

    @Test
    fun eachDieOfTheRoundsNumberScoresAndTheSeatRollsAgain() {
        val rolled = turn(anns = 4, turnPoints = 1).rolling(3, 5, 3)

        assertEquals(listOf(6, 0, 0), rolled.points.values.toList())
        assertEquals(Notice("rolls two 3s", ann), rolled.view().notice)
        assertEquals("+3", rolled.view().piles.single().tally)
        assertEquals(setOf(1), rolled.view().piles.single().faded)
        assertEquals(listOf(Bunco.roll), Bunco.legalMoves(rolled, ann))
    }

    @Test
    fun aRollWithoutTheNumberPassesTheDiceOn() {
        val passed = turn(anns = 4, turnPoints = 4).rolling(1, 5, 6)

        assertEquals(bob, passed.turn)
        assertEquals(listOf(4, 0, 0), passed.points.values.toList())
        assertEquals(Notice("rolls no 3s", ann), passed.view().notice)
        assertEquals("", passed.view().piles.single().tally)
        assertEquals(setOf(0, 1, 2), passed.view().piles.single().faded)
    }

    @Test
    fun aBuncoIsWorth21AndTheFuzzyDieAndWinsTheRound() {
        val bunco = turn(anns = 2).copy(fuzzy = bob).rolling(3, 3, 3)

        assertEquals(Notice("rolls a BUNCO!", ann, Sound.CHEER), bunco.view().notice)
        assertEquals(listOf(23, 0, 0), bunco.points.values.toList())
        assertEquals(listOf(1, 0, 0), bunco.buncos)
        assertEquals(Fact("Fuzzy die", seats = setOf(ann)), bunco.view().facts.last())
        assertEquals(listOf(Bunco.bell), Bunco.legalMoves(bunco, ann))
    }

    @Test
    fun threeOfAnotherNumberIsABabyBuncoWorthFive() {
        val baby = turn(anns = 4).rolling(5, 5, 5)

        assertEquals(listOf(9, 0, 0), baby.points.values.toList())
        assertEquals(Notice("rolls three 5s for a baby bunco", ann), baby.view().notice)
        assertEquals(emptySet<Int>(), baby.view().piles.single().faded)
        assertEquals(listOf(Bunco.roll), Bunco.legalMoves(baby, ann))
    }

    @Test
    fun whoeverReaches21RingsTheBellAndTheNextRoundStartsWithTheNextSeat() {
        val reached = turn(anns = 19, bobs = 12).rolling(3, 3, 1)
        assertEquals(Notice("rolls two 3s and reaches 21", ann), reached.view().notice)

        val rung = Bunco.making(reached, ann, Bunco.bell)
        assertEquals(Notice("wins round 3 and rings the bell", ann, Sound.TIME_UP), rung.view().notice)
        assertEquals(4, rung.round)
        assertEquals("1", rung.fact("Wins", ann))
        assertEquals(listOf(0, 0, 0), rung.points.values.toList())
        assertEquals(listOf(Bunco.roll), Bunco.legalMoves(rung, bob))
        assertEquals(setOf(0, 1, 2), rung.view().piles.single().faded)
    }

    @Test
    fun theMostRoundsWonWinsAndATieGoesToMoreBuncosThenMorePoints() {
        val last = turn(anns = 21).copy(won = listOf(ann, bob, bob, cat, cat), buncos = listOf(0, 1, 0), total = listOf(100, 80, 90))
        val over = Bunco.making(last, ann, Bunco.bell)

        assertEquals(outcomeOf(listOf(setOf(bob), setOf(ann), setOf(cat)), mapOf(0 to "more Buncos", 1 to "more points")), Bunco.outcome(over))
        assertEquals(Notice("wins on a tiebreaker", bob, Sound.TIME_UP), over.view().notice)
        assertEquals(listOf("2", "2", "2"), listOf(ann, bob, cat).map { over.fact("Wins", it) })
    }

    @Test
    fun aTurnEndedByAMissIsTheBestTurn() {
        val missing = turn(round = 6, bobs = 21, turnPoints = 7).copy(dice = listOf(1, 2, 3), isRolling = true)
        val results = Bunco.results(missing, players = 3, bob to Bunco.bell)

        assertEquals(listOf(7, null, null), results.line("Best turn"))
    }

    @Test
    fun aBabyBuncoThatWinsTheRoundIsCountedAndIsATurn() {
        val baby = turn(round = 6, anns = 17).copy(dice = listOf(5, 5, 5), isRolling = true)
        val results = Bunco.results(baby, players = 3, ann to Bunco.bell)

        assertEquals(listOf(1, 0, 0), results.line("Baby buncos"))
        assertEquals(listOf(5, null, null), results.line("Best turn"))
    }
}
