package com.sqftware.gamenight.games.hearts

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.making
import com.sqftware.gamenight.cards.nextHand
import com.sqftware.gamenight.cards.playable
import com.sqftware.gamenight.cards.playing
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeartsContractTest : CardGameContract<HeartsState>(Hearts)

class HeartsTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    private fun dealt(vararg hands: String, target: Int = 100) = hands.map(::cards).let { Hearts.deal(it, standardDeck() - it.flatten().toSet(), target) }

    private fun HeartsState.playing(text: String) = Hearts.playing(this, text)

    private fun HeartsState.scoring(vararg points: Int) = copy(scores = seats(points.size).associate { setOf(it) to points[it.index] })

    /** Every seat passes the first three cards of its hand. */
    private fun HeartsState.passing() = tricks.playing.fold(this) { state, seat ->
        Hearts.making(state, seat, CardMove.Play(Tricks.hand(seat), listOf(0, 1, 2), Hearts.passed(seat)))
    }

    private fun HeartsState.held(seat: Seat) = tricks.table[Tricks.hand(seat)]

    /** The hand of [count] players' game dealt [number]th, before any card of it is passed. */
    private fun hand(count: Int, number: Int) = (2..number).fold(Hearts.start(count, Rules.DEFAULT, seed = 1)) { state, _ -> Hearts.play(state, a, nextHand) }

    @Test
    fun thePackIsDealtOutEvenlyLessTheTwosThatWouldBeLeftOver() {
        val outOfPlay = mapOf(3 to "2D", 4 to "", 5 to "2C 2D")

        for ((players, out) in outOfPlay) {
            val dealt = Hearts.start(players, Rules.DEFAULT, seed = 1)

            assertEquals(cards(out), dealt.tricks.table[Tricks.undealt])
            assertEquals(setOf((52 - cards(out).size) / players), seats(players).map { dealt.held(it).size }.toSet())
        }
    }

    @Test
    fun cardsArePassedLeftThenRightThenAcrossAmongFourAndThenNotAtAll() {
        val ways = mapOf(3 to listOf(1, 2, null, 1), 4 to listOf(1, 3, 2, null, 1), 5 to listOf(1, 4, null, 1))

        for ((players, hands) in ways) {
            hands.forEachIndexed { index, on ->
                val dealt = hand(players, index + 1)
                assertEquals(on != null, dealt.passing)

                if (on != null) {
                    assertEquals(Notice("gets the 3 cards you pick", Seat(on)), Hearts.notice(dealt, a))
                    assertTrue(dealt.passing().held(Seat(on)).containsAll(dealt.held(a).take(3)))
                }
            }
        }
    }

    @Test
    fun everySeatPicksAnyThreeCardsAtOnceAndPlayStartsOnceAllHave() {
        val dealt = hand(count = 4, number = 1)
        val pass = CardMove.Play(Tricks.hand(b), listOf(0, 4, 12), Hearts.passed(b))

        assertEquals(List(4) { 286 }, seats(4).map { Hearts.legalMoves(dealt, it).toSet().size })

        val picked = Hearts.making(dealt, b, pass)

        assertEquals(emptyList<CardMove>(), Hearts.legalMoves(picked, b))
        assertNull(Hearts.notice(picked, b))
        assertEquals(listOf(0, 4, 12).map(dealt.held(b)::get), Hearts.view(picked, b).piles.single { it.id == Hearts.passed(b) }.cards)
        assertEquals(listOf(null, null, null), Hearts.view(picked, c).piles.single { it.id == Hearts.passed(b) }.cards)

        val started = dealt.passing()

        assertFalse(started.passing)
        assertEquals(List(4) { 13 }, seats(4).map { started.held(it).size })
        assertEquals(cards("2C").toSet(), Hearts.playable(started, seats(4).single { Hearts.legalMoves(started, it).isNotEmpty() }))
    }

    @Test
    fun theLowestClubLeads() {
        val dealt = dealt("9C 2H", "KS 5C 8C 2D", "6C 3D")

        assertEquals(cards("5C").toSet(), Hearts.playable(dealt, b))
    }

    @Test
    fun noPointsArePlayedToTheFirstTrickUnlessAHandHoldsNothingElse() {
        val led = dealt("2C 3D", "KH QS 4D", "AH JH").playing("2C")

        assertEquals(cards("4D").toSet(), Hearts.playable(led, b))
        assertEquals(cards("AH JH").toSet(), Hearts.playable(led.playing("4D"), c))
    }

    @Test
    fun aHeartLeadsOnlyOnceOneIsPlayedOrForWantOfAnythingElse() {
        val dealt = dealt("2C 3D 9H", "AC 5H KD", "3C 6H 7D").playing("2C AC 3C")
        assertEquals(cards("KD").toSet(), Hearts.playable(dealt, b))

        val broken = dealt("2C 9H 8D", "KC QS KH KD", "3C 6D 5H").playing("2C KC 3C QS 6D 9H")
        assertEquals(cards("KH KD").toSet(), Hearts.playable(broken, b))

        // The queen of spades is no heart
        val queenPlayed = dealt("2C AS 9H 8D", "3C 4D 7H", "4C QS 5H").playing("2C 3C 4C")
        assertEquals(cards("QS").toSet(), Hearts.playable(queenPlayed, c))
        assertEquals(cards("8D").toSet(), Hearts.playable(queenPlayed.playing("QS AS 4D"), a))

        val onlyHearts = dealt("2C 3D", "AC 5H", "3C 6H").playing("2C AC 3C")
        assertEquals(cards("5H").toSet(), Hearts.playable(onlyHearts, b))
    }

    @Test
    fun heartsCostAPointEachAndTheQueenOfSpadesThirteenOnceTheHandIsOver() {
        val taken = dealt("2C AS 9D", "KC QS 4D", "3C 5H KD").scoring(40, 2, 3).playing("2C KC 3C QS 5H AS")

        assertEquals(Notice("wins the trick", a), Hearts.notice(taken, b))
        assertEquals(listOf(40, 2, 3), taken.scores.values.toList())
        assertEquals(listOf("14", "0", "0"), Hearts.facts(taken, b).filter { it.label == "This hand" }.map(Fact::value))

        val over = taken.playing("9D 4D KD")

        assertEquals(listOf(54, 2, 3), over.scores.values.toList())
        assertEquals(Notice("takes 14 points", a), Hearts.notice(over, b))
        assertEquals(List(3) { listOf(nextHand) }, seats(3).map { Hearts.legalMoves(over, it) })
    }

    @Test
    fun nextHandDealsAgainAndKeepsTheScores() {
        val next = Hearts.making(dealt("2C", "3C", "4H").scoring(1, 2, 3).playing("2C 3C 4H"), c, nextHand)

        assertTrue(next.passing)
        assertEquals(listOf(1, 3, 3), next.scores.values.toList())
        assertEquals(listOf(0, 0, 0), seats(3).map(next.tricks::taken))
    }

    @Test
    fun aSeatThatTakesEveryPointShootsTheMoon() {
        val dealt = dealt("2C", "3C", "4C", "AC QS 2H 3H 4H 5H 6H 7H 8H 9H 10H JH QH KH AH")
        val allButWon = dealt.copy(tricks = dealt.tricks.copy(table = dealt.tricks.table.move(Tricks.hand(d), (1..14).toList(), Tricks.won(d))))
        val over = allButWon.playing("2C 3C 4C AC")

        assertEquals(Notice("shoots the moon!", d), Hearts.notice(over, a))
        assertEquals(listOf(26, 26, 26, 0), over.scores.values.toList())
    }

    @Test
    fun theGameEndsWhenASeatReachesTheTargetAndTheLowestScoreWins() {
        val last = dealt("2C", "3C", "4H", target = 50).scoring(20, 49, 30)
        val over = last.playing("2C 3C 4H")

        assertEquals(Outcome(listOf(setOf(a), setOf(c), setOf(b))), Hearts.outcome(over))
        assertEquals(Notice("wins the game", a), Hearts.notice(over, b))
        assertEquals(emptyList<CardMove>(), Hearts.legalMoves(over, a))
        assertNull(Hearts.outcome(last.copy(target = 100).playing("2C 3C 4H")))
        assertEquals(listOf(50, 100), listOf(Rules.DEFAULT.with(Hearts.targetOption, 50), Rules.DEFAULT).map { Hearts.start(3, it, seed = 1).target })
    }

    @Test
    fun seatsTiedForLowestShareTheWin() {
        val over = dealt("2C", "3C", "4H").scoring(20, 99, 20).playing("2C 3C 4H")

        assertEquals(Outcome(listOf(setOf(a, c), setOf(b))), Hearts.outcome(over))
    }
}
