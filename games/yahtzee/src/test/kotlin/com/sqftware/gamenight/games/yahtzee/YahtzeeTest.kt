package com.sqftware.gamenight.games.yahtzee

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YahtzeeTest : GameContract<YahtzeeState>(Yahtzee) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    /** One that chose at random would keep every die each time it rolled again. */
    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    override val statsBeyondRandomPlay = setOf("Yahtzees")

    private fun dice(faces: String) = faces.map { Die(it.digitToInt()) }

    private fun scored(vararg boxes: Pair<Box, Int>) = boxes.fold(Scored()) { scored, (box, points) -> scored.adding(points, box) }

    /** Every box used but the [open] ones, for nothing. */
    private fun allBut(vararg open: Box) = scored(*(Box.entries - open.toSet()).map { it to 0 }.toTypedArray())

    /** Ann's turn, once the dice have been rolled as [faces]. */
    private fun turn(faces: String, anns: Scored = Scored(), bobs: Scored = Scored(), rules: Rules = Rules.DEFAULT) =
        Yahtzee.start(2, rules, seed = 1).copy(scored = mapOf(ann to anns, bob to bobs), turn = ann, dice = dice(faces), rollsLeft = 2)

    private fun YahtzeeState.make(seat: Seat, move: Move) = Yahtzee.making(this, seat, move)

    private fun YahtzeeState.choices() = Yahtzee.legalMoves(this, ann).filterIsInstance<Move.Score>().associate { it.line to it.points }

    private fun YahtzeeState.written(line: String) = Yahtzee.view(this, bob).sheet!!.lines.single { it.label == line }.marks

    private fun assertPoints(box: Box, vararg points: Pair<String, Int>) = assertEquals(points.toMap(), points.associate { (faces, _) -> faces to box.points(dice(faces)) })

    @Test
    fun theUpperBoxesCountOnlyTheirOwnNumber() {
        assertPoints(Box.ONES, "11325" to 2, "23456" to 0)
        assertPoints(Box.SIXES, "66164" to 18)
    }

    @Test
    fun threeAndFourOfAKindCountAllTheDiceIfEnoughAreAlike() {
        assertPoints(Box.THREE_OF_A_KIND, "33314" to 14, "33312" to 12, "33333" to 15, "33112" to 0)
        assertPoints(Box.FOUR_OF_A_KIND, "44414" to 17, "44444" to 20, "44411" to 0)
    }

    @Test
    fun aFullHouseIsThreeOfOneNumberAndTwoOfAnother() = assertPoints(Box.FULL_HOUSE, "22555" to 25, "22551" to 0, "25555" to 0, "55555" to 0)

    @Test
    fun straightsAreNumbersInARowInAnyOrder() {
        assertPoints(Box.SMALL_STRAIGHT, "41326" to 30, "33456" to 30, "23452" to 30, "12345" to 30, "12356" to 0)
        assertPoints(Box.LARGE_STRAIGHT, "51324" to 40, "23456" to 40, "12346" to 0)
    }

    @Test
    fun aYahtzeeIsFiveAlikeAndChanceIsAnything() {
        assertPoints(Box.YAHTZEE, "44444" to 50, "44445" to 0)
        assertPoints(Box.CHANCE, "13466" to 20)
    }

    @Test
    fun aTurnStartsWithARollOfAllTheDiceAndNothingElse() {
        val start = Yahtzee.start(3, Rules.DEFAULT, seed = 1)
        assertEquals(listOf(Move.Roll(Yahtzee.dice)), Yahtzee.legalMoves(start, start.turn))
        assertEquals((0..4).toSet(), Yahtzee.view(start, ann).piles.single().faded)

        val rolled = start.make(start.turn, Move.Roll(Yahtzee.dice))
        assertEquals(List(5) { 1 }, rolled.rolls)
        assertEquals(emptySet<Int>(), Yahtzee.view(rolled, ann).piles.single().faded)
        assertEquals(Notice("has two rolls left", start.turn), Yahtzee.view(rolled, ann).notice)
    }

    @Test
    fun anySeatMayBeFirst() = assertEquals(setOf(0, 1, 2), (1L..50).map { Yahtzee.start(3, Rules.DEFAULT, it).turn.index }.toSet())

    @Test
    fun theDiceKeptStayAsTheyAreAndTheRestAreRolled() {
        val again = (1L..20).map { turn("16263").copy(seed = it).make(ann, Move.Roll(Yahtzee.dice, listOf(1, 3))) }

        assertTrue(again.all { it.dice[1].face == 6 && it.dice[3].face == 6 && it.rolls == listOf(1, 0, 1, 0, 1) })
        assertTrue(listOf(0, 2, 4).all { position -> again.map { it.dice[position] }.distinct().size > 1 })
    }

    @Test
    fun theDiceAreRolledThreeTimesAtMostAndThenScored() {
        val last = turn("12345").make(ann, Move.Roll(Yahtzee.dice, listOf(0))).make(ann, Move.Roll(Yahtzee.dice))

        assertEquals(Notice("has no rolls left", ann), Yahtzee.view(last, bob).notice)
        assertTrue(Yahtzee.legalMoves(last, ann).all { it is Move.Score })
        assertEquals(13, last.choices().size)
    }

    @Test
    fun diceAreScoredOnAnyLineNotYetUsedAndTheNextSeatRolls() {
        val turn = turn("22555", anns = scored(Box.CHANCE to 20))
        assertEquals(12, turn.choices().size)

        val after = turn.make(ann, Move.Score("Full house", 25))
        assertEquals(listOf("25", ""), after.written("Full house"))
        assertEquals(listOf("45", "0"), after.written("Total"))
        assertEquals(Notice("scores 25 on Full house", ann), Yahtzee.view(after, bob).notice)
        assertEquals(listOf(Move.Roll(Yahtzee.dice)), Yahtzee.legalMoves(after, bob))
    }

    @Test
    fun aSeatCannotWriteMoreThanItsDiceAreWorth() = assertTrue(Move.Score("Full house", 50) !in Yahtzee.legalMoves(turn("22555"), ann))

    @Test
    fun enoughInTheUpperHalfGetsABonus() {
        val close = turn("11166", anns = scored(Box.SIXES to 30, Box.FIVES to 20, Box.FOURS to 10))
        assertEquals(listOf("60/63", "0/63"), close.written("Bonus"))

        val enough = close.make(ann, Move.Score("Ones", 3))
        assertEquals("35", enough.written("Bonus").first())
        assertEquals("98", enough.written("Total").first())
    }

    @Test
    fun theBonusIsLostOnceTheUpperHalfIsUsedUp() = assertEquals("0", turn("11166", anns = allBut(Box.CHANCE)).written("Bonus").first())

    @Test
    fun anotherYahtzeeGetsABonusAndGoesOnItsOwnNumbersLine() {
        val turn = turn("44444", anns = scored(Box.YAHTZEE to 50))
        assertEquals(mapOf("Fours" to 20), turn.choices())

        val after = turn.make(ann, Move.Score("Fours", 20))
        assertEquals("150", after.written("Yahtzee").first())
        assertEquals("170", after.written("Total").first())
        assertEquals(Notice("scores 20 on Fours, and 100 for another Yahtzee", ann), Yahtzee.view(after, bob).notice)
    }

    @Test
    fun aYahtzeeWhoseOwnLineIsUsedCountsAsAnythingBelow() {
        val turn = turn("44444", anns = scored(Box.YAHTZEE to 50, Box.FOURS to 8, Box.CHANCE to 9))

        assertEquals(mapOf("3 of a kind" to 20, "4 of a kind" to 20, "Full house" to 25, "Small straight" to 30, "Large straight" to 40), turn.choices())
    }

    @Test
    fun aYahtzeeWithOnlyOtherNumbersLeftIsWorthNothing() = assertEquals(mapOf("Ones" to 0, "Sixes" to 0), turn("44444", anns = allBut(Box.ONES, Box.SIXES)).choices())

    @Test
    fun aYahtzeeLineUsedForNothingGetsNoBonusForAnother() {
        val after = turn("44444", anns = scored(Box.YAHTZEE to 0)).make(ann, Move.Score("Fours", 20))

        assertEquals(listOf("0", "20"), listOf("Yahtzee", "Total").map { after.written(it).first() })
    }

    @Test
    fun withoutTheHouseRuleAnotherYahtzeeIsLikeAnyDice() {
        val turn = turn("44444", anns = scored(Box.YAHTZEE to 50), rules = Rules.DEFAULT.with(Yahtzee.extrasOption, false))

        assertEquals(12, turn.choices().size)
        assertEquals(0, turn.choices()["Large straight"])
        assertEquals("70", turn.make(ann, Move.Score("Fours", 20)).written("Total").first())
    }

    @Test
    fun theHighestTotalWinsOnceEveryLineIsUsed() {
        val last = turn("12346", anns = allBut(Box.CHANCE), bobs = allBut().adding(5, Box.ONES))
        val over = last.make(ann, Move.Score("Chance", 16))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Yahtzee.outcome(over))
        assertEquals(Notice("wins the game", ann), Yahtzee.view(over, bob).notice)
    }

    @Test
    fun aPlayerAloneIsToldTheirTotal() {
        val last = turn("13466").copy(scored = mapOf(ann to allBut(Box.CHANCE)))

        assertEquals(Notice("You end with 20 points"), Yahtzee.view(last.make(ann, Move.Score(Box.CHANCE.label, 20)), ann).notice)
    }

    @Test
    fun anotherYahtzeeCountsWhereverItGoes() {
        val last = turn("55555", anns = allBut(Box.FIVES).adding(Box.YAHTZEE_POINTS, Box.YAHTZEE), bobs = allBut())
        val results = Yahtzee.results(last, players = 2, ann to Move.Score(Box.FIVES.label, 25))

        assertEquals(listOf(1, 0), results.line("Yahtzees"))
        assertEquals(listOf(125, null), results.line("Best turn"))
    }
}
