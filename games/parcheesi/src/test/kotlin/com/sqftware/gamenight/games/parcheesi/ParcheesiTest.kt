package com.sqftware.gamenight.games.parcheesi

import com.sqftware.gamenight.games.parcheesi.Parcheesi.roll
import com.sqftware.gamenight.games.parcheesi.Parcheesi.rolled
import com.sqftware.gamenight.games.parcheesi.Parcheesi.space
import com.sqftware.gamenight.games.parcheesi.Parcheesi.steps
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.outlines
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParcheesiTest : GameContract<ParcheesiState>(Parcheesi) {
    private val ann = Seat(0)
    private val bea = Seat(1)

    private val plain = Rules.DEFAULT.with(Parcheesi.bonuses, false)

    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    /** The rest are in START. */
    private fun at(vararg spots: Int) = spots.toList() + List(4 - spots.size) { START }

    /** What Bea's blue pawn counts a spot of Ann's as, half the track away. */
    private fun across(spot: Int) = (spot + 34) % 68

    /** Ann, who is green, is to roll against Bea. */
    private fun rolling(ann: List<Int>, bea: List<Int> = at(), rules: Rules = Rules.DEFAULT) = ParcheesiState(seed = 1, rules, this.ann, listOf(ann, bea), said = Notice(""))

    private fun rolled(first: Int, second: Int, ann: List<Int>, bea: List<Int> = at(), rules: Rules = Rules.DEFAULT) = rolling(ann, bea, rules).rolled(listOf(first, second))

    private val ParcheesiState.next get() = checkNotNull(Parcheesi.onward(this))
    /** Whose turn it is seen to be while nobody can do anything, and what is asked of them. */
    private val ParcheesiState.waiting get() = Parcheesi.waitingOn(this, able = emptySet()) to Parcheesi.view(this, turn).ask

    private val ParcheesiState.moves get() = Parcheesi.legalMoves(this, turn)

    /** Where the mover's pawns can go, from where. */
    private val ParcheesiState.ways get() = steps().map { spots[turn.index][it.index] to it.to }.toSet()

    private fun ParcheesiState.goes(vararg ways: Pair<Int, Int>): ParcheesiState = ways.fold(this) { state, (from, to) -> Parcheesi.play(state, state.turn, state.going(from, to)) }

    private fun ParcheesiState.going(from: Int, to: Int): Move {
        val move = moves.filterIsInstance<Move.Play>().single { it.from == space(turn, from) && it.to == space(turn, to) }

        return move.copy(positions = move.positions.take(1))
    }

    @Test
    fun aFiveOnADieOrAsTheSumEntersAPawnAndHasTo() {
        for ((first, second) in listOf(5 to 2, 2 to 5, 4 to 1, 3 to 2)) assertEquals("$first and $second", setOf(START to 0), rolled(first, second, at(10)).ways)

        assertEquals("the other die is still to be played", listOf(2), rolled(5, 2, at(10)).goes(START to 0).left)
        assertEquals("a sum uses both", bea, rolled(4, 1, at(10)).goes(START to 0).turn)
        assertEquals("a pawn for each", at(0, 0), rolled(5, 5, at()).goes(START to 0, START to 0).spots.first())
    }

    @Test
    fun withoutAFiveNoPawnEntersAndTheTurnIsSeenToPass() {
        val stuck = rolled(6, 3, at())

        assertEquals("rolls 6 and 3, and can't move", stuck.said.text)
        assertEquals(emptyList<Move>(), stuck.moves)
        assertEquals(bea to listOf(roll), stuck.next.run { turn to moves })
    }

    @Test
    fun aFiveThatCannotEnterMovesAPawn() {
        assertEquals("behind their own blockade", setOf(0 to 5, 0 to 2, 10 to 15, 10 to 12), rolled(5, 2, at(0, 0, 10)).ways)
        assertEquals("behind another's", setOf(10 to 15, 10 to 12), rolled(5, 2, at(10), at(across(0), across(0))).ways)
        assertEquals("with none in START", setOf(20 to 25, 20 to 22), rolled(5, 2, listOf(20, HOME, HOME, HOME)).ways)
    }

    @Test
    fun landingOnALonePawnSendsItBackAndEarns20ForOnePawn() {
        val captured = rolled(3, 4, at(10, 30), at(across(13))).goes(10 to 13)

        assertEquals(listOf(at(13, 30), at()), captured.spots)
        assertEquals("goes 3 and sends {1} back to START", captured.said.text)
        assertEquals("the dice come first", setOf(13 to 17, 30 to 34), captured.ways)

        val earned = captured.goes(30 to 34)
        assertEquals(ann to setOf(13 to 33, 34 to 54), earned.turn to earned.ways)
        assertEquals(bea, earned.goes(13 to 33).turn)
    }

    @Test
    fun aBonusThatNoPawnCanGoAllOfIsLost() {
        val captured = rolled(3, 1, at(52), at(across(55))).goes(52 to 55, 55 to 56)

        assertEquals("goes 1, but can't go 20", captured.said.text)
        assertEquals(emptyList<Move>(), captured.moves)
        assertEquals(bea, captured.next.turn)
    }

    @Test
    fun aBonusCanEarnAnother() {
        val home = rolled(3, 6, at(HOME - 23, 2), at(across(8))).goes(2 to 8, HOME - 23 to HOME - 20, HOME - 20 to HOME)

        assertEquals(ann to setOf(8 to 18), home.turn to home.ways)
    }

    @Test
    fun aPawnOnASafetySpaceIsSafeAndNoOtherColorSharesIt() {
        assertEquals(listOf(0, 7, 12, 17, 24, 29, 34, 41, 46, 51, 58, 63), (0..LAST).filter(::isSafe))

        assertEquals("but can be passed", setOf(5 to 8), rolled(2, 3, listOf(5, HOME, HOME, HOME), at(across(7))).ways)
        assertEquals("with one of its own color", at(7, 7), rolled(2, 6, at(5, 7)).goes(5 to 7).spots.first())
    }

    @Test
    fun aPawnThatEntersSendsBackALoneOneOnItsEnterSpace() {
        val entered = rolled(5, 1, at(), at(across(0))).goes(START to 0)

        assertEquals(listOf(at(0), at()), entered.spots)
        assertEquals("enters a pawn and sends {1} back to START", entered.said.text)
        assertEquals(setOf(1 to 21), entered.goes(0 to 1).ways)
    }

    @Test
    fun nobodyLandsOnABlockadeOrPassesIt() {
        assertEquals("another's", setOf(10 to 12), rolled(2, 6, at(10), at(across(13), across(13))).ways)
        assertEquals("another's, to its space", setOf(10 to 12), rolled(2, 3, listOf(10, HOME, HOME, HOME), at(across(13), across(13))).ways)
        assertEquals("their own", setOf(10 to 12, 13 to 15, 13 to 19), rolled(2, 6, at(10, 13, 13)).ways)
        assertEquals("their own on the red path", setOf(66 to 67, 66 to 69), rolled(1, 3, listOf(65, 66, 66, HOME)).ways)
    }

    @Test
    fun theTwoOfABlockadeMakeNoOtherTogetherUnlessTheyMay() {
        assertEquals("the other goes elsewhere", setOf(9 to 12), rolled(3, 3, at(6, 6)).goes(6 to 9).ways)
        assertEquals(setOf(9 to 12, 6 to 9), rolled(3, 3, at(6, 6), rules = Rules.DEFAULT.with(Parcheesi.togetherOption, true)).goes(6 to 9).ways)
        assertEquals("a third can", setOf(9 to 12, 3 to 6), rolled(3, 3, at(6, 6, 3)).goes(6 to 9).ways)

        val again = rolled(3, 3, at(6, 6, 20)).goes(6 to 9, 20 to 23)
        assertEquals("nor on the roll after a doublet", setOf(6 to 7, 9 to 10, 9 to 12, 23 to 24, 23 to 26), again.rolled(listOf(3, 1)).ways)
        assertEquals("but on a later turn", emptyList<Set<Int>>(), again.rolled(listOf(3, 1)).goes(9 to 12, 6 to 7).blockades)
    }

    @Test
    fun ofTwoPawnsOnASpaceTheOneThatGoesIsNotOfABlockadeThatBrokeUp() {
        val joined = rolled(6, 6, listOf(32, 32, 38, 42)).goes(32 to 33, 32 to 38)

        assertEquals(listOf(39, 38, 39, 42), joined.goes(38 to 39, 33 to 39).spots.first())
    }

    @Test
    fun aTurnThatGoesOnByItselfIsStillItsPlayers() {
        val stuck = rolled(3, 3, at())
        val third = rolling(at(10)).copy(doublets = 2).rolled(listOf(2, 2))
        val won = rolled(3, 3, listOf(HOME - 6, HOME, HOME, HOME), rules = plain).goes(HOME - 6 to HOME - 3, HOME - 3 to HOME)

        assertEquals("on a roll that nothing can use, and then for another", listOf(setOf(ann) to "", setOf(ann) to "Roll again"), listOf(stuck, stuck.next).map { it.waiting })
        assertEquals("before the penalty", setOf(ann) to "", third.waiting)
        assertEquals("not once it is won", emptySet<Seat>() to "", won.waiting)
    }

    @Test
    fun asManyNumbersAsCanBePlayedHaveToBe() {
        // Bea's blockade leaves the second pawn only the 1, so the first may not waste the 3 on it
        val rolled = rolled(3, 1, at(HOME - 3, 10), at(across(13), across(13)))
        assertEquals(setOf(HOME - 3 to HOME, 10 to 11), rolled.ways)

        val either = rolled(4, 3, at(HOME - 4, 10), at(across(13), across(13)))
        assertEquals("either, where only one can be", setOf(HOME - 4 to HOME, HOME - 4 to HOME - 1), either.ways)
        assertEquals("goes 3, but can't go 4", either.goes(HOME - 4 to HOME - 1).said.text)
        assertEquals(bea, either.goes(HOME - 4 to HOME - 1).next.turn)
    }

    @Test
    fun aPawnGetsHomeByTheExactNumberAndEarns10() {
        val fifth = LAST + 5
        assertEquals("the fifth red space is 3 from HOME", setOf(fifth to HOME, 20 to 23, 20 to 26), rolled(3, 6, at(fifth, 20)).ways)

        val home = rolled(3, 6, at(fifth, 20)).goes(fifth to HOME)
        assertEquals("gets a pawn HOME", home.said.text)
        assertEquals(setOf(26 to 36), home.goes(20 to 26).ways)
        assertEquals("past the end of the lap", setOf(LAST to LAST + 6, LAST to LAST + 4), rolled(6, 4, at(LAST)).ways)
    }

    @Test
    fun aDoubletRollsAgainEvenIfNothingCanMove() {
        val rolled = rolled(4, 4, at(10))
        assertEquals("only twice, with a pawn in START", listOf(4, 4), rolled.left)
        assertEquals(ann to listOf(roll), rolled.goes(10 to 14, 14 to 18).run { turn to moves })

        assertEquals(ann to listOf(roll), rolled(4, 4, at()).next.run { turn to moves })
    }

    @Test
    fun onceAllHaveLeftStartADoubletPlaysTheBottomsOfItsDiceTooAndAllOrNothing() {
        val rolled = rolled(6, 6, listOf(10, 20, 30, HOME))
        assertEquals(listOf(6, 6, 1, 1), rolled.left)
        assertEquals(ann to listOf(roll), rolled.goes(10 to 11, 11 to 17, 20 to 21, 30 to 36).run { turn to moves })

        val short = rolled(6, 6, listOf(HOME - 13, HOME, HOME, HOME))
        assertEquals("14 is one too many", emptyList<Move>(), short.moves)
        assertEquals(ann to short.spots, short.next.run { turn to spots })
    }

    @Test
    fun aThirdDoubletInARowSendsThePawnNearestHomeBackAndEndsTheTurn() {
        val third = rolling(listOf(40, LAST + 2, HOME, 10)).copy(doublets = 2).rolled(listOf(2, 2))
        assertEquals(emptyList<Move>(), third.moves)
        assertEquals("rolls double 2s, a third doublet", third.said.text)

        val back = third.next
        assertEquals(listOf(40, START, HOME, 10), back.spots.first())
        assertEquals(bea to 0, back.turn to back.doublets)

        assertEquals("with none on their way", listOf(at(HOME), at()) to bea, rolling(at(HOME)).copy(doublets = 2).rolled(listOf(2, 2)).next.run { spots to turn })
        assertEquals("without the penalty", listOf(2, 2), rolling(at(10), rules = Rules.DEFAULT.with(Parcheesi.penalty, false)).copy(doublets = 2).rolled(listOf(2, 2)).left)
        assertEquals("not in a row", 0, rolling(at(10)).copy(doublets = 2).rolled(listOf(2, 1)).doublets)
    }

    @Test
    fun withoutBonusMovesThereAreOnlyTheDice() {
        assertEquals(bea, rolled(3, 4, at(10), at(across(13)), plain).goes(10 to 13, 13 to 17).turn)
        assertEquals(bea, rolled(3, 4, at(HOME - 3, 10), rules = plain).goes(HOME - 3 to HOME, 10 to 14).turn)
        assertEquals(listOf(6, 6), rolled(6, 6, listOf(10, 20, 30, 40), rules = plain).left)
    }

    @Test
    fun whoeverHasAllFourHomeFirstWins() {
        val almost = rolled(3, 6, listOf(HOME - 3, HOME, HOME, HOME), at(HOME, 20))
        assertNull(Parcheesi.outcome(almost))
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bea))), Parcheesi.outcome(almost.goes(HOME - 3 to HOME)))
    }

    @Test
    fun theTableShowsWhatIsStillToBePlayed() {
        fun ParcheesiState.shown() = Parcheesi.view(this, bea).run {
            val dice = pile(Parcheesi.dice)!!

            dice.pieces.filterIndexed { at, _ -> at !in dice.faded }.map { if (it is Die) "${it.face}" else (it as OddDie).face } to ask
        }

        val rolled = rolled(6, 6, listOf(10, 20, 30, 40), at(across(16)))
        assertEquals("rolls double 6s, with 1s under them", rolled.said.text)
        assertEquals(listOf("6", "6", "1", "1") to "Go 6, 6, 1 and 1", rolled.shown())

        val captured = rolled.goes(10 to 16)
        assertEquals(listOf("6", "1", "1", "+20") to "Go 6, 1 and 1, then 20 more", captured.shown())
        assertEquals(listOf("+20") to "Go 20 more", captured.goes(20 to 26, 26 to 27, 27 to 28).shown())
    }

    @Test
    fun everySpaceIsOnTheBoardAndTheTrackIsTheSameForAll() {
        val spaces = Side.entries.flatMap { side -> (START..HOME).map { side.space(it).name } }.toSet()

        assertEquals(PrintedBoard.PARCHEESI.outlines.keys, spaces)
        assertEquals(Side.GREEN.space(17), Side.RED.space(0))
        assertEquals(Side.GREEN.space(34), Side.BLUE.space(0))
        assertEquals(Side.GREEN.space(51), Side.YELLOW.space(0))
    }

    @Test
    fun aPawnIsAllOnTheBoardWhereverItIs() {
        for (turned in Side.entries.indices) for (name in PrintedBoard.PARCHEESI.outlines.keys) {
            val place = PileId(name).place(turned)

            assertTrue("$name of $place", place.column >= 0 && place.row >= 0 && place.column + place.columns <= PrintedBoard.PARCHEESI.columns && place.row + place.rows <= PrintedBoard.PARCHEESI.rows)
        }
    }

    @Test
    fun theStatsTellWhoCapturedAndWhatWasEarned() {
        val start = rolled(3, 4, listOf(HOME - 27, HOME, HOME, HOME), at(across(HOME - 24)))
        val ways = listOf(HOME - 27 to HOME - 24, HOME - 24 to HOME - 20, HOME - 20 to HOME)
        val moves = ways.indices.map { ann to start.goes(*ways.take(it).toTypedArray()).run { going(ways[it].first, ways[it].second) } }
        val results = Parcheesi.results(start, players = 2, *moves.toTypedArray())

        assertEquals(listOf(4, 0), results.line("Pawns home"))
        assertEquals(listOf(1, 0), results.line("Captures"))
        assertEquals(listOf(0, 1), results.line("Sent back to START"))
        assertEquals(listOf(1, 0), results.line("Bonus moves"))
    }
}
