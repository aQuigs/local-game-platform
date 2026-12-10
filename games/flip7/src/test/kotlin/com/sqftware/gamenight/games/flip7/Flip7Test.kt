package com.sqftware.gamenight.games.flip7

import com.sqftware.gamenight.cards.DeckGameContract
import com.sqftware.gamenight.games.flip7.Flip7.above
import com.sqftware.gamenight.games.flip7.Flip7.acting
import com.sqftware.gamenight.games.flip7.Flip7.deck
import com.sqftware.gamenight.games.flip7.Flip7.discard
import com.sqftware.gamenight.games.flip7.Flip7.flip
import com.sqftware.gamenight.games.flip7.Flip7.hit
import com.sqftware.gamenight.games.flip7.Flip7.line
import com.sqftware.gamenight.games.flip7.Flip7.lost
import com.sqftware.gamenight.games.flip7.Flip7.nextRound
import com.sqftware.gamenight.games.flip7.Flip7.number
import com.sqftware.gamenight.games.flip7.Flip7.stay
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Flip7ContractTest : DeckGameContract<Flip7State, ColorCard>(Flip7) {
    override fun pack(players: Int, rules: Rules) = Flip7.pack
}

private val special = mapOf("x2" to ColorCard(CardSign.TIMES, 2), "freeze" to ColorCard(CardSign.FREEZE), "flip" to ColorCard(CardSign.FLIP, 3), "chance" to ColorCard(CardSign.HEART))

private fun card(text: String) = special[text] ?: if (text.startsWith("+")) ColorCard(CardSign.PLUS, text.toInt()) else number(text.toInt())

private fun cards(text: String) = text.split(" ").filter { it.isNotEmpty() }.map(::card)

/** Seat a is in turn. The deck's cards are written in the order they come up. */
class Flip7Test {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private fun game(vararg lines: String, next: String = "12 11 10", target: Int = 200) =
        Flip7.inPlay(lines.map(::cards), cards(next).reversed(), Rules.DEFAULT.with(Flip7.targetOption, target))

    private fun dealing(next: String) = game("", "", "", next = next).run { copy(tasks = seats(3).map { Flips(it, isDealt = true) }) }

    private val Flip7State.onward get() = checkNotNull(Flip7.onward(this))

    private fun Flip7State.making(seat: Seat, move: Move) = Flip7.making(this, seat, move)

    private fun Flip7State.hits(seat: Seat) = making(seat, hit)

    private fun Flip7State.stays(seat: Seat) = making(seat, stay)

    private fun Flip7State.flips(seat: Seat, vararg left: Int) = left.fold(this) { state, each -> state.making(seat, flip(each)) }

    private fun giving(to: Seat, at: Int = 0) = Move.Play(acting, listOf(at), line(to))

    private fun Flip7State.gives(seat: Seat, to: Seat, at: Int = 0) = making(seat, giving(to, at))

    private fun Flip7State.moves(seat: Seat) = Flip7.legalMoves(this, seat)

    private fun Flip7State.scoring(vararg points: Int) = copy(scores = seats(points.size).associate { setOf(it) to points[it.index] })

    private fun Flip7State.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    private fun Flip7State.assertCards(expected: String, seat: Seat) = assertEquals(cards(expected).partition { it.sign == CardSign.NUMBER }, table[line(seat)] to table[above(seat)])

    private fun Flip7State.assertTold(text: String, seat: Seat?) = Flip7.notice(this, a).let { assertEquals(text to seat, it?.text to it?.seat) }

    private fun Flip7State.assertScores(vararg points: Int) {
        assertTrue(won != null)
        assertEquals(points.toList(), scores.values.toList())
    }

    @Test
    fun thereAreAsManyOfEachNumberAsItSaysAndOneZero() {
        assertEquals(94, Flip7.pack.size)
        assertEquals((1..12).associateWith { it } + (0 to 1), Flip7.pack.filter { it.sign == CardSign.NUMBER }.groupingBy { it.number }.eachCount())
        assertEquals(cards("+2 +4 +6 +8 +10"), Flip7.pack.filter { it.sign == CardSign.PLUS })
        assertEquals(mapOf("x2" to 1, "freeze" to 3, "flip" to 3, "chance" to 3), special.mapValues { (_, card) -> Flip7.pack.count { it == card } })
    }

    @Test
    fun aCardIsDealtToEachOneAtATimeAndThenTheFirstHasATurn() {
        val first = dealing("5 8 +4 1").onward
        first.assertCards("5", a)
        first.assertTold("is dealt a 5", a)
        assertEquals(emptyList<Move>(), seats(3).flatMap { first.moves(it) })

        val second = first.onward
        second.assertCards("8", b)
        second.assertTold("is dealt an 8", b)

        val all = second.onward
        assertEquals(listOf(stay, hit), all.moves(a))
        assertEquals(emptyList<Move>(), all.moves(b) + all.moves(c))
    }

    @Test
    fun theDealStartsLeftOfTheDealer() {
        val start = Flip7.start(3, Rules.DEFAULT, seed = 1)

        start.assertTold("deals", c)
        assertEquals(seats(3), start.tasks.map { it.seat })
    }

    @Test
    fun aTurnIsToFlipACardOrStay() {
        val hit = game("5", "8", "9", next = "12 1").hits(a)
        hit.assertCards("5 12", a)
        hit.assertTold("flips a 12", a)
        assertEquals(listOf(stay, Flip7.hit), hit.moves(b))

        val stayed = hit.stays(b)
        stayed.assertTold("stays on 8", b)
        assertTrue(Fact("Stayed", seats = setOf(b)) in Flip7.facts(stayed, a))
        assertEquals(listOf(stay, Flip7.hit), stayed.moves(c))
        assertEquals(listOf(stay, Flip7.hit), stayed.stays(c).moves(a))
    }

    @Test
    fun everyoneSeesWhatEachSeatsCardsComeTo() {
        val shown = Flip7.view(game("5 x2 +4", "", "9"), b).piles.associate { it.id to it.tally }

        assertEquals(listOf("14", "", "9", ""), listOf(line(a), line(b), line(c), deck).map(shown::get))
    }

    @Test
    fun withoutACardThereIsNoStaying() {
        assertEquals(listOf(hit), game("", "8", "9").moves(a))
    }

    @Test
    fun aNumberThatComesUpAgainLandsAndThenBustsItsSeat() {
        val landed = Flip7.play(game("5 +4 8", "8", "9", next = "8 1"), a, hit)
        landed.assertCards("5 +4 8 8", a)
        assertEquals(emptyList<Move>(), seats(3).flatMap { landed.moves(it) })

        val bust = landed.onward
        bust.assertCards("5 +4 8 8", a)
        assertEquals(Notice("busts on another 8", a, Sound.BUST), Flip7.notice(bust, a))
        assertTrue(Fact("Bust", seats = setOf(a)) in Flip7.facts(bust, a))
        assertEquals("Bust", Flip7.view(bust, a).piles.single { it.id == line(a) }.tally)
        assertEquals(emptyList<Move>(), bust.moves(b))
        assertEquals(setOf(a), Flip7.waitingOn(bust, able = emptySet()))

        val turned = bust.onward
        assertEquals(listOf(null, null, null, null), Flip7.view(turned, a).piles.single { it.id == lost(a) }.pieces)
        assertTrue(Flip7.view(turned, a).piles.none { it.id == line(a) || it.id == lost(b) })

        turned.stays(b).stays(c).assertScores(0, 8, 9)
    }

    @Test
    fun aNumberThatComesUpAgainIsNoneOfSeven() {
        fun landed(line: String) = Flip7.play(game(line, "8", "9", next = "1 2"), a, hit)

        landed("1 2 3 4 5").assertTold("flips a 1", a)
        assertEquals("22", Flip7.view(landed("1 2 3 4 5 6"), a).piles.single { it.id == line(a) }.tally)
    }

    @Test
    fun aPlusCardLikeANumberIsNoNumber() {
        assertEquals(Standing.IN, game("4", "8", "9", next = "+4 1").hits(a).standings[a])
    }

    @Test
    fun theRoundIsOverOnceNobodyIsIn() {
        val over = game("5", "8", "9 1").stays(a).stays(b).stays(c)

        over.assertTold("scores the most, 10", c)
        over.assertScores(5, 8, 10)
        assertEquals(listOf(Fact("Score", "10", setOf(c)), Fact("+10", seats = setOf(c))), Flip7.facts(over, a).takeLast(2))
        assertEquals(List(3) { listOf(nextRound) }, seats(3).map { over.moves(it) })
    }

    @Test
    fun numbersAreDoubledBeforePlusCardsAreAdded() {
        game("5 x2 8 +4 +10", "8", "9").stays(a).stays(b).stays(c).assertScores(40, 8, 9)
    }

    @Test
    fun sixNumbersAreCheeredOnAndSevenEndTheRoundWithABonus() {
        val six = game("0 1 2 3 4 +8", "8", "9", next = "5 7 6").hits(a)
        six.assertTold("flips a 5: one more for seven!", a)

        val landed = Flip7.play(six.stays(b).hits(c), a, hit)
        landed.assertTold("flips a 6", a)

        val over = landed.onward
        assertEquals(Notice("flips seven for 15 extra!", a, Sound.CHEER), Flip7.notice(over, b))
        over.assertScores(21 + 8 + 15, 8, 16)

        val seen = over.onward
        assertEquals(Flip7.view(over, b), Flip7.view(seen, b))
        assertNull(Flip7.onward(seen))
    }

    @Test
    fun aFreezeIsGivenToAnyoneStillInWhoThenKeepsTheirPoints() {
        val turned = game("5", "8", "9", next = "freeze 1").hits(a)
        turned.assertTold("Who gets the Freeze?", null)
        assertEquals(Notice("flips a Freeze", a), Flip7.notice(turned, b))
        turned.assertPile("freeze", acting)
        assertEquals(listOf(giving(b), giving(c), giving(a)), turned.moves(a))

        val frozen = turned.gives(a, to = c)
        frozen.assertTold("is frozen on 9", c)
        frozen.assertCards("9 freeze", c)

        frozen.stays(b).stays(a).assertScores(5, 8, 9)

        val others = game("5", "8", "9", next = "1 2 freeze 3").stays(a).hits(b).hits(c).hits(b)
        assertEquals(listOf(giving(c), giving(b)), others.moves(b))
    }

    @Test
    fun theOnlySeatStillInTakesWhatItFlips() {
        val turned = Flip7.play(game("5", "8", "9", next = "1 9 freeze 2").hits(a).stays(b).hits(c), a, hit)
        assertEquals(emptyList<Move>(), turned.moves(a))

        val frozen = turned.onward
        frozen.assertTold("is frozen on 6", a)
        frozen.assertCards("5 1 freeze", a)
    }

    @Test
    fun whoeverGetsAFlipThreeFlipsThreeCardsOneAtATime() {
        val given = game("5", "8", "9", next = "flip 1 2 3 4").hits(a).gives(a, to = c)
        given.assertTold("gets a Flip Three", c)
        assertEquals(listOf(flip(3)), given.moves(c))
        assertEquals(emptyList<Move>(), given.moves(a) + given.moves(b))

        val one = given.flips(c, 3)
        one.assertTold("flips a 1, 2 to go", c)

        val all = one.flips(c, 2, 1)
        all.assertTold("flips a 3", c)
        all.assertCards("9 flip 1 2 3", c)
        assertEquals(listOf(stay, hit), all.moves(b))
    }

    @Test
    fun aTurnDoesNotFollowAtOnceOnAFlipThree() {
        val done = Flip7.play(game("5", "8", "9", next = "flip 1 2 3 4").stays(a).hits(b).gives(b, to = c).flips(c, 3, 2), c, flip(1))

        assertEquals(emptyList<Move>(), done.moves(c))
        assertEquals(listOf(stay, hit), done.onward.moves(c))
    }

    @Test
    fun aFlipThreeStopsOnABust() {
        val bust = game("5", "8", "9", next = "flip 1 9 3").hits(a).gives(a, to = c).flips(c, 3, 2)

        assertEquals(Standing.BUST, bust.standings[c])
        assertEquals(listOf(stay, hit), bust.moves(b))
    }

    @Test
    fun aFlipThreeStopsOnSeven() {
        game("5", "8", "0 1 2 3 4 5", next = "flip 6 9 3").hits(a).gives(a, to = c).flips(c, 3).assertScores(5, 8, 36)
    }

    @Test
    fun actionsInAFlipThreeCountAndWaitUntilItIsDone() {
        val flipped = game("5", "8", "9", next = "flip freeze 1 flip 2 3 4 5").hits(a).gives(a, to = c).flips(c, 3, 2)
        flipped.assertPile("freeze", acting)
        flipped.assertTold("flips a 1, 1 to go", c)

        val done = flipped.flips(c, 1)
        done.assertCards("9 flip 1", c)
        done.assertPile("freeze flip", acting)
        assertEquals(listOf(giving(a), giving(b), giving(c)), done.moves(c))

        val frozen = done.gives(c, to = c)
        frozen.assertPile("flip", acting)
        assertEquals(listOf(giving(a), giving(b)), frozen.moves(c))

        val again = frozen.gives(c, to = b).flips(b, 3, 2, 1)
        again.assertCards("8 flip 2 3 4", b)
        assertEquals(listOf(stay, hit), again.moves(b))
    }

    @Test
    fun actionsInAFlipThreeAreDroppedOnABust() {
        val bust = game("5", "8", "9", next = "flip freeze 9 3").hits(a).gives(a, to = c).flips(c, 3, 2)

        bust.assertPile("freeze", discard)
        bust.assertPile("", acting)
        assertEquals(listOf(stay, hit), bust.moves(b))
    }

    @Test
    fun aSecondChanceIsKeptAndDiscardedWithTheNumberThatComesUpAgain() {
        val kept = game("5", "8", "9", next = "chance 1 2 5 3").hits(a)
        kept.assertCards("5 chance", a)
        assertEquals(listOf(stay, hit), kept.moves(b))

        val saved = kept.hits(b).hits(c).hits(a)
        saved.assertTold("is saved by a Second Chance", a)
        saved.assertCards("5", a)
        saved.assertPile("5 chance", discard)
        assertEquals(listOf(stay, hit), saved.moves(b))
    }

    @Test
    fun aSecondChanceInAFlipThreeCanSaveItsSeatInIt() {
        val saved = game("5", "8", "9", next = "flip chance 9 3 4").hits(a).gives(a, to = c).flips(c, 3, 2, 1)

        saved.assertCards("9 flip 3", c)
        assertEquals(Standing.IN, saved.standings[c])
    }

    @Test
    fun anotherSecondChanceInAFlipThreeIsGivenAtOnce() {
        val turned = game("1", "8", "5 chance", next = "flip chance 5 5 2").hits(a).gives(a, to = c).flips(c, 3)
        assertEquals(listOf(giving(a), giving(b)), turned.moves(c))

        val given = turned.gives(c, to = b)
        given.assertCards("8 chance", b)
        assertEquals(listOf(flip(2)), given.moves(c))
        assertEquals(Standing.BUST, given.flips(c, 2, 1).standings[c])
    }

    @Test
    fun anotherSecondChanceGoesToSomeoneWithoutOne() {
        val turned = game("5 chance", "8", "9", next = "chance 1").hits(a)
        assertEquals(listOf(giving(b), giving(c)), turned.moves(a))

        val given = turned.gives(a, to = c)
        given.assertTold("gets a Second Chance", c)
        given.assertCards("9 chance", c)

        game("5 chance", "8 chance", "9", next = "chance 1").hits(a).assertCards("9 chance", c)

        val spare = game("5 chance", "8 chance", "9 chance", next = "chance 1").hits(a)
        spare.assertTold("has no use for the Second Chance", a)
        spare.assertPile("chance", discard)
    }

    @Test
    fun actionsAreResolvedAsTheyAreDealt() {
        val dealt = dealing("freeze 8 9 1").onward
        assertEquals(listOf(giving(b), giving(c), giving(a)), dealt.moves(a))

        val frozen = dealt.gives(a, to = b)
        frozen.assertCards("freeze", b)
        frozen.assertCards("8", c)
        assertEquals(listOf(hit), frozen.moves(a))
        assertEquals(listOf(stay, hit), frozen.hits(a).moves(c))
    }

    @Test
    fun aFlipThreeInTheDealComesBeforeTheRestOfIt() {
        val done = dealing("flip 1 2 3 4 5 6").onward.gives(a, to = b).flips(b, 3, 2, 1)

        done.assertCards("flip 1 2 3 4", b)
        done.assertCards("5", c)
        assertEquals(listOf(hit), done.moves(a))
    }

    @Test
    fun whenTheDeckRunsOutTheUsedCardsAreShuffled() {
        val out = Flip7.play(game("5", "8", "9", next = "1").run { copy(table = table.moveAll(line(c), discard)) }, a, hit)
        assertEquals(emptyList<Move>(), out.moves(b))

        val shuffled = out.onward
        shuffled.assertTold("The used cards are shuffled", null)
        shuffled.assertPile("9", deck)
        shuffled.assertPile("", discard)
        assertEquals(listOf(stay, hit), shuffled.moves(b))
    }

    @Test
    fun usedCardsAreSetAsideBetweenRoundsAndTheDealPassesLeft() {
        val over = game("5 chance", "8", "9", next = "12 11 10 4").stays(a).stays(b).stays(c)
        val dealt = Flip7.play(over, b, nextRound)

        dealt.assertPile("chance 5 8 9", discard)
        dealt.assertTold("deals", a)
        assertEquals(listOf(b, c, a), dealt.tasks.map { it.seat })

        val started = dealt.onward.onward.onward
        started.assertCards("12", b)
        started.assertCards("10", a)
        assertEquals(listOf(stay, hit), started.moves(b))
        assertTrue(started.standings.values.all { it == Standing.IN })
    }

    @Test
    fun theMostPointsWinOnceThatManyAreReachedUnlessItIsATie() {
        fun ended(target: Int, vararg points: Int) = Flip7.outcome(game("5", "8", "9", target = target).scoring(*points).stays(a).stays(b).stays(c))

        assertEquals(Outcome(listOf(setOf(b), setOf(a), setOf(c))), ended(200, 190, 198, 10))
        assertNull(ended(200, 190, 190, 190))
        assertNull(ended(200, 198, 195, 10))
        assertEquals(Outcome(listOf(setOf(a), setOf(b, c))), ended(100, 96, 1, 0))
    }
}
