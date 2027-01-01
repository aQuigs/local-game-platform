package com.sqftware.gamenight.games.liarsdice

import com.sqftware.gamenight.games.liarsdice.LiarsDice.bidding
import com.sqftware.gamenight.games.liarsdice.LiarsDice.liar
import com.sqftware.gamenight.games.liarsdice.LiarsDice.roll
import com.sqftware.gamenight.games.liarsdice.LiarsDice.spotOn
import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.playedBy
import com.sqftware.gamenight.table.results
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiarsDiceTest : GameContract<LiarsDiceState>(LiarsDice) {
    override val seeds = 1L..2L

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)

    private val tame = Rules.DEFAULT.with(LiarsDice.wildOption, false)
    private val exact = Rules.DEFAULT.with(LiarsDice.spotOnOption, true)

    /** A round with each seat's dice given as a word, such as "225". Ann bids first. */
    private fun round(vararg dice: String, rules: Rules = Rules.DEFAULT) = LiarsDice.round(dice.map { held -> held.map { Die(it.digitToInt()) } }, rounds = 1, rules)

    private fun LiarsDiceState.bid(seat: Seat, count: Int, face: Int) = LiarsDice.making(this, seat, bidding(Bid(count, face)))

    private fun LiarsDiceState.say(seat: Seat, word: Move) = LiarsDice.making(this, seat, word)

    private fun LiarsDiceState.bids(seat: Seat) = LiarsDice.legalMoves(this, seat).mapNotNull { (it as? Move.Say)?.bid }

    private fun LiarsDiceState.seen(by: Seat, of: Seat) = LiarsDice.view(this, by).piles.firstOrNull { it.id == LiarsDice.dice(of) }?.pieces?.map { (it as Die?)?.face }

    private val LiarsDiceState.held get() = dice.values.map { it.size }

    private val LiarsDiceState.notice get() = LiarsDice.view(this, ann).notice

    @Test
    fun everyoneStartsWithAsManyDiceAsTheHouseRuleSays() {
        assertEquals(listOf(5, 5, 5), LiarsDice.start(3, Rules.DEFAULT, seed = 1).held)
        assertEquals(listOf(15, 15), LiarsDice.start(2, Rules.DEFAULT.with(LiarsDice.diceOption, 15), seed = 1).held)
    }

    @Test
    fun aCrowdWithTooManyDiceForEveryPhoneToBeToldOfTheBidsHasAsManyAsItCan() {
        fun dice(players: Int, each: Int) = Rules.DEFAULT.with(LiarsDice.diceOption, each).playedBy(LiarsDice, players)[LiarsDice.diceOption]

        assertEquals(listOf(15, 14, 6), listOf(16, 17, 40).map { dice(it, each = 15) })
        assertEquals(5, dice(players = 40, each = 5))
    }

    @Test
    fun anySeatMayBeTheFirstToBid() {
        assertEquals(setOf(ann, bob, cat), (1L..50).map { LiarsDice.start(3, Rules.DEFAULT, it).turn }.toSet())
    }

    @Test
    fun theFirstDiceLieUnseenUntilTheyAreRolledByThemselves() {
        val dealt = LiarsDice.start(2, Rules.DEFAULT, seed = 1)
        val rolled = checkNotNull(LiarsDice.onward(dealt))

        assertEquals(List(5) { null }, dealt.seen(by = ann, of = ann))
        assertEquals(rolled.dice.getValue(ann).map { it.face }, rolled.seen(by = ann, of = ann))
        assertEquals(listOf(0, 1), listOf(dealt, rolled).map { LiarsDice.view(it, ann).piles.first().rolls.distinct().single() })
        assertEquals(null, LiarsDice.onward(rolled))
    }

    @Test
    fun aSeatSeesOnlyItsOwnDiceUntilABidIsCalled() {
        val bid = round("25", "36").bid(ann, 1, 2)
        assertEquals(listOf(2, 5), bid.seen(by = ann, of = ann))
        assertEquals(listOf(null, null), bid.seen(by = ann, of = bob))

        val called = bid.say(bob, liar)
        assertEquals(listOf(3, 6), called.seen(by = ann, of = bob))

        assertTrue(called.say(bob, roll).seen(by = ann, of = bob)!!.all { it == null })
    }

    override fun checks(playthrough: Playthrough<LiarsDiceState>) = super.checks(playthrough) + ::diceStayHiddenThroughAllTheBiddingOfAnyGame

    private fun diceStayHiddenThroughAllTheBiddingOfAnyGame(match: Match<LiarsDiceState>, told: String) {
        val seen = match.seats.map { match.snapshot(it) }
        if (seen.all { roll in it.moves || it.moves.isEmpty() }) return

        for ((seat, shown) in match.seats.zip(seen)) {
            val others = shown.view.piles.filter { it.id.seat != null && it.id.seat != seat }
            assertTrue(told, others.all { pile -> pile.pieces.all { it == null } && pile.faded.isEmpty() })
        }
    }

    @Test
    fun theFirstBidMayBeAnyAndCannotBeCalled() {
        val moves = LiarsDice.legalMoves(round("25", "36", rules = exact), ann)

        assertEquals(bidding(Bid(1, 2)), moves.first())
        assertEquals(bidding(Bid(4, 6)), moves.last())
        assertEquals(4 * 5, moves.size)
    }

    @Test
    fun aBidIsHigherByItsCountOrElseByItsFace() {
        val bids = round("25", "36").bid(ann, 2, 4).bids(bob)

        assertEquals(listOf(Bid(2, 5), Bid(2, 6), Bid(3, 2)), bids.take(3))
        assertEquals(Bid(4, 6), bids.last())
    }

    @Test
    fun theHighestBidThereIsCanOnlyBeCalled() {
        assertEquals(listOf(liar), LiarsDice.legalMoves(round("2", "3").bid(ann, 2, 6), bob))
    }

    @Test
    fun onesAreBidOnOnlyWhereTheyAreNotWild() {
        assertTrue(round("25", "36").bids(ann).none { it.face == 1 })
        assertEquals(Bid(1, 1), round("25", "36", rules = tame).bids(ann).first())
    }

    @Test
    fun aBidderCaughtLyingLosesADieThenRollsAndBidsFirst() {
        val called = round("25", "36", "44").bid(ann, 2, 5).say(bob, liar)

        assertEquals(Notice("loses a die: there is one 5", ann), called.notice)
        assertEquals("shown as they were called", listOf(2, 2, 2), called.held)

        val next = called.say(ann, roll)
        assertEquals(listOf(1, 2, 2), next.held)
        assertEquals(Notice("bids first", ann), next.notice)
    }

    @Test
    fun aCallerWhoIsWrongLosesADie() {
        val called = round("25", "56", "44").bid(ann, 2, 5).say(bob, liar)

        assertEquals(Notice("loses a die: there are two 5s", bob), called.notice)
        assertEquals(listOf(2, 1, 2), called.say(bob, roll).held)
    }

    @Test
    fun wildOnesCountAsWhatIsBid() {
        val bid = { rules: Rules -> round("15", "16", rules = rules).bid(ann, 3, 5).say(bob, liar).notice }

        assertEquals(Notice("loses a die: there are three 5s", bob), bid(Rules.DEFAULT))
        assertEquals(Notice("loses a die: there is one 5", ann), bid(tame))
    }

    @Test
    fun onceABidIsCalledTheDiceThatAreNotPartOfItFade() {
        val bid = round("152", "364").bid(ann, 1, 5)
        val faded = { state: LiarsDiceState -> LiarsDice.view(state, ann).piles.filter { it.id.seat != null }.map { it.faded } }

        assertEquals(listOf(emptySet<Int>(), emptySet()), faded(bid))
        assertEquals(listOf(setOf(2), setOf(0, 1, 2)), faded(bid.say(bob, liar)))
    }

    @Test
    fun aSeatThatLosesItsLastDieIsOutAndTheNextRolls() {
        val called = round("3", "44", "66").bid(ann, 1, 5).say(bob, liar)
        assertEquals(Notice("is out: there are no 5s", ann), called.notice)

        val next = called.say(bob, roll)
        assertEquals(listOf(0, 2, 2), next.held)
        assertEquals(null, next.seen(by = bob, of = ann))
        assertEquals("ann is passed over", bob, next.bid(bob, 1, 2).bid(cat, 1, 3).turn)
    }

    @Test
    fun theLastSeatWithDiceWinsAtOnce() {
        val over = round("3", "44").bid(ann, 1, 5).say(bob, liar)

        assertEquals(outcomeOf(listOf(setOf(bob), setOf(ann))), LiarsDice.outcome(over))
        assertEquals(Notice("is out: there are no 5s", ann), over.notice)
        assertEquals("the dice that settled it are seen", listOf(3), over.seen(by = bob, of = ann))
        assertEquals(emptyList<Move>(), LiarsDice.legalMoves(over, bob))
    }

    @Test
    fun aBidCalledSpotOnCostsEveryoneElseADie() {
        val called = round("25", "56", "4", rules = exact).bid(ann, 2, 5).say(bob, spotOn)
        assertEquals(Notice("is spot on! Everyone else loses a die", bob), called.notice)

        val next = called.say(bob, roll)
        assertEquals(listOf(1, 2, 0), next.held)
        assertEquals(setOf(ann, bob), next.contenders.stillIn)
    }

    @Test
    fun aBidCalledSpotOnCanPutSeveralOutAtOnceAndSoEndTheGame() {
        val over = round("5", "56", "5", rules = exact).bid(ann, 3, 5).say(bob, spotOn)

        assertEquals(outcomeOf(listOf(setOf(bob), setOf(ann, cat))), LiarsDice.outcome(over))
    }

    @Test
    fun aBidWronglyCalledSpotOnCostsItsCallerADie() {
        val called = round("25", "55", "44", rules = exact).bid(ann, 2, 5).say(bob, spotOn)

        assertEquals(Notice("loses a die: there are three 5s", bob), called.notice)
        assertEquals(listOf(2, 1, 2), called.say(bob, roll).held)
    }

    @Test
    fun bidsAreCalledSpotOnOnlyByHouseRule() {
        assertTrue(spotOn !in LiarsDice.legalMoves(round("25", "36").bid(ann, 1, 2), bob))
    }

    @Test
    fun aBidIsSaidInWordsHoweverManyDiceItIsOf() {
        assertEquals(listOf("Bid one 6", "Bid twenty 2s", "Bid thirty-six 6s"), listOf(Bid(1, 6), Bid(20, 2), Bid(36, 6)).map { bidding(it).word })
    }

    @Test
    fun theTableShowsTheLastBidAndWhatEachSeatHasBid() {
        val view = LiarsDice.view(round("25", "36", "44").bid(ann, 1, 2).bid(bob, 2, 5), cat)

        assertEquals(listOf(Die(5), Die(5)), view.piles.single { it.id == LiarsDice.bidOn }.pieces)
        assertEquals(listOf("one 2" to setOf(ann), "two 5s" to setOf(bob)), view.facts.filter { it.seats.isNotEmpty() }.map { it.label to it.seats })
        assertEquals(Notice("bids two 5s", bob), view.notice)
    }

    @Test
    fun theTableSaysWhether1sAreWild() {
        fun isSaid(isWild: Boolean) = Fact("1s are wild") in LiarsDice.view(round("25", rules = Rules.DEFAULT.with(LiarsDice.wildOption, isWild)), ann).facts

        assertEquals(listOf(true, false), listOf(true, false).map(::isSaid))
    }

    private val ones = Rules.DEFAULT.with(LiarsDice.onesOption, true)

    private fun LiarsDiceState.lowest(seat: Seat) = bids(seat).groupBy { it.face }.mapValues { (_, bids) -> bids.minOf { it.count } }

    @Test
    fun halfAsManyOnesBeatABidWhereThatIsTheRule() {
        val bid = round("22222", "33333", rules = ones).bid(ann, 5, 3)

        assertEquals(mapOf(2 to 6, 3 to 6, 4 to 5, 5 to 5, 6 to 5, 1 to 3), bid.lowest(bob))
    }

    @Test
    fun goingBackFromOnesTakesMoreThanTwiceAsMany() {
        val bid = round("22222", "33333", rules = ones).bid(ann, 3, 3).bid(bob, 2, 1)

        assertEquals(mapOf(1 to 3) + (2..6).associateWith { 5 }, bid.lowest(ann))
    }

    @Test
    fun onlyOnesCountTowardABidOnThem() {
        assertEquals(listOf(5, 4), round("11222", "33333", rules = ones).bid(ann, 2, 3).bid(bob, 3, 1).say(ann, liar).say(bob, roll).held)
    }

    @Test
    fun aRoundStartsWithABidOnOnesOnlyFromASeatWithOneDie() {
        assertEquals(setOf(2, 3, 4, 5, 6), round("22", "3", rules = ones).bids(ann).map { it.face }.toSet())
        assertEquals(setOf(1, 2, 3, 4, 5, 6), round("2", "33", rules = ones).bids(ann).map { it.face }.toSet())
    }

    @Test
    fun aLieIsToldByItsBidderAndCaughtByWhoeverCallsIt() {
        val results = LiarsDice.results(round("2", "3"), players = 2, ann to bidding(Bid(1, 2)), bob to bidding(Bid(2, 4)), ann to liar)

        assertEquals(listOf(0, 1), results.line("Lies told"))
        assertEquals(listOf(0, 1), results.line("Caught lying"))
        assertEquals(listOf(1, 0), results.line("Right calls"))
        assertNull(results.line("Wrong calls"))
    }
}
