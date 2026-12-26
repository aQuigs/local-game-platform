package com.sqftware.gamenight.games.flip7

import com.sqftware.gamenight.games.flip7.Flip7.above
import com.sqftware.gamenight.games.flip7.Flip7.acting
import com.sqftware.gamenight.games.flip7.Flip7.discard
import com.sqftware.gamenight.games.flip7.Flip7.giveAway
import com.sqftware.gamenight.games.flip7.Flip7.hit
import com.sqftware.gamenight.games.flip7.Flip7.line
import com.sqftware.gamenight.games.flip7.Flip7.lost
import com.sqftware.gamenight.games.flip7.Flip7.reward
import com.sqftware.gamenight.games.flip7.Flip7.stay
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.play
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val vengeful = Rules.DEFAULT.with(Flip7.vengeance, true)

class VengeanceTest : Flip7Tests(vengeful) {
    private val brutal = vengeful.with(Flip7.brutal, true)

    private fun stealing(from: Seat, at: Int, by: Seat) = Move.Play(line(from), listOf(at), line(by), word = "Steal")

    private fun discarding(from: Seat, at: Int) = Move.Play(line(from), listOf(at), discard, word = "Discard")

    private fun swapping(one: Seat, at: Int, other: Seat, with: Int) = Move.Swap(line(one), at, line(other), with)

    private fun Flip7State.allStay() = generateSequence(this) { state -> listOf(a, b, c).firstOrNull { stay in state.moves(it) }?.let { state.stays(it) } }.last()

    @Test
    fun oneOfTheSevensIsUnluckyAndOneOfTheThirteensLucky() {
        val pack = packFor(vengeful)

        assertEquals(108, pack.size)
        assertEquals((1..13).associateWith { it } + (0 to 1) + (7 to 6) + (13 to 12), pack.filter { it.sign == CardSign.NUMBER }.groupingBy { it.number }.eachCount())
        assertEquals(cards("lucky13 unlucky7 −2 −4 −6 −8 −10 ÷2 justonemore justonemore flip4 flip4 swap swap steal steal discard discard").toSet(), pack.filter { it.sign != CardSign.NUMBER }.toSet())
        assertEquals(18, pack.count { it.sign != CardSign.NUMBER })
        assertEquals(packFor(Rules.DEFAULT), packFor(Rules.DEFAULT.with(Flip7.brutal, true)))
    }

    @Test
    fun withAZeroThereIsNoStayingAndNoScoreButForSeven() {
        val zeroed = game("5", "8", "0 9", next = "justonemore 2 1").stays(a).stays(b)
        assertEquals(listOf(hit), zeroed.moves(c))

        zeroed.hits(c).gives(c, to = c).flips(c, 1).assertScores(5, 8, 0)
        game("5", "8", "0 1 2 3 4 5", next = "6 1").stays(a).stays(b).hits(c).assertScores(5, 8, 36)
    }

    @Test
    fun nothingIsSetAsideWhileACardCanChangeWhatASeatHas() {
        val none = List(3) { emptyList<Move>() }

        for (card in listOf("swap", "steal", "discard", "−4")) {
            assertEquals(card, none, game("5", "8", "9", next = card).hits(a).setAside)
        }
        assertEquals("one more leaves its seat to flip it", listOf(stay, hit), game("5", "8", "9", next = "justonemore 1").hits(a).setAside[2])
    }

    @Test
    fun theUnluckySevenCostsAllElseButNeverBusts() {
        val landed = Flip7.play(game("5 7 −4", "8", "9", next = "unlucky7 1"), a, hit)
        landed.assertTold("flips the Unlucky 7 and loses all else", a)
        landed.assertCards("unlucky7", a)
        landed.assertPile("7 5 −4", discard)
        assertEquals(Standing.BUST, game("unlucky7", "8", "9", next = "7 1").hits(a).standings[a])
    }

    @Test
    fun theUnluckySevenInAFlipFourCostsOnlyWhatCameBeforeIt() {
        game("5", "8", "9", next = "flip4 1 unlucky7 2 3 4").hits(a).gives(a, to = c).flips(c, 4, 3, 2, 1).assertCards("unlucky7 2 3 flip4", c)
    }

    @Test
    fun theUnluckySevenInAFlipFourCostsWhatWasPutAsideToo() {
        val done = game("5", "8", "9", next = "flip4 −10 steal unlucky7 3 1").hits(a).gives(a, to = c).flips(c, 4, 3, 2, 1)

        done.assertCards("unlucky7 3 flip4", c)
        done.assertPile("9 −10 steal", discard)
        assertEquals(listOf(stay, hit), done.moves(b))
    }

    @Test
    fun theUnluckySevenStrikesWhoeverStealsIt() {
        game("5", "8 unlucky7", "9", next = "steal 1").hits(a).making(a, stealing(b, 1, by = a)).assertCards("unlucky7", a)
    }

    @Test
    fun theUnluckySevenSparesWhatComesAfterIt() {
        game("unlucky7", "8", "9", next = "1 2 −4 3").hits(a).hits(b).hits(c).gives(c, to = a).assertCards("unlucky7 1 −4", a)
    }

    @Test
    fun theLuckyThirteenGoesWithOneOther() {
        val two = game("13", "8", "9", next = "lucky13 1 2 13 4").hits(a)
        two.assertCards("13 lucky13", a)
        assertEquals(Standing.IN, two.standings[a])
        assertEquals(Standing.BUST, two.hits(b).hits(c).hits(a).standings[a])

        game("lucky13 1 2 3 4 5", "8", "9", next = "13 1").hits(a).assertScores(41 + 15, 8, 9)
    }

    @Test
    fun aThirteenTooManyBustsOnceTheLuckyOneIsGone() {
        val swapped = game("13 lucky13", "13", "9", next = "swap 3").hits(a).making(a, swapping(a, 1, b, 0))

        assertEquals(listOf(Standing.BUST, Standing.IN), listOf(a, b).map(swapped.standings::get))
    }

    @Test
    fun noCardsAreSafeUntilTheirSeatHasBust() {
        val turned = game("5 3", "8 1", "9 2", next = "1 steal 4").stays(a).hits(b).hits(c)
        turned.assertTold("flips a Steal", c)
        assertEquals(listOf<Move>(stealing(a, 0, by = c), stealing(a, 1, by = c), giveAway), turned.moves(c))

        val stolen = turned.making(c, stealing(a, 0, by = c))
        stolen.assertTold("steals the 5", c)
        stolen.assertCards("9 2 5", c)
        stolen.assertPile("steal", discard)
        assertEquals(Standing.STAYED, stolen.standings[a])
    }

    @Test
    fun aStealCanBeGivenToSomeoneWhoThenHasToStealEvenIfItBustsThem() {
        val away = game("13", "13", "", next = "1 steal 4").stays(a).stays(b).hits(c).hits(c).making(c, giveAway)
        away.assertTold("Who has to steal?", null, by = c)
        assertEquals(listOf(giving(a), giving(b)), away.moves(c))

        val given = away.gives(c, to = a)
        assertEquals(listOf<Move>(stealing(b, 0, by = a), stealing(c, 0, by = a)), given.moves(a))
        assertEquals(listOf(emptyList<Move>(), emptyList()), listOf(b, c).map { given.moves(it) })

        val bust = given.making(a, stealing(b, 0, by = a))
        assertEquals(Standing.BUST, bust.standings[a])
        bust.assertPile("steal", discard)
        assertEquals(listOf(stay, hit), bust.moves(c))
    }

    @Test
    fun aSwapIsOfAnyTwoPlayersCardsAndCanBustThem() {
        val turned = game("5", "8 1", "9 8", next = "swap 4").hits(a)
        turned.assertTold("Swap any two players' cards", null)
        assertEquals(1 * 2 + 1 * 2 + 2 * 2, turned.moves(a).size)

        val swapped = turned.making(a, swapping(b, 1, c, 1))
        swapped.assertPile("8 8", lost(b))
        assertEquals(Standing.BUST, swapped.standings[b])
        swapped.assertCards("9 1", c)
    }

    @Test
    fun aNumberCanBeSwappedForAPenalty() {
        val swapped = game("5", "8", "9 −4", next = "swap 4").hits(a).making(a, Move.Swap(line(b), 0, above(c), 0))

        swapped.assertTold("swaps the 8 and the −4", a)
        swapped.assertCards("−4", b)
        swapped.assertCards("9 8", c)
    }

    @Test
    fun anyonesCardCanBeDiscarded() {
        val turned = game("5", "8 1", "9", next = "discard 4").hits(a)
        assertEquals(listOf<Move>(discarding(a, 0), discarding(b, 0), discarding(b, 1), discarding(c, 0)), turned.moves(a))

        val gone = turned.making(a, discarding(b, 0))
        gone.assertTold("discards the 8", a)
        gone.assertCards("1", b)
        gone.assertPile("8 discard", discard)
    }

    @Test
    fun anActionWithNothingToActOnIsDiscarded() {
        val wasted = game("5", "", "", next = "steal 4").hits(a)

        wasted.assertTold("has no use for the Steal", a)
        wasted.assertPile("steal", discard)
    }

    @Test
    fun justOneMoreIsFlippedAndThenStayedOn() {
        val given = game("5", "8", "9", next = "justonemore 4 1").hits(a)
        assertEquals(listOf(giving(b), giving(c), giving(a)), given.moves(a))

        val stayed = given.gives(a, to = c).flips(c, 1)
        stayed.assertCards("9 4 justonemore", c)
        assertEquals(Standing.STAYED, stayed.standings[c])
    }

    @Test
    fun oneWhoStaysDuringTheDealIsDealtNothingMore() {
        val dealt = dealing("justonemore 12 12 5").onward.gives(a, to = b).flips(b, 1)

        dealt.assertCards("12 justonemore", b)
        dealt.assertCards("12", c)
        assertEquals(Standing.STAYED, dealt.standings[b])
        assertEquals(listOf(hit), dealt.moves(a))
    }

    @Test
    fun oneWhoStayedFlipsAllTheSameAndStaysOut() {
        val flipped = game("5", "8", "9", next = "flip4 1 2 3 4 10").stays(a).hits(b).gives(b, to = a).flips(a, 4, 3, 2, 1)

        assertEquals(Standing.STAYED, flipped.standings[a])
        assertEquals(listOf(stay, hit), flipped.moves(c))
        assertEquals(Standing.BUST, game("5", "8", "9", next = "justonemore 5 1").stays(a).hits(b).gives(b, to = a).flips(a, 1).standings[a])
    }

    @Test
    fun whatAFlipFourTurnsUpIsDealtWithInOrderAfterward() {
        val done = game("5", "8", "9", next = "flip4 −4 1 discard 2 3").hits(a).gives(a, to = c).flips(c, 4, 3, 2, 1)
        done.assertPile("−4 discard", acting)
        done.assertTold("flips a 2", c)
        assertEquals(listOf(giving(a), giving(b), giving(c)), done.moves(c))

        val given = done.gives(c, to = b)
        given.assertCards("8 −4", b)
        assertTrue(discarding(a, 0) in given.moves(c))
    }

    @Test
    fun whatIsLeftOfAFlipFourIsDealtWithEvenAfterJustOneMoreBustsItsSeat() {
        val done = game("5", "8 1", "9", next = "flip4 justonemore steal 2 3 9 4").hits(a).gives(a, to = c).flips(c, 4, 3, 2, 1)
        val bust = done.gives(c, to = c).flips(c, 1)

        assertEquals(Standing.BUST, bust.standings[c])
        bust.assertPile("steal", acting)
        assertEquals("it has nowhere to put a card itself", listOf(giving(a), giving(b)), bust.moves(c))

        bust.gives(c, to = a).making(a, stealing(b, 0, by = a)).assertCards("5 8", a)
    }

    @Test
    fun theOnlySeatNotBustKeepsWhatItFlips() {
        val alone = game("5", "", "", next = "−4 1").run { copy(standings = standings + (b to Standing.BUST) + (c to Standing.BUST)) }

        alone.hits(a).assertCards("5 −4", a)
    }

    @Test
    fun numbersAreHalvedThenLessenedButNotBelowZeroBeforeTheBonus() {
        game("5 6 ÷2 −2", "8 −10", "9").allStay().assertScores(3, 0, 9)
        game("1 2 3 4 5 6 ÷2 −8", "8", "9", next = "0 1").hits(a).assertScores(2 + 15, 8, 9)
        game("1 2 3 4 5 6 ÷2 −10 −8", "8", "9", next = "0 1").hits(a).assertScores(15, 8, 9)
    }

    @Test
    fun aBrutalRoundCanCostPoints() {
        val over = game("5", "8 −10", "9", rules = brutal).allStay()

        over.assertScores(5, -2, 9)
        assertTrue(Fact("−2", seats = setOf(b)) in Flip7.facts(over, a))
    }

    @Test
    fun brutallyThoseWhoBustCanBeGivenPenaltiesToo() {
        val turned = game("5", "8", "9", next = "8 −4 3", rules = brutal).stays(a).hits(b).hits(c)
        assertEquals(listOf(giving(a), giving(b, pile = lost(b)), giving(c)), turned.moves(c))

        val given = turned.making(c, giving(b, pile = lost(b)))
        given.assertCards("−4", b)
        given.allStay().assertScores(5, -4, 9)
    }

    @Test
    fun brutallySevenTakesThePointsForThemselvesOrFromSomeoneElse() {
        val seven = game("1 2 3 4 5 6", "8", "9", next = "7 1", rules = brutal).hits(a)
        assertEquals(listOf(reward, Move.Take(line(b), line(a)), Move.Take(line(c), line(a))), seven.moves(a))

        seven.making(a, reward).assertScores(28 + 15, 8, 9)
        seven.making(a, Move.Take(line(b), line(a))).assertScores(28, 8 - 15, 9)
    }

    @Test
    fun withAZeroSevenIsEnoughToStayInARoundThatPlaysOn() {
        val seven = game("0 1 2 3 4 5", "8", "9", next = "6 1", rules = vengeful.with(Flip7.playOn, true)).hits(a).stays(b).stays(c)

        assertEquals(listOf(stay, hit), seven.moves(a))
        seven.stays(a).assertScores(36, 8, 9)
    }

    @Test
    fun brutallyEachSevenIsRewardedOnceARoundThatPlaysOnIsOver() {
        val sevens = game("1 2 3 4 5 6", "1 2 3 4 5 6", "9", next = "7 8 1", rules = brutal.with(Flip7.playOn, true)).hits(a).hits(b)
        assertEquals(listOf(stay, hit), sevens.moves(c))

        val over = sevens.allStay()
        assertEquals(listOf(reward, Move.Take(line(b), line(a)), Move.Take(line(c), line(a))), over.moves(a))
        assertEquals(emptyList<Move>(), over.moves(b))

        over.making(a, Move.Take(line(c), line(a))).making(b, reward).assertScores(28, 29 + 15, 9 - 15)
    }
}
