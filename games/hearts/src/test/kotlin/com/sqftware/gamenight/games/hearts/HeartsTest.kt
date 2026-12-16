package com.sqftware.gamenight.games.hearts

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.collecting
import com.sqftware.gamenight.cards.playable
import com.sqftware.gamenight.cards.playing
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeartsContractTest : CardGameContract<HeartsState>(Hearts) {
    /** Nobody shoots the moon by chance. */
    override val beyondRandomPlay = setOf("hearts.moonTakesOff=true")
}

class HeartsTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    private fun dealt(vararg hands: String, rules: Rules = Rules.DEFAULT) = hands.map(::cards).let { Hearts.deal(it, standardDeck() - it.flatten().toSet(), rules) }

    private fun HeartsState.playing(text: String) = Hearts.playing(this, text)

    private fun HeartsState.scoring(vararg points: Int) = copy(scores = seats(points.size).associate { setOf(it) to points[it.index] })

    /** Every seat passes the first three cards of its hand. */
    private fun HeartsState.passing() = tricks.playing.fold(this) { state, seat ->
        Hearts.making(state, seat, Move.Play(Tricks.hand(seat), listOf(0, 1, 2), Hearts.passed(seat), word = "Pass"))
    }

    /** Seat d has already won all of its hand but the first card. */
    private fun HeartsState.allButClubsWon() =
        copy(tricks = tricks.copy(table = tricks.table.move(Tricks.hand(d), held(d).indices.drop(1), Tricks.won(d))))

    private fun HeartsState.held(seat: Seat) = tricks.table[Tricks.hand(seat)]

    /** The hand of [count] players' game dealt [number]th, before any card of it is passed. */
    private fun hand(count: Int, number: Int) = (2..number).fold(Hearts.start(count, Rules.DEFAULT, seed = 1)) { state, _ -> Hearts.play(state.playedOut(), a, nextHand) }

    /** Seat a has won every card. */
    private fun HeartsState.playedOut(): HeartsState {
        val won = tricks.playing.fold(tricks.table) { table, seat -> table.moveAll(Tricks.hand(seat), Tricks.won(a)) }

        return copy(tricks = tricks.copy(table = won, winner = a))
    }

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
        val pass = Move.Play(Tricks.hand(b), listOf(0, 4, 12), Hearts.passed(b), word = "Pass")

        assertEquals(List(4) { 286 }, seats(4).map { Hearts.legalMoves(dealt, it).toSet().size })

        val picked = Hearts.making(dealt, b, pass)

        assertEquals(emptyList<Move>(), Hearts.legalMoves(picked, b))
        assertNull(Hearts.notice(picked, b))
        assertEquals(listOf(0, 4, 12).map(dealt.held(b)::get), Hearts.view(picked, b).piles.single { it.id == Hearts.passed(b) }.pieces)
        assertEquals(listOf(null, null, null), Hearts.view(picked, c).piles.single { it.id == Hearts.passed(b) }.pieces)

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
    fun aSeatWaitingToPlayToATrickSetsAsideWhatItMayPlayToItOfAnySuitUntilOneIsLedAndThenOnlyThoseThatFollow() {
        fun HeartsState.premoved(seat: Seat) = Hearts.premoves(this, seat).map { held(seat)[(it.first as Move.Play).positions.single()] }.toSet()
        val dealt = dealt("2C 3D", "KH 5C 4D", "AH JH 6C")
        val led = dealt.playing("2C")

        assertEquals(listOf(emptySet(), cards("5C 4D").toSet(), cards("6C").toSet()), seats(3).map { dealt.premoved(it) })
        assertEquals(listOf(emptySet(), emptySet(), cards("6C").toSet()), seats(3).map { led.premoved(it) })
        assertEquals(cards("7D").toSet(), dealt("2C 3D", "KH 5C 4D", "AH QS 7D").playing("2C").premoved(c))
        assertTrue(Hearts.premoves(led, c).single().first in Hearts.legalMoves(led.playing("5C"), c))
        assertTrue(seats(4).all { Hearts.premoves(hand(count = 4, number = 1), it).isEmpty() })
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
    fun aPlayerIsToldWhyTheyHoldACardBack() {
        fun HeartsState.ask(seat: Seat) = Hearts.view(Hearts.collecting(this), seat).ask

        val dealt = dealt("2C 3D 9H", "AC 5H KD", "QS 6H 7D")
        assertEquals("Lead your lowest club", dealt.ask(a))
        assertEquals("", dealt.playing("2C").ask(b))
        assertEquals("No points on the first trick", dealt.playing("2C AC").ask(c))
        assertEquals("You can't lead a heart yet", dealt.playing("2C AC 7D").ask(b))

        val onlyHearts = dealt("2C 3D", "AC 5H", "3C 6H").playing("2C AC 3C")
        assertEquals("", onlyHearts.ask(b))
    }

    @Test
    fun heartsCostAPointEachAndTheQueenOfSpadesThirteenOnceTheHandIsOver() {
        val taken = dealt("2C AS 9D", "KC QS 4D", "3C 5H KD").scoring(40, 2, 3).playing("2C KC 3C QS 5H AS")

        assertEquals(Notice("takes the queen of spades!", a), Hearts.notice(taken, b))
        assertEquals(listOf(40, 2, 3), taken.scores.values.toList())
        assertEquals(listOf("14", "0", "0"), Hearts.facts(taken, b).filter { it.label == "This hand" }.map(Fact::value))

        val over = taken.playing("9D 4D KD")

        assertEquals(listOf(54, 2, 3), over.scores.values.toList())
        assertEquals(Notice("takes 14 points", a), Hearts.notice(over, b))
        assertEquals(List(3) { listOf(nextHand) }, seats(3).map { Hearts.legalMoves(over, it) })
    }

    @Test
    fun theTableIsToldWhatATrickCosts() {
        val first = dealt("2C AS 9D 10C", "3C 4S 5H 7C", "4C 5S 6H 8C").playing("2C 3C 4C")
        assertEquals(Notice("wins the trick", c), Hearts.notice(first, a))

        val costly = first.playing("5S AS 4S").playing("9D 5H 6H")
        assertEquals(Notice("takes 2 points", a), Hearts.notice(costly, b))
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
        val over = dealt.allButClubsWon().playing("2C 3C 4C AC")

        assertEquals(Notice("shoots the moon!", d), Hearts.notice(over, a))
        assertEquals(listOf(26, 26, 26, 0), over.scores.values.toList())
    }

    @Test
    fun theGameEndsWhenASeatReachesTheTargetAndTheLowestScoreWins() {
        val last = dealt("2C", "3C", "4H", rules = Rules.DEFAULT.with(Hearts.targetOption, 50)).scoring(20, 49, 30)
        val over = last.playing("2C 3C 4H")

        assertEquals(outcomeOf(listOf(setOf(a), setOf(c), setOf(b))), Hearts.outcome(over))
        assertEquals(Notice("wins the game", a), Hearts.notice(over, b))
        assertEquals(emptyList<Move>(), Hearts.legalMoves(over, a))
        assertNull(Hearts.outcome(last.copy(rules = Rules.DEFAULT).playing("2C 3C 4H")))
    }

    @Test
    fun seatsTiedForLowestShareTheWin() {
        val over = dealt("2C", "3C", "4H").scoring(20, 99, 20).playing("2C 3C 4H")

        assertEquals(outcomeOf(listOf(setOf(a, c), setOf(b))), Hearts.outcome(over))
    }

    @Test
    fun aTableThatPassesNoCardsStartsAtOnce() {
        val start = Hearts.start(4, Rules.DEFAULT.with(Hearts.passingOption, false), seed = 1)

        assertFalse(start.passing)
        assertEquals(1, seats(4).count { Hearts.legalMoves(start, it).isNotEmpty() })
    }

    @Test
    fun theJackOfDiamondsTakesTenOff() {
        val jack = Rules.DEFAULT.with(Hearts.jackOption, true)
        val over = dealt("2C AD", "3C JD", "4C 5H", rules = jack).playing("2C 3C 4C").let { Hearts.playing(it.copy(tricks = it.tricks.copy(winner = a)), "AD JD 5H") }

        assertEquals(listOf(1 - 10, 0, 0), over.scores.values.toList())
        assertEquals("-9", Hearts.facts(over, b).first { it.label == "This hand" }.value)
    }

    @Test
    fun theQueenOfSpadesBreaksHeartsWhereTheTableSaysSo() {
        val rules = Rules.DEFAULT.with(Hearts.queenBreaks, true)
        val played = dealt("2C AS 9H 8D", "3C 4D 7H", "4C QS 5H", rules = rules).playing("2C 3C 4C QS AS 4D")

        assertEquals(cards("9H 8D").toSet(), Hearts.playable(played, a))
    }

    @Test
    fun shootingTheMoonMayTakePointsOffInstead() {
        val dealt = dealt("2C", "3C", "4C", "AC QS 2H 3H 4H 5H 6H 7H 8H 9H 10H JH QH KH AH", rules = Rules.DEFAULT.with(Hearts.moonTakesOff, true))
        val over = dealt.allButClubsWon().playing("2C 3C 4C AC")

        assertEquals(listOf(0, 0, 0, -26), over.scores.values.toList())
    }

    @Test
    fun theJackOfDiamondsIsNoPartOfTheMoon() {
        val jack = Rules.DEFAULT.with(Hearts.jackOption, true)
        val over = dealt("2C", "3C", "4C", "AC JD QS 2H 3H 4H 5H 6H 7H 8H 9H 10H JH QH KH AH", rules = jack).allButClubsWon().playing("2C 3C 4C AC")

        assertEquals(Notice("shoots the moon!", d), Hearts.notice(over, a))
        assertEquals(listOf(26, 26, 26, -10), over.scores.values.toList())
    }
}
