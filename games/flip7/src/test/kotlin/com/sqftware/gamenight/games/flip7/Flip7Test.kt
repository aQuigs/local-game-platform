package com.sqftware.gamenight.games.flip7

import com.sqftware.gamenight.cards.DeckGameContract
import com.sqftware.gamenight.games.flip7.Flip7.acting
import com.sqftware.gamenight.games.flip7.Flip7.deck
import com.sqftware.gamenight.games.flip7.Flip7.discard
import com.sqftware.gamenight.games.flip7.Flip7.flip
import com.sqftware.gamenight.games.flip7.Flip7.hit
import com.sqftware.gamenight.games.flip7.Flip7.line
import com.sqftware.gamenight.games.flip7.Flip7.lost
import com.sqftware.gamenight.games.flip7.Flip7.stay
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.wonBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Flip7ContractTest : DeckGameContract<Flip7State, ColorCard>(Flip7) {
    // Games of so many players are long
    override val seeds = 1L..2L

    override fun pack(players: Int, rules: Rules) = packFor(rules, players)
}

class Flip7Test : Flip7Tests(Rules.DEFAULT) {
    private val playingOn = Rules.DEFAULT.with(Flip7.playOn, true)

    @Test
    fun thereAreAsManyOfEachNumberAsItSaysAndOneZero() {
        val pack = packFor(Rules.DEFAULT)

        assertEquals(94, pack.size)
        assertEquals((1..12).associateWith { it } + (0 to 1), pack.filter { it.sign == CardSign.NUMBER }.groupingBy { it.number }.eachCount())
        assertEquals(cards("+2 +4 +6 +8 +10"), pack.filter { it.sign == CardSign.PLUS })
        assertEquals(listOf(1, 3, 3, 3), cards("×2 freeze flip3 secondchance").map { card -> pack.count { it == card } })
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
    fun aTurnIsSetAsideByThoseWhoWaitForOne() {
        val both = listOf(stay, hit)
        val start = game("5", "", "9", next = "5 12")
        assertEquals("with no cards to stay on", listOf(emptyList(), listOf(hit), both), start.setAside)
        assertEquals(listOf(emptyList(), emptyList(), both), start.stays(a).setAside)
        assertEquals("before all have a card", List(3) { emptyList<Move>() }, dealing("5 8 4").onward.setAside)

        val busting = Flip7.play(start, a, hit)
        assertEquals("while the next in turn sees a bust", both, busting.setAside[2])
        assertEquals(listOf(hit), busting.setAside[1])
        assertEquals("once out, and once in turn", listOf(emptyList(), emptyList(), both), busting.onward.setAside)
    }

    @Test
    fun whatIsSetAsideIsDroppedByWhatChangesItsSeatsCards() {
        val both = listOf(stay, hit)

        val freezing = game("5", "8", "9", next = "freeze 1").hits(a)
        assertEquals(listOf(emptyList(), both, both), freezing.setAside)
        assertEquals(listOf(both, emptyList(), emptyList()), freezing.gives(a, to = c).setAside)

        val flipping = game("5", "8", "9", next = "flip3 1 2 3").hits(a).gives(a, to = c)
        assertEquals("while it flips", listOf(both, both, emptyList()), flipping.setAside)

        val sparing = game("5 secondchance", "8", "9", next = "secondchance").hits(a)
        assertEquals("while it may get a Second Chance", List(3) { emptyList<Move>() }, sparing.setAside)
    }

    @Test
    fun everyoneSeesWhatEachSeatsCardsComeTo() {
        val shown = Flip7.view(game("5 ×2 +4", "", "9"), b).piles.associate { it.id to it.tally }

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
        assertEquals(setOf(a), Flip7.waitingOn(landed, able = emptySet()))

        val bust = landed.onward
        assertEquals(Notice("busts on another 8", a, Sound.BUST), Flip7.notice(bust, a))
        assertTrue(Fact("Bust", seats = setOf(a)) in Flip7.facts(bust, a))
        assertEquals(listOf(null, null, null, null), Flip7.view(bust, a).piles.single { it.id == lost(a) }.pieces)
        assertTrue(Flip7.view(bust, a).piles.none { it.id == line(a) || it.id == lost(b) })

        bust.stays(b).stays(c).assertScores(0, 8, 9)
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

        over.assertTold("The round is over", null)
        over.assertScores(5, 8, 10)
        assertEquals(listOf(Fact("Score", "10", setOf(c)), Fact("+10", seats = setOf(c))), Flip7.facts(over, a).takeLast(2))
        assertEquals(List(3) { listOf(nextRound) }, seats(3).map { over.moves(it) })
    }

    @Test
    fun numbersAreDoubledBeforePlusCardsAreAdded() {
        game("5 ×2 8 +4 +10", "8", "9").stays(a).stays(b).stays(c).assertScores(40, 8, 9)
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

        assertNull(Flip7.onward(over))
    }

    @Test
    fun aRoundThatPlaysOnGoesPastSevenForMore() {
        val seven = game("0 1 2 3 4 5", "8", "9", next = "6 7 2", rules = playingOn).hits(a)
        assertEquals(Notice("flips a 6: that's seven!", a, Sound.CHEER), Flip7.notice(seven, b))
        assertEquals("36", Flip7.view(seven, b).piles.single { it.id == line(a) }.tally)

        val turn = seven.stays(b).stays(c)
        assertEquals(listOf(stay, hit), turn.moves(a))

        val eight = turn.hits(a)
        eight.assertTold("flips a 7", a)

        val over = eight.stays(a)
        over.assertTold("The round is over", null)
        over.assertScores(28 + 15, 8, 9)
    }

    @Test
    fun aBustPastSevenLosesTheBonusToo() {
        game("0 1 2 3 4 5", "8", "9", next = "6 3 2", rules = playingOn).hits(a).stays(b).stays(c).hits(a).assertScores(0, 8, 9)
    }

    @Test
    fun aFlipThreeGoesOnPastSevenInARoundThatPlaysOn() {
        val done = game("5", "8", "0 1 2 3 4 5", next = "flip3 6 9 7 1", rules = playingOn).hits(a).gives(a, to = c).flips(c, 3, 2, 1)

        done.assertCards("0 1 2 3 4 5 flip3 6 9 7", c)
        assertEquals(listOf(stay, hit), done.moves(b))
    }

    @Test
    fun theRoundIsOverOnceNoCardsAreLeftToFlip() {
        val over = game("5", "8", "9", next = "1").hits(a)

        over.assertTold("No cards are left, so the round is over", null)
        over.assertScores(6, 8, 9)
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
        val given = game("5", "8", "9", next = "flip3 1 2 3 4").hits(a).gives(a, to = c)
        given.assertTold("gets a Flip Three", c)
        assertEquals(listOf(flip(3)), given.moves(c))
        assertEquals(emptyList<Move>(), given.moves(a) + given.moves(b))

        val one = given.flips(c, 3)
        one.assertTold("flips a 1, 2 to go", c)

        val all = one.flips(c, 2, 1)
        all.assertTold("flips a 3", c)
        all.assertCards("9 flip3 1 2 3", c)
        assertEquals(listOf(stay, hit), all.moves(b))
    }

    @Test
    fun aFlipThreeStopsOnABust() {
        val bust = game("5", "8", "9", next = "flip3 1 9 3").hits(a).gives(a, to = c).flips(c, 3, 2)

        assertEquals(Standing.BUST, bust.standings[c])
        assertEquals(listOf(stay, hit), bust.moves(b))
    }

    @Test
    fun aFlipThreeStopsOnSeven() {
        game("5", "8", "0 1 2 3 4 5", next = "flip3 6 9 3").hits(a).gives(a, to = c).flips(c, 3).assertScores(5, 8, 36)
    }

    @Test
    fun actionsInAFlipThreeCountAndWaitUntilItIsDone() {
        val flipped = game("5", "8", "9", next = "flip3 freeze 1 flip3 2 3 4 5").hits(a).gives(a, to = c).flips(c, 3, 2)
        flipped.assertPile("freeze", acting)
        flipped.assertTold("flips a 1, 1 to go", c)

        val done = flipped.flips(c, 1)
        done.assertCards("9 flip3 1", c)
        done.assertPile("freeze flip3", acting)
        assertEquals(listOf(giving(a), giving(b), giving(c)), done.moves(c))

        val frozen = done.gives(c, to = c)
        frozen.assertPile("flip3", acting)
        assertEquals(listOf(giving(a), giving(b)), frozen.moves(c))

        val again = frozen.gives(c, to = b).flips(b, 3, 2, 1)
        again.assertCards("8 flip3 2 3 4", b)
        assertEquals(listOf(stay, hit), again.moves(b))
    }

    @Test
    fun actionsInAFlipThreeAreDroppedOnABust() {
        val bust = game("5", "8", "9", next = "flip3 freeze 9 3").hits(a).gives(a, to = c).flips(c, 3, 2)

        bust.assertPile("freeze", discard)
        bust.assertPile("", acting)
        assertEquals(listOf(stay, hit), bust.moves(b))
    }

    @Test
    fun aSecondChanceIsKeptAndDiscardedWithTheNumberThatComesUpAgain() {
        val kept = game("5", "8", "9", next = "secondchance 1 2 5 3").hits(a)
        kept.assertCards("5 secondchance", a)
        assertEquals(listOf(stay, hit), kept.moves(b))

        val saved = kept.hits(b).hits(c).hits(a)
        saved.assertTold("is saved by a Second Chance", a)
        saved.assertCards("5", a)
        saved.assertPile("5 secondchance", discard)
        assertEquals(listOf(stay, hit), saved.moves(b))
    }

    @Test
    fun aSecondChanceInAFlipThreeCanSaveItsSeatInIt() {
        val saved = game("5", "8", "9", next = "flip3 secondchance 9 3 4").hits(a).gives(a, to = c).flips(c, 3, 2, 1)

        saved.assertCards("9 flip3 3", c)
        assertEquals(Standing.IN, saved.standings[c])
    }

    @Test
    fun anotherSecondChanceInAFlipThreeIsGivenAtOnce() {
        val turned = game("1", "8", "5 secondchance", next = "flip3 secondchance 5 5 2").hits(a).gives(a, to = c).flips(c, 3)
        assertEquals(listOf(giving(a), giving(b)), turned.moves(c))

        val given = turned.gives(c, to = b)
        given.assertCards("8 secondchance", b)
        assertEquals(listOf(flip(2)), given.moves(c))
        assertEquals(Standing.BUST, given.flips(c, 2, 1).standings[c])
    }

    @Test
    fun anotherSecondChanceGoesToSomeoneWithoutOne() {
        val turned = game("5 secondchance", "8", "9", next = "secondchance 1").hits(a)
        assertEquals(listOf(giving(b), giving(c)), turned.moves(a))

        val given = turned.gives(a, to = c)
        given.assertTold("gets a Second Chance", c)
        given.assertCards("9 secondchance", c)

        game("5 secondchance", "8 secondchance", "9", next = "secondchance 1").hits(a).assertCards("9 secondchance", c)

        val spare = game("5 secondchance", "8 secondchance", "9 secondchance", next = "secondchance 1").hits(a)
        spare.assertTold("has no use for the Second Chance", a)
        spare.assertPile("secondchance", discard)
    }

    @Test
    fun everySecondChanceIsKeptIfTheRulesSaySoAndSavesOnce() {
        val kept = game("5 secondchance", "8", "9", next = "secondchance 5 5 5 1", rules = Rules.DEFAULT.with(Flip7.chances, true)).hits(a).stays(b).stays(c)
        kept.assertCards("5 secondchance secondchance", a)

        val saved = kept.hits(a)
        saved.assertCards("5 secondchance", a)

        val again = saved.hits(a)
        again.assertCards("5", a)
        assertEquals(listOf(stay, hit), again.moves(a))
        assertEquals(Standing.BUST, again.hits(a).standings[a])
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
        val done = dealing("flip3 1 2 3 4 5 6").onward.gives(a, to = b).flips(b, 3, 2, 1)

        done.assertCards("flip3 1 2 3 4", b)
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
        val over = game("5 secondchance", "8", "9", next = "12 11 10 4").stays(a).stays(b).stays(c)
        val dealt = Flip7.play(over, b, nextRound)

        dealt.assertPile("secondchance 5 8 9", discard)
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
        fun over(target: Int, vararg points: Int) = game("5", "8", "9", rules = Rules.DEFAULT.with(Flip7.targetOption, target)).scoring(*points).stays(a).stays(b).stays(c)
        fun ended(target: Int, vararg points: Int) = Flip7.outcome(over(target, *points))

        assertEquals(listOf(setOf(b), setOf(a), setOf(c)), ended(200, 190, 198, 10)?.places)
        assertNull(ended(200, 190, 190, 190))
        assertNull(ended(200, 198, 195, 10))
        assertEquals(Notice("It's a tie at 203, so play another round"), Flip7.notice(over(200, 198, 195, 10), a))
        assertEquals(wonBy(setOf(a), players = 3), ended(100, 96, 1, 0))
    }
}
