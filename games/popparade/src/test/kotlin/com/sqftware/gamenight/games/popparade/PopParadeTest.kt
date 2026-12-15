package com.sqftware.gamenight.games.popparade

import com.sqftware.gamenight.games.popparade.PopParade.hole
import com.sqftware.gamenight.games.popparade.PopParade.pop
import com.sqftware.gamenight.games.popparade.PopParade.steps
import com.sqftware.gamenight.games.popparade.PopParadeState.Stage
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PopDie
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PopParadeTest : GameContract<PopParadeState>(PopParade) {
    private val ann = Seat(0)
    private val bea = Seat(1)

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    /** The rest are at home. */
    private fun at(vararg spots: Int) = spots.toList() + List(4 - spots.size) { HOME }

    /** Ann, who is blue, has popped a [face] against Bea, who is purple, with the die yet to lie still. */
    private fun popped(face: Int, ann: List<Int>, bea: List<Int> = at(), rules: Rules = Rules.DEFAULT) =
        PopParade.start(2, rules, seed = 1).copy(turn = this.ann, spots = listOf(ann, bea), die = PopDie(face, x = 0, y = 0, turn = 2), pops = 1, stage = Stage.POPPING)

    private val PopParadeState.next get() = checkNotNull(PopParade.onward(this))

    /** Where the mover's pegs can go, from where. */
    private val PopParadeState.ways get() = steps().map { spots[turn.index][it.index] to it.to }.toSet()

    private fun PopParadeState.goes(from: Int, to: Int): PopParadeState {
        val index = spots[turn.index].indexOf(from)

        return PopParade.play(this, turn, Move.Play(hole(turn, from, index), listOf(0), hole(turn, to)))
    }

    /** What a spot of Ann's is for Bea, whose Start is half the road away. */
    private fun across(spot: Int) = (spot + 14) % 28

    @Test
    fun onlyASixStartsAPeg() {
        for (face in 1..5) {
            val stuck = popped(face, at()).next

            assertEquals("$face", bea to listOf(pop), stuck.turn to PopParade.legalMoves(stuck, bea))
        }
        assertEquals(listOf(at(START), at()), popped(6, at()).next.goes(HOME, START).spots)
        assertEquals("with one of one's own there", setOf(START to 6), popped(6, at(START)).ways)
    }

    @Test
    fun afterASixItsPlayerPopsAgainEvenWithoutAMove() {
        val moved = popped(6, at(3)).next.goes(3, 9)
        val stuck = popped(6, listOf(LAST - 1) + FINISH.take(3)).next

        for (again in listOf(moved, stuck)) assertEquals(ann to listOf(pop), again.turn to PopParade.legalMoves(again, ann))
        assertEquals(bea, popped(5, at(3)).next.goes(3, 8).turn)
    }

    @Test
    fun nothingMovesUntilTheDieLiesStill() {
        val popping = popped(4, at(3))

        assertNull(PopParade.view(popping, ann).piles.find { it.label == popping.hole(ann, 7).name })
        assertEquals("", PopParade.view(popping, ann).ask)
        assertEquals(setOf(ann), PopParade.waitingOn(popping, emptySet()))
        assertEquals("pops a 4", popping.next.said.text)
    }

    @Test
    fun whoeverIsLandedOnGoesHomeAndOnesOwnCannotBe() {
        val bumped = popped(3, at(10), at(across(13), 20)).next.goes(10, 13)

        assertEquals(listOf(at(13), listOf(HOME, 20, HOME, HOME)), bumped.spots)
        assertEquals("goes 3 and sends {1} home", bumped.said.text)
        assertEquals(setOf(13 to 16), popped(3, at(10, 13)).ways)
        assertEquals("on one's own Start too", at(), popped(6, at(), at(across(START))).next.goes(HOME, START).spots[1])
    }

    @Test
    fun aPegGetsIntoItsFinishByTheExactNumberAndCanGoFartherIn() {
        assertEquals(setOf(LAST - 1 to FINISH.first + 2), popped(4, at(LAST - 1)).ways)
        assertEquals("over another of one's own, which would go too far", setOf(LAST to FINISH.first + 2), popped(3, at(LAST, FINISH.first + 1)).ways)
        assertEquals("farther in, but not onto another", setOf(FINISH.first + 1 to FINISH.last), popped(2, at(LAST, FINISH.first + 1)).ways)
    }

    @Test
    fun withoutTheExactNumberAPegGoesAsFarInAsItCan() {
        val rules = Rules.DEFAULT.with(PopParade.isExact, false)

        assertEquals(setOf(LAST to FINISH.last), popped(1, at(LAST), rules = rules).ways)
        assertEquals(setOf(LAST to FINISH.last - 1), popped(5, at(LAST, FINISH.last), rules = rules).ways)
        assertEquals(setOf(20 to 25), popped(5, at(20), rules = rules).ways)
    }

    @Test
    fun aOneCanStartAPegOfEveryoneElse() {
        val rules = Rules.DEFAULT.with(PopParade.onesStartOthers, true)
        val started = popped(1, at(across(START), 5), rules = rules).next

        assertEquals(listOf(listOf(HOME, 5, HOME, HOME), at(START)), started.spots)
        assertEquals("pops a 1, which starts a peg for {1} and sends {0} home" to bea, started.said.text to started.turn)

        val four = PopParade.start(4, rules, seed = 1).copy(turn = ann, die = PopDie(1, x = 0, y = 0, turn = 0), stage = Stage.POPPING)
        assertEquals("pops a 1, which starts a peg for {1}, {2} and {3}", four.next.said.text)
        assertEquals(listOf(at()) + List(3) { at(START) }, four.next.spots)
        assertEquals(setOf(5 to 6), popped(1, at(5), at()).next.ways)
    }

    @Test
    fun aOneThatCanStartNobodyMovesAPegSoTheLastOneIsNeverStuck() {
        val stuck = popped(1, listOf(LAST) + FINISH.drop(1), at(START), Rules.DEFAULT.with(PopParade.onesStartOthers, true)).next

        assertEquals(FINISH.toSet(), stuck.goes(LAST, FINISH.first).spots[0].toSet())
    }

    @Test
    fun theFirstWithEveryPegInItsFinishWinsAndTheOthersPlaceByHowFarTheyCame() {
        val before = PopParade.start(3, Rules.DEFAULT, seed = 1)
        val won = before.copy(spots = listOf(FINISH.toList(), at(FINISH.first), at(FINISH.first, 20)))

        assertNull(PopParade.outcome(before))
        assertEquals(Outcome(listOf(setOf(ann), setOf(Seat(2)), setOf(bea)), mapOf(1 to "pegs farther along")), PopParade.outcome(won))
    }

    @Test
    fun theStatsTellWhoSentWhomHome() {
        val aOneNext = generateSequence(0L) { it + 1 }.first { PopDie.popped(Random(it)).face == 1 }
        val start = popped(6, listOf(LAST - 6) + FINISH.drop(1), at(across(LAST))).copy(seed = aOneNext)

        fun going(from: Int, to: Int) = ann to Move.Play(start.hole(ann, from), listOf(0), start.hole(ann, to))
        val results = PopParade.results(start, players = 2, going(LAST - 6, LAST), ann to pop, going(LAST, FINISH.first))

        assertEquals(listOf(1, 0), results.line("Sent others home"))
        assertEquals(listOf(0, 1), results.line("Sent home"))
        assertEquals(listOf(4, 0), results.line("Pegs in Finish"))
    }

    @Test
    fun everyHoleIsAPlaceOfItsOwnOnTheBoard() {
        val holes = Side.entries.flatMap { side -> (0..3).map { side to (HOME to it) } + (0..FINISH.last).map { side to (it to 0) } }
            .groupBy({ (side, hole) -> side.label(hole.first, hole.second) }) { (side, hole) -> side.place(hole.first, hole.second, isTaken = false) }

        assertEquals("16 at home, 28 around and 16 in to the middle", 60, holes.size)
        assertEquals(60, holes.values.map { it.distinct().single() }.distinct().size)
        assertTrue(holes.values.flatten().all { it.column >= 0 && it.row >= 0 && it.column + it.columns <= PrintedBoard.POPPER.columns && it.row + it.rows <= PrintedBoard.POPPER.rows })
        assertEquals("the first and last of each kind, as they are drawn", listOf(71 to 42, 131 to 42, 54 to 26, 148 to 26, 49 to 49, 76 to 76), listOf(HOME to 0, HOME to 3, START to 0, 5 to 0, FINISH.first to 0, FINISH.last to 0).map { (spot, index) -> Side.PURPLE.place(spot, index, isTaken = false).let { it.column + it.columns / 2 to it.row + it.rows / 2 } })
        assertEquals("the sides are a quarter of the road apart", listOf(0, 7, 14, 21), Side.entries.map { it.space(START) })
    }
}
