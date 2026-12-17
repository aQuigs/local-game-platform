package com.sqftware.gamenight.games.chinesecheckers

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChineseCheckersTest : GameContract<ChineseCheckersState>(ChineseCheckers) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    override val seeds = 1L..1L

    /** Marbles that wander never all arrive. */
    override fun choose(snapshot: Snapshot, random: Random): Move = checkNotNull(snapshot.sensibleMove(random))

    private fun turn(hers: List<Hex>, his: List<Hex> = emptyList()) = ChineseCheckersState(2, hers.associateWith { ann } + his.associateWith { bob }, ann, said = null)

    private fun ChineseCheckersState.goes(from: Hex): Set<Hex> =
        ChineseCheckers.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.from == from.pile }.mapTo(mutableSetOf()) { move -> star.single { it.pile == move.to } }

    private fun move(from: Hex, to: Hex) = Move.Play(from.pile, listOf(0), to.pile)

    @Test
    fun theStarHasSixPointsOfTenHolesAndEverySeatSeesItsOwnNearest() {
        assertEquals(121, star.size)
        assertEquals(List(6) { 10 }, (0 until 6).map { point(it).size })

        for (players in ChineseCheckers.players) {
            val start = ChineseCheckers.start(players, Rules.DEFAULT, seed = 1)

            for (seat in seats(players)) {
                val rows = ChineseCheckers.view(start, seat).piles.associate { it.id to (it.place as PilePlace.Cell).row }
                assertEquals("$players players, $seat", listOf(13, 13, 13, 13, 14, 14, 14, 15, 15, 16), start.marbles.filterValues { it == seat }.keys.map { rows.getValue(it.pile) }.sorted())
            }
        }
    }

    @Test
    fun aMarbleStepsToAnyEmptyHoleBesideIt() {
        val at = Hex(0, 0)

        assertEquals(at.beside.toSet(), turn(listOf(at)).goes(at))
        assertEquals(at.beside.drop(1).toSet(), turn(listOf(at), listOf(Hex(1, 0), Hex(2, 0))).goes(at))
    }

    @Test
    fun itHopsOverAnyonesAgainAndAgainAndIsSeenToAtEach() {
        val at = Hex(0, 0)
        val before = turn(listOf(at, Hex(1, 0)), listOf(Hex(2, 1)))
        assertEquals(at.beside.toSet() - Hex(1, 0) + Hex(2, 0) + Hex(2, 2), before.goes(at))

        val first = ChineseCheckers.play(before, ann, move(at, Hex(2, 2)))
        assertEquals(ann, first.marbles[Hex(2, 0)])

        val then = checkNotNull(ChineseCheckers.onward(first))
        assertEquals(setOf(Hex(1, 0), Hex(2, 1), Hex(2, 2)), then.marbles.keys)
        assertEquals(bob, then.turn)
        assertNull(ChineseCheckers.onward(then))
    }

    @Test
    fun itMayHopThroughAPointOfNoneOfItsOwnButNotStopThere() {
        assertTrue(Hex(-5, 4) !in turn(listOf(Hex(-4, 4))).goes(Hex(-4, 4)))

        val goes = turn(listOf(Hex(-4, 2)), listOf(Hex(-5, 3), Hex(-5, 4))).goes(Hex(-4, 2))
        assertTrue(Hex(-4, 4) in goes)
        assertTrue(Hex(-6, 4) !in goes)
    }

    @Test
    fun itStaysInThePointItWasGoingTo() {
        val at = Hex(1, -5)

        assertEquals(setOf(Hex(2, -5), Hex(2, -6)), turn(listOf(at)).goes(at))
    }

    @Test
    fun theFirstToFillThePointAcrossWins() {
        val goal = point(3)
        val won = ChineseCheckers.making(turn(goal - Hex(1, -5) + Hex(1, -4), listOf(Hex(0, 0))), ann, move(Hex(1, -4), Hex(1, -5)))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), ChineseCheckers.outcome(won))
    }

    @Test
    fun nobodyCanBlockAPointByStayingInItSinceAMarbleMaySwapPlacesWithThem() {
        val (from, stays) = Hex(1, -4) to Hex(1, -5)
        val swapped = ChineseCheckers.making(turn(point(3) - stays + from, listOf(stays)), ann, move(from, stays))
        assertEquals(bob, swapped.marbles[from])
        assertEquals(ann, swapped.winner)

        val far = Hex(1, -3)
        val hopped = ChineseCheckers.making(turn(listOf(far, from), point(3)), ann, move(far, stays))
        assertEquals(listOf(bob, ann, ann), listOf(far, from, stays).map(hopped.marbles::get))
    }

    @Test
    fun aMarbleSwapsOnlyOnceItsSideHasLeftHomeAndCanReachNoEmptyHole() {
        val (from, stays) = Hex(1, -4) to Hex(1, -5)

        assertTrue(stays in turn(listOf(from), point(3)).goes(from))
        assertTrue("with one still at home", stays !in turn(listOf(from, point(0).first()), point(3)).goes(from))
        assertTrue("with an empty hole beside it", stays !in turn(listOf(from), point(3) - Hex(2, -5)).goes(from))
    }

    @Test
    fun oneThatStaysDeepInAPointIsSwappedOutOfItRowByRow() {
        val inward = listOf(Hex(4, -7) to Hex(4, -8), Hex(3, -6) to Hex(4, -7), Hex(2, -5) to Hex(3, -6), Hex(1, -4) to Hex(2, -5))

        for (row in 0..2) {
            val stays = inward[row].second
            val end = inward.drop(row).fold(turn(point(3) - stays + Hex(1, -4), listOf(stays))) { state, (from, to) ->
                assertTrue("only farther in", state.goes(to).none { it in state.marbles })
                // His never moves by itself
                ChineseCheckers.making(state, ann, move(from, to)).copy(turn = ann)
            }

            assertEquals("from $stays", ann, end.winner)
        }

        val open = turn(point(3) - Hex(4, -8) - Hex(1, -5) + Hex(1, -4), listOf(Hex(4, -8)))
        assertTrue("with an empty hole to go to", Hex(4, -8) !in open.goes(Hex(4, -7)))
    }

    @Test
    fun noMarbleTakesThePlaceOfAnotherAnywhereElse() {
        assertTrue(Hex(1, 0) !in turn(listOf(Hex(0, 0)), listOf(Hex(1, 0))).goes(Hex(0, 0)))
        assertTrue("nor of its own side", Hex(1, -5) !in turn(listOf(Hex(1, -4), Hex(1, -5))).goes(Hex(1, -4)))
        assertTrue("nor beside it once it is there", Hex(2, -5) !in turn(listOf(Hex(1, -5)), listOf(Hex(2, -5))).goes(Hex(1, -5)))
    }

    /** A saved game resumes only where its state reads as it did when saved, from before its holes were a shared [Hex]. */
    @Test
    fun aStateReadsAsItAlwaysHasSoSavedGamesResume() {
        assertEquals(
            "ChineseCheckersState(players=2, marbles={Hole(right=0, down=-8)=Seat(index=0)}, turn=Seat(index=0), way=[], ahead=[], winner=null, said=null)",
            turn(listOf(Hex(0, -8))).toString(),
        )
    }
}
