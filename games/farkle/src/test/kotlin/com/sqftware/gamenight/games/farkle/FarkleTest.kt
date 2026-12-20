package com.sqftware.gamenight.games.farkle

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FarkleTest : GameContract<FarkleState>(Farkle) {
    // Games are long, and there are many sizes of table
    override val seeds = 1L..2L

    private val ann = Seat(0)
    private val bob = Seat(1)

    /** There are far more ways to keep dice than to bank, and a player who takes any of them seldom banks. */
    override fun choose(snapshot: Snapshot, random: Random): Move? =
        snapshot.moves.firstOrNull { it is Move.Say && random.nextBoolean() } ?: super.choose(snapshot, random)

    /** Ann's turn, with [dice] just rolled and [points] kept before them. */
    private fun rolled(vararg dice: Int, points: Int = 0, anns: Int = 2_000, bobs: Int = 0, leader: Seat? = null, rules: Rules = Rules.DEFAULT): FarkleState {
        val start = Farkle.start(2, rules, seed = 1)
        val thrown = start.copy(turn = ann, scores = mapOf(setOf(ann) to anns, setOf(bob) to bobs), loose = dice.asList(), kept = List(6 - dice.size) { 1 }, points = points, stage = Stage.THROWN, leader = leader)

        return checkNotNull(Farkle.onward(thrown))
    }

    private fun FarkleState.keep(vararg positions: Int): FarkleState = Farkle.play(this, ann, Farkle.legalMoves(this, ann).single { it is Move.Play && it.positions == positions.asList() })

    private fun FarkleState.bank(): FarkleState = Farkle.play(this, ann, Farkle.legalMoves(this, ann).first { it is Move.Say })

    private fun FarkleState.keeps() = Farkle.legalMoves(this, ann).filterIsInstance<Move.Play>().associate { it.positions to it.word }

    private fun FarkleState.says() = Farkle.legalMoves(this, ann).filterIsInstance<Move.Say>().map { it.word }

    private fun FarkleState.score(seat: Seat) = scores.getValue(setOf(seat))

    private fun FarkleState.pile(id: PileId) = Farkle.view(this, bob).piles.single { it.id == id }

    private fun FarkleState.goals() = Farkle.view(this, bob).facts.filter { it.seats.isEmpty() }.map { "${it.label} ${it.value}".trim() }

    private fun FarkleState.faces(id: PileId) = pile(id).pieces.map { (it as OddDie).face }

    @Test
    fun aTurnStartsWithAllSixDice() {
        val start = rolled(2, 3, 4, 4, 6, points = 900)
        assertEquals(listOf(Farkle.roll), Farkle.legalMoves(start, bob))

        val thrown = Farkle.play(start, bob, Farkle.roll)
        assertEquals(listOf(6, 0, 0), listOf(thrown.loose.size, thrown.kept.size, thrown.points))
    }

    @Test
    fun anyDiceThatAllScoreMayBeKept() {
        val expected = mapOf(
            listOf(0) to "Keep 100, roll 5",
            listOf(4) to "Keep 50, roll 5",
            listOf(0, 4) to "Keep 150, roll 4",
            listOf(1, 2, 3) to "Keep 300, roll 3",
            listOf(0, 1, 2, 3) to "Keep 400, roll 2",
            listOf(1, 2, 3, 4) to "Keep 350, roll 2",
            listOf(0, 1, 2, 3, 4) to "Keep 450, roll 1",
        )

        assertEquals(expected, rolled(1, 3, 3, 3, 5, 2).keeps())
    }

    @Test
    fun allTheDiceThatScoreStartOutPickedSoThatOneTapRollsTheRest() {
        fun FarkleState.button() = Offer(Farkle.view(this, ann), Farkle.legalMoves(this, ann)).played?.word

        assertEquals("Keep 450, roll 1", rolled(1, 3, 3, 3, 5, 2).button())
        assertEquals("Keep 50, roll 1", rolled(5, 2).button())
        assertEquals("hot dice", "Keep 1,500, roll all 6", rolled(1, 2, 3, 4, 5, 6).button())
    }

    @Test
    fun onlyTheSeatInTurnMayMove() = assertEquals(emptyList<Move>(), Farkle.legalMoves(rolled(1, 2, 3, 3, 4, 6), bob))

    @Test
    fun keptDiceAreSetAsideAndTheRestRolled() {
        val kept = rolled(1, 3, 3, 3, 5, 2).keep(1, 2, 3)

        assertEquals(listOf("3", "3", "3"), kept.faces(Farkle.kept))
        assertEquals("+300", kept.pile(Farkle.kept).tally)
        assertEquals(3, kept.loose.size)
        assertEquals(Notice("keeps 300 and rolls 3 dice", ann), kept.said)
    }

    @Test
    fun diceOfDifferentRollsMakeNoSet() = assertEquals(mapOf(listOf(0) to "Keep 50, roll 1"), rolled(5, 2, points = 200).copy(kept = listOf(5, 5, 1, 1)).keeps())

    @Test
    fun onceAllSixScoreTheyAreAllRolledAgain() {
        val hot = rolled(5, 1, points = 400)
        assertEquals(Notice("has hot dice, worth 150", ann, Sound.CHEER), hot.said)
        assertEquals("Keep 150, roll all 6", hot.keeps()[listOf(0, 1)])

        val again = hot.keep(0, 1)
        assertEquals(listOf(6, 0, 550), listOf(again.loose.size, again.kept.size, again.points))
    }

    @Test
    fun bankingTakesAllThatScoresInTheLastRollAndPassesTheTurn() {
        val banked = rolled(1, 5, 4, 2, points = 300).bank()

        assertEquals(2_450, banked.score(ann))
        assertEquals(listOf("1", "5", "4", "2"), banked.faces(Farkle.dice))
        assertEquals(Notice("banks 450", ann), banked.said)
        assertEquals(listOf(Farkle.roll), Farkle.legalMoves(banked, bob))
    }

    @Test
    fun aRollThatScoresNothingLosesTheTurn() {
        val farkled = rolled(2, 3, 4, points = 300)

        assertEquals(Notice("farkles and loses 300", ann, Sound.BUST), farkled.said)
        assertEquals(listOf(2_000, 0), listOf(farkled.score(ann), farkled.score(bob)))
        assertEquals(listOf(Farkle.roll), Farkle.legalMoves(farkled, bob))
        assertEquals("farkles", rolled(2, 2, 3, 4, 6, 6).said.text)
    }

    @Test
    fun theFirstPointsToBankTakeEnoughInOneTurn() {
        val short = rolled(1, 2, 3, 4, points = 350, anns = 0)
        assertEquals(emptyList<String>(), short.says())
        assertEquals(listOf("First to 10,000", "Needs 50 more to bank"), short.goals())
        assertEquals(listOf("First to 10,000", "Needs 50 more to bank"), short.keep(0).goals())

        val enough = rolled(1, 2, 3, 4, points = 400, anns = 0)
        assertEquals(listOf("Bank 500"), enough.says())
        assertEquals(listOf("First to 10,000"), enough.goals())
        assertEquals(listOf("Bank 100"), rolled(1, 2, 3, 4, 4, 6, anns = 0, rules = Rules.DEFAULT.with(Farkle.openingOption, 0)).says())
    }

    @Test
    fun onceASeatReachesTheTargetEachOfTheOthersHasOneMoreTurn() {
        val led = rolled(1, 2, 3, 4, 4, 6, anns = 9_950, bobs = 9_000).bank()
        assertEquals("banks 100 and reaches 10,050! One last turn for everyone else", led.said.text)
        assertEquals(listOf(Farkle.roll), Farkle.legalMoves(led, bob))
        assertEquals(listOf("Last round, to beat 10,050"), led.goals())
        assertEquals(listOf("Last round, to beat 10,050", "Needs 400 more to bank"), rolled(1, 2, 3, 4, 4, 6, anns = 0, bobs = 10_050, leader = bob).goals())

        val last = rolled(1, 2, 3, 4, 4, 6, points = 1_000, anns = 9_000, bobs = 10_050, leader = bob).bank()
        assertNull(Farkle.outcome(last))
        assertEquals("banks 1,100", last.said.text)

        val over = checkNotNull(Farkle.onward(last))
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Farkle.outcome(over))
        assertEquals(Notice("wins the game", ann), over.said)
    }

    @Test
    fun aFarkleCostsWhatWasKeptInTheTurn() {
        val thrown = rolled(1, 5, points = 400, anns = 9_000, bobs = 10_050, leader = bob).copy(stage = Stage.THROWN)
        // One from which all six dice come up with nothing
        val seed = (1L..500).first { seed -> thrown.copy(seed = seed, stage = Stage.KEEPING).keep(0, 1).let { checkNotNull(Farkle.onward(it)) }.turn == bob }
        val results = Farkle.results(thrown.copy(seed = seed), players = 2, ann to Move.Play(Farkle.dice, listOf(0, 1), Farkle.kept, word = "Keep 150, roll all 6"))

        assertEquals(listOf(1, 0), results.line("Hot dice"))
        assertEquals(listOf(1, 0), results.line("Farkles"))
        assertEquals(listOf(550, 0), results.line("Points lost"))
    }

    @Test
    fun whatTheDiceAreWorthCanBeLookedUp() {
        fun threeOnes(rules: Rules) = Farkle.worths(rules).single { it.name == "Three 1s" }.worth

        assertEquals(listOf("300", "1,000"), listOf(Rules.DEFAULT, Rules.DEFAULT.with(Farkle.onesOption, 1_000)).map(::threeOnes))
    }
}
