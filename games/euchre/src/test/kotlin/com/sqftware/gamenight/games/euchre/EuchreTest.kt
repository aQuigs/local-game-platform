package com.sqftware.gamenight.games.euchre

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.playable
import com.sqftware.gamenight.cards.playing
import com.sqftware.gamenight.cards.positionsOf
import com.sqftware.gamenight.cards.sayable
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SideScore
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.prompt
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.settled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EuchreContractTest : CardGameContract<EuchreState>(Euchre) {
    override fun pack(players: Int, rules: Rules) = Euchre.packFor(rules)

    /** Seven seats in a row seldom pass, so no game comes to a dealer that may. */
    override val beyondRandomPlay = setOf("euchre.stickTheDealer=false")
}

/** The last seat deals, so the first speaks first and leads. */
class EuchreTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    /** With hearts trump the first seat holds its five highest cards, so it takes every trick. */
    private val strong = listOf("JH JD AH KH QH", "9C 10C JC QC KC", "9S 10S JS QS KS", "9D 10D QD KD AD")

    private fun dealt(hands: List<String> = strong, turnedUp: String = "9H", rules: Rules = Rules.DEFAULT): EuchreState {
        val held = hands.map(::cards)

        return Euchre.deal(held, Euchre.packFor(rules) - held.flatten().toSet() - card(turnedUp), cards(turnedUp), rules)
    }

    private fun EuchreState.saying(seat: Seat, word: String) = Euchre.making(this, seat, Move.Say(word))

    private fun EuchreState.passing(times: Int) = (0..<times).fold(this) { state, pass -> state.saying(Seat(pass % 4), "Pass") }

    private fun EuchreState.discarding(text: String) =
        Euchre.making(this, dealer, Move.Play(Tricks.hand(dealer), listOf(held(dealer).indexOf(card(text))), Tricks.undealt, word = "Discard"))

    private fun EuchreState.playing(text: String) = Euchre.playing(this, text)

    private fun EuchreState.held(seat: Seat) = tricks.table[Tricks.hand(seat)]

    private fun EuchreState.scoring(ours: Int, theirs: Int) = copy(scores = partners.zip(listOf(ours, theirs)).toMap())

    /** Tricks about to be played with hearts trump, in hands as short as a test needs. */
    private fun inHearts(vararg hands: String) = dealt(hands.toList(), turnedUp = "QH").copy(trump = Suit.HEARTS, maker = Maker(a, alone = false))

    /** Nobody is to act but [seat], which may say [words]. */
    private fun EuchreState.assertSays(seat: Seat, vararg words: String) {
        assertEquals(listOf(seat), seats(4).filter { Euchre.legalMoves(this, it).isNotEmpty() })
        assertEquals(words.toList(), Euchre.sayable(this, seat))
    }

    @Test
    fun everySeatIsDealtFiveOfTheNinesAndUpAndOneMoreIsTurnedUp() {
        val start = Euchre.start(players = 4, Rules.DEFAULT, seed = 1)

        assertEquals(24, start.tricks.table.cards.toSet().size)
        assertEquals(List(4) { 5 }, seats(4).map { start.held(it).size })
        assertEquals(listOf(1, 3), listOf(Tricks.turnedUp, Tricks.undealt).map { start.tricks.table[it].size })
        start.assertSays(b, "Order up", "Pass")
    }

    @Test
    fun aSeatOrdersUpTheCardTurnedUpAndTheDealerTakesItAndDiscards() {
        val passed = dealt().passing(1)
        passed.assertSays(b, "Order up", "Pass")
        assertEquals(Notice("passes", a), Euchre.notice(passed, c))

        val ordered = passed.saying(b, "Order up")
        ordered.assertSays(b, "With partner", "Alone")
        assertEquals(Notice("orders it up", b), Euchre.notice(ordered, c))

        val taken = ordered.saying(b, "With partner")
        assertEquals(cards("9D 10D QD KD AD 9H"), taken.held(d))
        assertEquals(listOf(Notice("orders it up", b), Notice("Pick a card to discard")), listOf(c, d).map { Euchre.notice(taken, it) })
        assertEquals(listOf(0, 0, 0, 6), seats(4).map { Euchre.legalMoves(taken, it).size })

        val discarded = taken.discarding("9D")
        assertEquals(cards("10D QD KD AD 9H"), discarded.held(d))
        assertEquals(card("9D"), discarded.tricks.table[Tricks.undealt].last())
        assertEquals(5, Euchre.playable(discarded, a).size)
        assertEquals(
            listOf(Fact("Dealer", seats = setOf(d)), Fact("Trump", "Hearts"), Fact("Maker", seats = setOf(b))),
            Euchre.facts(discarded, a).filter { it.label in setOf("Dealer", "Trump", "Maker") },
        )
    }

    @Test
    fun onceItIsTurnedDownEachSeatMayNameAnotherSuit() {
        val turnedDown = dealt().passing(4)

        assertEquals(cards(""), turnedDown.tricks.table[Tricks.turnedUp])
        turnedDown.assertSays(a, "Clubs", "Diamonds", "Spades", "Pass")

        val named = turnedDown.passing(1).saying(b, "Spades")

        assertEquals(Suit.SPADES, named.trump)
        assertEquals(Notice("names spades", b), Euchre.notice(named, a))
        assertEquals(5, Euchre.playable(named.saying(b, "With partner"), a).size)
    }

    @Test
    fun aDealerWhoIsStuckMustNameASuit() {
        dealt().passing(7).assertSays(d, "Clubs", "Diamonds", "Spades")
    }

    @Test
    fun aDealerWhoIsNotStuckMayPassAndTheNextSeatDeals() {
        val out = dealt(rules = Rules.DEFAULT.with(Euchre.stickTheDealer, false)).passing(8)

        assertEquals(Notice("Everyone passes"), Euchre.notice(out, a))
        assertEquals(List(4) { listOf(nextHand) }, seats(4).map { Euchre.legalMoves(out, it) })

        val next = Euchre.making(out, c, nextHand)

        assertEquals(a, next.dealer)
        next.assertSays(b, "Order up", "Pass")
    }

    @Test
    fun theJackOfTrumpIsHighestAndTheOtherJackOfItsColorIsATrumpAndNext() {
        fun winner(led: String, followed: String) =
            inHearts("$led 9C", "$followed 10C", "9S AC", "10S KC").playing("$led $followed 9S 10S").tricks.winner

        assertEquals(b, winner("JD", "JH"))
        assertEquals(b, winner("AH", "JD"))
        assertEquals(b, winner("AD", "JD"))
        assertEquals(a, winner("AH", "JS"))
        assertEquals(a, winner("AD", "KD"))

        for ((trump, left) in mapOf(Suit.CLUBS to "JS", Suit.SPADES to "JC", Suit.DIAMONDS to "JH", Suit.HEARTS to "JD")) {
            assertEquals(trump, Euchre.order(trump).suit(card(left)))
        }
    }

    @Test
    fun theLeftBowerFollowsTrumpAndNotTheSuitPrintedOnIt() {
        val ready = inHearts("9H 9D", "JD AD KC", "9S", "9C")

        assertEquals(cards("JD").toSet(), Euchre.playable(ready.playing("9H"), b))
        assertEquals(cards("AD").toSet(), Euchre.playable(ready.playing("9D"), b))
    }

    @Test
    fun aMakerWhoPlaysAloneLeavesTheirPartnerOut() {
        val alone = dealt().passing(1).saying(b, "Order up").saying(b, "Alone")

        // The dealer is the partner left out, so nobody takes the card
        assertEquals(cards("9H"), alone.tricks.table[Tricks.turnedUp])
        assertEquals(listOf(a, b, c), alone.tricks.playing)
        assertEquals(Notice("plays alone", b), Euchre.notice(alone, a))
        assertEquals(Fact("Maker", "Alone", setOf(b)), Euchre.facts(alone, a).single { it.label == "Maker" })
        assertEquals(Notice("wins the trick", a), Euchre.notice(alone.playing("JH 9C 9S"), d))

        val byTheDealersFoe = dealt().saying(a, "Order up").saying(a, "Alone").discarding("9H")
        assertEquals(listOf(a, b, d), byTheDealersFoe.tricks.playing)

        val leaderLeftOut = dealt().passing(2).saying(c, "Order up").saying(c, "Alone").discarding("9H")
        assertEquals(b, leaderLeftOut.tricks.turn)
    }

    /** The cards written are played in that order, less those of a seat left out. */
    private fun EuchreState.playingOut(text: String) = playing(text.split(" ").filter { word -> tricks.playing.any { card(word) in held(it) } }.joinToString(" "))

    /** The hand in which [maker] orders up hearts and the first seat takes every trick. */
    private fun marched(maker: Seat, how: String = "With partner", before: EuchreState = dealt()) =
        before.passing(maker.index).saying(maker, "Order up").saying(maker, how).discarding("9H")
            .playingOut("JH 9C 9S 9D JD 10C 10S 10D AH JC JS QD KH QC QS KD QH KC KS AD")

    @Test
    fun theMakersScoreTwoForEveryTrickAndFourIfOneOfThemPlayedAlone() {
        assertEquals(listOf(2, 0), marched(a).scores.values.toList())
        assertEquals(listOf(4, 0), marched(a, "Alone").scores.values.toList())
        assertEquals(Notice("and partner score 2 points", a), Euchre.notice(marched(a), b))
        assertEquals(List(4) { listOf(nextHand) }, seats(4).map { Euchre.legalMoves(marched(a), it) })
    }

    /** With hearts trump the first seat takes the first three tricks, and the second the fourth. */
    private val fair = listOf("JH AH KH 9C 9S", "10C AC 10S KS QD", "JC QC JS QS KD", "KC 10D JD AS 9D")
    private val three = "JH QD KD JD AH 10S JS 9D KH 10C JC 10D"
    private val four = "$three 9C AC QC KC"

    @Test
    fun makersWhoTakeThreeOrFourScoreOneEvenAlone() {
        fun over(how: String) = dealt(fair).saying(a, "Order up").saying(a, how).discarding("9H").playingOut("$four KS QS AS 9S")

        assertEquals(listOf(1, 0), over("With partner").scores.values.toList())
        assertEquals(listOf(1, 0), over("Alone").scores.values.toList())
        assertEquals(Notice("and partner score 1 point", a), Euchre.notice(over("With partner"), b))
    }

    @Test
    fun makersWhoFallShortAreEuchredForTwo() {
        val over = marched(b)

        assertEquals(listOf(2, 0), over.scores.values.toList())
        assertEquals(Notice("and partner euchre them for 2 points", a), Euchre.notice(over, b))
    }

    @Test
    fun theFirstSideToTenWins() {
        val over = marched(a, before = dealt().scoring(8, 9))

        assertEquals(outcomeOf(listOf(setOf(a, c), setOf(b, d)), tied = emptySet()), Euchre.outcome(over))
        assertEquals(Notice("and partner win the game", a), Euchre.notice(over, b))
        assertEquals(emptyList<Move>(), Euchre.legalMoves(over, a))
        assertNull(Euchre.outcome(marched(a, before = dealt().scoring(7, 9))))
    }

    @Test
    fun whereNobodyPlaysAloneTheHandStartsOnceTrumpIsNamed() {
        val named = dealt(rules = Rules.DEFAULT.with(Euchre.aloneOption, false)).passing(4).saying(a, "Spades")

        assertEquals(Maker(a, alone = false), named.maker)
        assertEquals(Notice("names spades", a), Euchre.notice(named, b))
        assertEquals(5, Euchre.playable(named, a).size)
    }

    @Test
    fun aJokerIsTheHighestTrumpAndFollowsItsSuit() {
        val led = inHearts("9H 9C", "*S 10C", "JH AC", "AH KC").playing("9H")

        assertEquals(cards("*S").toSet(), Euchre.playable(led, b))
        assertEquals(b, led.playing("*S JH AH").tricks.winner)
    }

    @Test
    fun aJokerTurnedUpCountsAsASpade() {
        val joker = dealt(turnedUp = "*S")

        assertEquals(Suit.SPADES, joker.saying(a, "Order up").trump)
        joker.passing(4).assertSays(a, "Clubs", "Diamonds", "Hearts", "Pass")
    }

    @Test
    fun theTableSaysHowManyPointsWin() {
        val five = dealt(rules = Rules.DEFAULT.with(Euchre.targetOption, 5)).scoring(5, 0)

        assertEquals(outcomeOf(partners, tied = emptySet()), Euchre.outcome(five))
        assertNull(Euchre.outcome(five.copy(rules = Rules.DEFAULT)))
    }

    @Test
    fun eachSeatIsToldItsPartnerAndBothSidesScores() {
        val views = seats(4).map { Euchre.view(dealt().scoring(4, 7), it) }

        assertEquals(listOf(c, d, a, b).map(::setOf), views.map { it.partners })
        // What partners share is said of the one whose view it is
        assertEquals(listOf(setOf(a), setOf(b, d)), Euchre.view(settling(three), a).facts.filter { it.label == "Tricks" }.map { it.seats })
        assertEquals(List(4) { listOf(SideScore(setOf(a, c), 4), SideScore(setOf(b, d), 7)) }, views.map { it.scores })
    }

    private fun EuchreState.leadAtOnce(seat: Seat) = Euchre.legalMoves(this, seat).filterIsInstance<Move.Play>().singleOrNull { it.most != null }

    /** The cards of which [seat] may lead any few at once. */
    private fun EuchreState.atOnce(seat: Seat) = leadAtOnce(seat)?.positions.orEmpty().map(held(seat)::get)

    @Test
    fun aLeaderMayPlayTheHighestCardsStillUnseenAtOnce() {
        assertEquals(cards("JH JD"), inHearts("JH JD KH", "9C 10C JC", "9S 10S JS", "AH 10D QD").atOnce(a))
        assertEquals("the right bower is still out", cards(""), inHearts("JD AH", "JH 10C", "9S 10S", "9D 10D").atOnce(a))
        assertEquals("only the leader", cards(""), inHearts("9C JH", "JD AH", "9S 10S", "9D 10D").atOnce(b))

        val bowerPlayed = inHearts("9H AC JD AH", "9S 10C 10S JS", "JH 9C JC QC", "9D 10D QD KD").playing("9H 9S JH 9D 9C 10D AC 10C")
        assertEquals("the trick is yet to be collected", cards(""), bowerPlayed.atOnce(a))
        assertEquals(cards("JD AH"), Euchre.making(bowerPlayed, a, bowerPlayed.tricks.collecting).atOnce(a))
    }

    @Test
    fun aCardOfAnotherSuitIsSureOnlyOnceEveryTrumpIsSeen() {
        // The kitty may hold any trump that has not been seen
        val unseen = inHearts("JH AC", "9C 10C", "9S 10S", "9D 10D")
        assertEquals(cards(""), unseen.atOnce(a))

        val kitty = unseen.tricks.table.moveAll(Tricks.undealt, Tricks.won(b))
        assertEquals(cards("JH AC"), unseen.copy(tricks = unseen.tricks.copy(table = kitty)).atOnce(a))
    }

    @Test
    fun aCardTurnedDownOrDiscardedIsSeen() {
        val hands = listOf("JH AH 9C 9S 9D", "10C JC QC 10S JS", "KC QS KS 10D QD", "AC AS KD AD 10H")
        fun topped(passes: Int) = Euchre.deal(hands.map(::cards), kitty = cards("9H QH KH JD"), turnedUp = emptyList()).copy(trump = Suit.HEARTS, maker = Maker(a, alone = false), passes = passes)

        assertEquals(cards(""), topped(passes = 0).atOnce(a))
        assertEquals(cards("JH AH"), topped(passes = 4).atOnce(a))
        assertEquals(cards("JH AH"), topped(passes = 0).copy(dealer = a).atOnce(a))
    }

    @Test
    fun cardsLedAtOnceEachLeadATrickOfTheirOwn() {
        val dealt = inHearts("JH JD", "9C 10C", "9S 10S", "9D 10D")
        val led = Euchre.making(dealt, a, checkNotNull(dealt.leadAtOnce(a)))
        assertEquals(listOf(cards("JH"), cards("JD")), listOf(Tricks.played(a), Euchre.ahead(a)).map { led.tricks.table[it] })

        val seen = led.playing("9C 9S").let { Euchre.play(it, d, Move.Play(Tricks.hand(d), listOf(0), Tricks.played(d))) }
        assertEquals("the trick is seen before the next", cards("JH"), seen.tricks.table[Tricks.played(a)])

        val next = checkNotNull(Euchre.onward(seen))
        assertEquals(cards("JD"), next.tricks.table[Tricks.played(a)])
        assertEquals(b, next.tricks.turn)

        val over = next.playing("10C 10S 10D")
        assertTrue(over.tricks.over)
        assertEquals(2, over.tricks.taken(a))
        assertNull(Euchre.onward(over))
    }

    @Test
    fun withoutTheRuleCardsAreLedOneAtATime() {
        val dealt = inHearts("JH JD", "9C 10C", "9S 10S", "9D 10D")

        assertEquals(cards(""), dealt.copy(rules = Rules.DEFAULT.with(Euchre.sureWinners, false)).atOnce(a))
    }

    private val quickEnd = Move.Say("Quick end")

    private fun EuchreState.enders() = seats(4).filter { quickEnd in Euchre.legalMoves(this, it) }

    private fun settling(text: String, ours: Int = 0) = dealt(fair).scoring(ours, 0).saying(a, "Order up").saying(a, "With partner").discarding("9H").playing(text)

    @Test
    fun anyoneMayEndAHandOnceTheTricksLeftCannotChangeTheScore() {
        assertEquals("a march is still on", emptyList<Seat>(), settling(three).enders())

        val settled = settling(four)
        assertEquals(seats(4), settled.enders())
        assertEquals(setOf(b), Euchre.waitingOn(settled, seats(4).toSet()))

        val ended = Euchre.making(settled, d, quickEnd)
        assertEquals(listOf(1, 0), ended.scores.values.toList())
        assertEquals(Notice("and partner score 1 point", a), Euchre.notice(ended, b))
        assertEquals(List(4) { listOf(nextHand) }, seats(4).map { Euchre.legalMoves(ended, it) })

        val next = Euchre.making(ended, c, nextHand)
        assertEquals(List(4) { 5 }, seats(4).map { next.held(it).size })
        next.assertSays(b, "Order up", "Pass")
    }

    @Test
    fun aHandIsSettledOnceTheMakersAreEuchred() {
        val taking = dealt().passing(1).saying(b, "Order up").saying(b, "With partner").discarding("9H").playing("JH 9C 9S 9D JD 10C 10S 10D")
        assertEquals(emptyList<Seat>(), taking.enders())

        val ended = Euchre.making(taking.playing("AH JC JS QD"), b, quickEnd)
        assertEquals(listOf(2, 0), ended.scores.values.toList())
    }

    @Test
    fun aHandIsSettledOnceItWinsTheGame() {
        assertEquals(emptyList<Seat>(), settling(three, ours = 8).enders())

        val settled = settling(three, ours = 9)
        assertEquals(seats(4), settled.enders())
        assertEquals(outcomeOf(partners, tied = emptySet()), Euchre.outcome(Euchre.making(settled, a, quickEnd)))
    }

    /** The first seat holds three 9s and 10s, and the second seat does too. */
    private val farmers = listOf("9C 10C 9S AH KH", "9D 10D 10S JC QC", "KC JS QS KS QD", "KD AD JH JD QH")

    private val withFarmers = Rules.DEFAULT.with(Euchre.farmersHand, true)

    private fun EuchreState.swaps(seat: Seat) = Euchre.legalMoves(this, seat).filterIsInstance<Move.Play>().map { it.positions.map(held(seat)::get) }

    private fun EuchreState.swapping(seat: Seat, text: String) =
        Euchre.making(this, seat, Move.Play(Tricks.hand(seat), held(seat).positionsOf(cards(text)), Tricks.undealt, word = "Swap"))

    @Test
    fun aFarmerSwapsThreeNinesAndTensForTheKittyBeforeSaying() {
        val dealt = dealt(farmers, rules = withFarmers)
        assertEquals(listOf(cards("9C 10C 9S")), dealt.swaps(a))
        assertEquals("not before its turn", emptyList<List<Any>>(), dealt.swaps(b))
        assertEquals("three of any four", 4, dealt(listOf("9C 10C 9S 10S AH", "9D 10D JC QC KH", "KC JS QS KS QD", "KD AD JH JD QH"), rules = withFarmers).swaps(a).size)

        val swapped = dealt.swapping(a, "9C 10C 9S")
        assertEquals(cards("AH KH AC AS 10H").toSet(), swapped.held(a).toSet())
        assertEquals(cards("9C 10C 9S").toSet(), swapped.tricks.table[Tricks.undealt].toSet())
        assertEquals(cards("9H"), swapped.tricks.table[Tricks.turnedUp])
        assertEquals(Notice("swaps three for the kitty", a), Euchre.notice(swapped, b))
        swapped.assertSays(a, "Order up", "Pass")
        assertEquals("only one farmer a hand", emptyList<List<Any>>(), swapped.passing(1).swaps(b))
    }

    @Test
    fun aFarmerWhoPassesItUpLeavesTheSwapToTheNext() {
        assertEquals(listOf(cards("9D 10D 10S")), dealt(farmers, rules = withFarmers).passing(1).swaps(b))
        assertEquals("not once the card is turned down", emptyList<List<Any>>(), dealt(farmers, rules = withFarmers).passing(5).swaps(b))
        assertEquals("not without the rule", emptyList<List<Any>>(), dealt(farmers).swaps(a))
    }

    private val withStealing = Rules.DEFAULT.with(Euchre.stealing, true)

    private val deal = Move.Say("Deal")
    private val callOut = Move.Say("Call it out")

    private fun EuchreState.callers() = seats(4).filter { callOut in Euchre.legalMoves(this, it) }

    /** The hand the fourth seat dealt is over, so the first is to deal. */
    private val overForStealing get() = marched(a, before = dealt(rules = withStealing))

    @Test
    fun anyoneMayDealTheNextHandAndTheFirstToDoesWhereADealMayBeStolen() {
        val over = overForStealing
        assertEquals(List(4) { listOf(deal) }, seats(4).map { Euchre.legalMoves(over, it) })
        assertNotNull("seats race to deal", Euchre.prompt(over, b, deal))

        val stolen = Euchre.play(over, b, deal)
        assertEquals(b, stolen.dealer)
        assertEquals(Notice("deals", b), Euchre.notice(stolen, a))
        assertEquals(List(4) { 0 }, seats(4).map { stolen.held(it).size })

        val packets = generateSequence(stolen) { Euchre.onward(it) }.map { state -> seats(4).map { state.held(it).size } }.toList()
        assertEquals(listOf(listOf(0, 0, 3, 0), listOf(0, 0, 3, 2), listOf(3, 0, 3, 2), listOf(3, 2, 3, 2)), packets.subList(1, 5))
        assertEquals(List(4) { 5 }, packets.last())

        val out = Euchre.settled(stolen)
        assertEquals(1, out.tricks.table[Tricks.turnedUp].size)
        out.saying(c, "Pass").assertSays(d, "Order up", "Pass")
    }

    @Test
    fun theDealersOpponentsMayCallOutADealOutOfTurnUntilTheFirstSeatSpeaks() {
        val stolen = Euchre.play(overForStealing, b, deal)
        assertEquals("while it goes out", listOf(a, c), stolen.callers())
        assertEquals(setOf(c), Euchre.waitingOn(Euchre.settled(stolen), setOf(a, c)))
        assertEquals(listOf(a, c), Euchre.settled(stolen).callers())
        assertEquals(emptyList<Seat>(), Euchre.settled(stolen).saying(c, "Pass").callers())

        val caught = Euchre.making(stolen, a, callOut)
        assertEquals(a, caught.dealer)
        assertEquals(List(4) { 5 }, seats(4).map { caught.held(it).size })
        assertEquals(Notice("catches a deal out of turn", a), Euchre.notice(caught, c))

        // The call is there whether or not the deal was out of turn
        assertEquals(listOf(b, d), caught.callers())
        val stands = Euchre.making(caught, d, callOut)
        assertEquals(a, stands.dealer)
        assertEquals(Notice("calls it out, but the deal was in turn", d), Euchre.notice(stands, b))
        assertEquals(emptyList<Seat>(), stands.callers())
        stands.assertSays(b, "Order up", "Pass")
    }

    @Test
    fun aStolenDealThatStandsPassesTheDealOnFromTheThief() {
        val stood = Euchre.making(overForStealing, b, deal).saying(c, "Pass")
        assertEquals(b, stood.dealer)

        val next = Euchre.making(stood.copy(calledOff = true), a, deal)
        assertEquals("the seat after the thief", c, next.due)
    }
}
