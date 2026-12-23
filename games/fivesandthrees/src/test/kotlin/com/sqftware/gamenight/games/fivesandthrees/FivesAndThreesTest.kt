package com.sqftware.gamenight.games.fivesandthrees

import com.sqftware.gamenight.games.fivesandthrees.FivesAndThrees.exactOption
import com.sqftware.gamenight.games.fivesandthrees.FivesAndThrees.hand
import com.sqftware.gamenight.games.fivesandthrees.FivesAndThrees.knock
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.DominoLine
import com.sqftware.gamenight.table.DominoLine.Companion.LEFT
import com.sqftware.gamenight.table.DominoLine.Companion.RIGHT
import com.sqftware.gamenight.table.DominoLine.Companion.START
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Pegboard.Companion.peg
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.counted
import com.sqftware.gamenight.table.dominoes
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.partners
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FivesAndThreesTest : GameContract<FivesAndThreesState>(FivesAndThrees) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)
    private val dan = Seat(3)

    /** Ann's turn, with a double six and then [line] to the right of it. */
    private fun turn(line: String, vararg hands: String, scores: List<Int> = emptyList(), rules: Rules = Rules.DEFAULT) = FivesAndThrees.deal(hands.map(::dominoes), rules = rules).let { state ->
        state.copy(line = DominoLine(Domino(6, 6), right = dominoes(line)), board = scores.foldIndexed(state.board) { index, board, score -> board.pegging(Seat(index), score) })
    }

    private fun FivesAndThreesState.moves(seat: Seat) = FivesAndThrees.legalMoves(this, seat)

    private fun FivesAndThreesState.make(seat: Seat, move: Move) = FivesAndThrees.making(this, seat, move)

    private fun playing(seat: Seat, position: Int, to: PileId, word: String? = null) = Move.Play(hand(seat), listOf(position), to, word = word)

    private fun FivesAndThreesState.play(seat: Seat, position: Int, to: PileId) = make(seat, playing(seat, position, to))

    private fun FivesAndThreesState.goOut(seat: Seat, to: PileId) = make(seat, playing(seat, 0, to, word = "Domino!"))

    private fun FivesAndThreesState.scores() = scores.values.toList()

    override fun checks(playthrough: Playthrough<FivesAndThreesState>): List<MatchCheck<FivesAndThreesState>> = super.checks(playthrough) + ::theTableHoldsExactlyTheSet

    private fun theTableHoldsExactlyTheSet(match: Match<FivesAndThreesState>, told: String) =
        assertEquals(told, Domino.set(6).counted(), match.state.run { hands.values.flatten() + boneyard + line.tiles }.counted())

    @Test
    fun twoGetSevenTilesAndMoreGetFive() =
        assertEquals(mapOf(2 to listOf(7, 7), 3 to listOf(5, 5, 5), 4 to listOf(5, 5, 5, 5)), FivesAndThrees.players.associateWith { players -> FivesAndThrees.start(players, Rules.DEFAULT, seed = 1).hands.values.map { it.size } })

    @Test
    fun everyFiveAndEveryThreeInATotalIsAPoint() =
        assertEquals(mapOf(3 to 1, 5 to 1, 6 to 2, 9 to 3, 10 to 2, 12 to 4, 15 to 8, 18 to 6, 20 to 4), (0..20).associateWith(::worth).filterValues { it > 0 })

    @Test
    fun anyTileMayStartAndScoresOnItsOwn() {
        val state = FivesAndThrees.deal(listOf(dominoes("5-5 4-3"), dominoes("6-6 5-4")))
        assertEquals(listOf(playing(ann, 0, START), playing(ann, 1, START)), state.moves(ann))

        val double = state.play(ann, 0, START)
        assertEquals(listOf(peg(2)) to emptyList<Move>(), double.moves(ann) to double.moves(bob))

        // Its other side is still open, across the line
        assertEquals(Notice("plays 5-4", bob), double.make(ann, peg(2)).play(bob, 1, LEFT).notice)
        assertEquals(bob, state.play(ann, 1, START).turn)
    }

    @Test
    fun aDoubleAtAnEndCountsWholeSoWhichOfTwoAlikeEndsATileGoesOnMatters() {
        val state = turn("6-3 3-6", "6-3 1-1", "0-0")

        assertEquals(listOf(playing(ann, 0, LEFT), playing(ann, 0, RIGHT)), state.moves(ann))
        assertEquals(listOf(9, 15), listOf(LEFT, RIGHT).map { state.play(ann, 0, it).line.open })
        assertEquals(listOf(peg(8)), state.play(ann, 0, RIGHT).moves(ann))
    }

    @Test
    fun aPlayerPegsTheirPointsBeforeTheNextOnePlays() {
        val made = turn("6-1", "1-3 0-0", "3-2 0-1").play(ann, 0, RIGHT)
        assertEquals(Notice("makes 15 for 8 points", ann) to listOf(0, 0), made.notice to made.scores())

        val pegged = made.make(ann, peg(8))
        assertEquals(listOf(8, 0), pegged.scores())
        assertEquals(bob to made.notice, pegged.turn to pegged.notice)
    }

    @Test
    fun whoCannotPlayKnocksAndNobodyDraws() {
        val state = turn("6-1", "2-2", "1-0")
        assertEquals(listOf(knock), state.moves(ann))

        val knocked = state.make(ann, knock)
        assertEquals(bob to Notice("knocks", ann, Sound.KNOCK), knocked.turn to knocked.notice)
    }

    @Test
    fun goingOutScoresOneMoreAndEndsTheHand() {
        val out = turn("6-1", "1-3", "0-0").goOut(ann, RIGHT)
        assertEquals(Notice("makes 15 for 8 points and goes out for 1 point", ann), out.notice)

        val over = out.make(ann, peg(9))
        assertEquals(null to listOf(9, 0), over.turn to over.scores())
        assertEquals(listOf(peg(1)), turn("6-1", "1-2", "0-0").goOut(ann, RIGHT).moves(ann))
    }

    @Test
    fun aTeamIsOutOnceBothPartnersAreAndWhoeverIsOutIsPassedOver() {
        val first = turn("6-1", "1-2", "2-4 0-0", "4-4", "0-1 5-5").goOut(ann, RIGHT)
        assertEquals(bob to Notice("plays 1-2", ann), first.turn to first.notice)
        assertEquals(listOf(cat, dan), listOf(ann, bob).map { FivesAndThrees.view(first, it).partners.single() })

        val blocked = first.play(bob, 0, RIGHT)
        val both = blocked.goOut(cat, RIGHT)
        assertEquals(Notice("makes 20 for 4 points and goes out for 1 point", cat), both.notice)
        assertEquals(null to mapOf(partners[0] to 5, partners[1] to 0), both.make(cat, peg(5)).run { turn to scores })

        val knocked = first.copy(hands = first.hands + (dan to dominoes("4-1 6-0"))).play(bob, 0, RIGHT).copy(turn = dan)
        assertEquals(bob, knocked.play(dan, 0, RIGHT).turn)
    }

    @Test
    fun aHandNobodyCanGoOnWithScoresNothingMore() {
        val blocked = turn("6-1", "1-1 3-3", "2-2").play(ann, 0, RIGHT)

        assertEquals(null to Notice("plays 1-1. Nobody can play, so the hand is over", ann), blocked.turn to blocked.notice)
        assertEquals(listOf(0, 0), blocked.scores())
    }

    @Test
    fun whoeverBlocksAHandStillPegsTheirTile() {
        val made = turn("6-1", "1-3 2-2", "4-4").play(ann, 0, RIGHT)
        assertEquals(listOf(listOf(peg(8)), emptyList()), listOf(ann, bob).map { made.moves(it) })

        val over = made.make(ann, peg(8))
        assertEquals(listOf(nextHand) to listOf(8, 0), over.moves(bob) to over.scores())
    }

    @Test
    fun theNextHandIsStartedByTheNextToTheLeftAndTheScoresStand() {
        val over = turn("6-1", "1-3", "0-0", "4-4").goOut(ann, RIGHT).make(ann, peg(9))
        val next = over.make(cat, nextHand)

        assertEquals(bob to listOf(9, 0, 0), next.turn to next.scores())
        assertEquals(DominoLine(), next.line)
    }

    @Test
    fun landingExactlyOnTheTargetWinsAtOnce() {
        val won = turn("6-1", "1-3 0-0", "3-2 0-1", scores = listOf(53, 60)).play(ann, 0, RIGHT).make(ann, peg(8))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), FivesAndThrees.outcome(won))
        assertNull(won.turn)
    }

    @Test
    fun pointsPastAnExactTargetAreLostWhole() {
        val over = turn("6-1", "1-3 0-0", "3-2 0-1", scores = listOf(54, 0)).play(ann, 0, RIGHT)
        assertEquals(Notice("makes 15 for 8 points, but needs exactly 7", ann), over.notice)
        assertEquals(bob to listOf(54, 0), over.turn to over.scores())

        val out = turn("6-1", "1-3", "3-2 0-1", scores = listOf(53, 0)).goOut(ann, RIGHT)
        assertEquals(null to listOf(53, 0), out.turn to out.scores())
    }

    @Test
    fun withoutAnExactFinishAnyPointsPastTheTargetWin() {
        val won = turn("6-1", "1-3 0-0", "3-2 0-1", scores = listOf(54, 0), rules = Rules.DEFAULT.with(exactOption, false)).play(ann, 0, RIGHT).make(ann, peg(8))

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))) to listOf(61, 0), FivesAndThrees.outcome(won) to won.scores())
    }

    @Test
    fun everyoneSeesEveryTileOnceTheHandIsOver() {
        fun FivesAndThreesState.seen(by: Seat) = FivesAndThrees.view(this, by).piles.filter { it.id.name == "hand" }.map { it.pieces }
        val state = turn("6-1", "1-3", "0-0 2-2")

        assertEquals(listOf(listOf(null), dominoes("0-0 2-2")), state.seen(bob))
        assertEquals(listOf(emptyList(), dominoes("0-0 2-2")), state.goOut(ann, RIGHT).make(ann, peg(9)).seen(ann))
    }
}
