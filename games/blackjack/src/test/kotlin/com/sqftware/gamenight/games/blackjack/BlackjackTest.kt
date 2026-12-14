package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.games.blackjack.Blackjack.bet
import com.sqftware.gamenight.games.blackjack.Blackjack.decline
import com.sqftware.gamenight.games.blackjack.Blackjack.double
import com.sqftware.gamenight.games.blackjack.Blackjack.hit
import com.sqftware.gamenight.games.blackjack.Blackjack.insure
import com.sqftware.gamenight.games.blackjack.Blackjack.split
import com.sqftware.gamenight.games.blackjack.Blackjack.stand
import com.sqftware.gamenight.games.blackjack.Blackjack.surrender
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlackjackContractTest : CardGameContract<BlackjackState>(Blackjack) {
    override fun pack(players: Int, rules: Rules) = pack(rules[Blackjack.decksOption])

    @Test
    fun chipsAreNeverOwedAndOnlySeatsThatHaveBetAreDealtCards() = everyMatch { match, told ->
        val state = match.state

        assertTrue(told, state.chips.values.all { it >= 0 })
        assertTrue(told, match.seats.all { Blackjack.hand(it) in state.bets || state.table[Blackjack.hand(it)].isEmpty() })
    }

    @Test
    fun theChipsOnTheTableAreWhatEachSeatHasStakedAndThenWhatItGetsBack() = everyMatch { match, told ->
        val state = match.state

        for (seat in match.seats) {
            val staked = state.bets.filterKeys { it.seat == seat }.values.sum() + (state.insurance[seat] ?: 0)
            val lying = Blackjack.stakes(state).filterKeys { it.seat == seat }.values.sumOf { it.sum() }

            assertEquals("$told, $seat", staked + (state.won?.get(seat) ?: 0), lying)
        }
    }
}

/** Cards are written in the order they are dealt: two around the seats, the dealer's two with the hidden one last, then those drawn. */
class BlackjackTest {
    private val a = Seat(0)
    private val b = Seat(1)

    private fun game(cards: String, rules: Rules = Rules.DEFAULT) = Blackjack.laidOut(players = 2, cards(cards).reversed(), rules)

    /** A hand both seats have bet 10 on. */
    private fun hand(cards: String, rules: Rules = Rules.DEFAULT) = game(cards, rules).saying(a, bet(10)).saying(b, bet(10))

    private fun BlackjackState.saying(seat: Seat, vararg words: Move) = words.fold(this) { state, word ->
        assertTrue("$seat may not $word", word in offered(seat))

        generateSequence(Blackjack.play(state, seat, word), Blackjack::onward).last()
    }

    private fun BlackjackState.offered(seat: Seat) = Blackjack.legalMoves(this, seat)

    private fun BlackjackState.facts(seat: Seat) = Blackjack.facts(this, a).filter { it.seats == setOf(seat) }.map { it.label to it.value }

    @Test
    fun everySeatBetsAtOnceAndTheCardsAreDealtOnceAllHave() {
        val dealt = game("2C 3C 4C 5C 6C 7C")
        val oneBet = dealt.saying(b, bet(20))

        assertEquals(listOf(bet(10), bet(20)), dealt.offered(a))
        assertEquals(Notice("Place your bets"), Blackjack.notice(oneBet, a))
        assertEquals(emptyList<Move>(), oneBet.offered(b))
        assertEquals(listOf("Chips" to "80", "Bet" to "20"), oneBet.facts(b))

        val table = oneBet.saying(a, bet(10)).table

        assertEquals(cards("2C 4C"), table[Blackjack.hand(a)])
        assertEquals(cards("3C 5C"), table[Blackjack.hand(b)])
        assertEquals(cards("6C"), table[Blackjack.upcards])
        assertEquals(cards("7C"), table[Blackjack.hole])
    }

    @Test
    fun aSeatBetsOnlyWhatItCanAffordOrTheLittleItHasLeft() {
        fun offered(chips: Int) = game("").copy(chips = mapOf(a to chips, b to 100)).offered(a)

        assertEquals(listOf(bet(10)), offered(chips = 19))
        assertEquals(listOf(bet(10), bet(20)), offered(chips = 100))
        assertEquals(listOf(bet(3)), offered(chips = 3))
        assertEquals(emptyList<Move>(), offered(chips = 0))
    }

    @Test
    fun theDealersHiddenCardIsSeenAndCountedOnlyAtTheShowdown() {
        val playing = hand("10C 9C 10D 9D KS 8H")
        val shown = playing.saying(a, stand).saying(b, stand)

        fun BlackjackState.hole() = Blackjack.view(this, a).piles.single { it.id == Blackjack.hole }.pieces

        assertEquals(listOf(null), playing.hole())
        assertTrue(Fact("Dealer", "10") in Blackjack.facts(playing, a))
        assertEquals(cards("8H"), shown.hole())
        assertTrue(Fact("Dealer", "18") in Blackjack.facts(shown, a))
        assertEquals(Notice("The dealer has 18"), Blackjack.notice(shown, a))
    }

    @Test
    fun theDealerTurnsOverTheHiddenCardThenDrawsOneAtATime() {
        val stood = Blackjack.play(hand("10C 9C 10D 9D 2S 3H 4C 5C 6D").saying(a, stand), b, stand)
        val steps = generateSequence(stood, Blackjack::onward).toList()

        fun BlackjackState.dealt() = Blackjack.view(this, a).piles.filter { it.label == "Dealer" }.sumOf { pile -> pile.pieces.count { it != null } }

        assertEquals(listOf(1, 2, 3, 4, 5), steps.map { it.dealt() })
        assertEquals(listOf(null, null, null, null), steps.dropLast(1).map { it.won })
        assertEquals(Notice("The dealer has 20"), Blackjack.notice(steps.last(), a))
    }

    @Test
    fun seatsPlayInTurnAndDoubleOnlyBeforeTheyTakeACard() {
        val playing = hand("2C 9C 3D 8D KS 8H 4S")

        assertEquals(listOf(double, stand, hit), playing.offered(a))
        assertEquals(emptyList<Move>(), playing.offered(b))

        val hitOnce = playing.saying(a, hit)

        assertEquals(listOf(stand, hit), hitOnce.offered(a))
        assertEquals(listOf("Chips" to "90", "Bet" to "10", "Total" to "9"), hitOnce.facts(a))
        assertEquals(listOf(double, stand, hit), hitOnce.saying(a, stand).offered(b))
    }

    @Test
    fun aSeatThatCannotCoverItsBetAgainMayNotDouble() {
        val dealt = hand("2C 9C 3D 9D KS 8H")

        assertEquals(listOf(stand, hit), dealt.copy(chips = mapOf(a to 9, b to 90)).offered(a))
    }

    @Test
    fun aDoubleTakesOneCardForTwiceTheBet() {
        val over = hand("5C 9C 6D 9D KS 8H 10S").saying(a, double).saying(b, stand)

        assertEquals(mapOf(a to 20, b to 0), over.won)
        assertEquals(mapOf(a to 120, b to 100), over.chips)
        assertEquals(listOf("Chips" to "120", "Won" to "20", "Total" to "21"), over.facts(a))
        assertEquals(listOf("Chips" to "100", "Even" to "", "Total" to "18"), over.facts(b))
    }

    private fun BlackjackState.chipsOn(seat: Seat) = Blackjack.view(this, a).piles.single { it.id == Blackjack.hand(seat) }.chips

    @Test
    fun aBetLiesOnItsHandInChipsFromBeforeTheDealUntilTheNextHand() {
        val bet = game("5C 9C 6D 9D KS 9H 10S").saying(b, bet(20))

        assertEquals(listOf(emptyList(), listOf(5, 5, 5, 5)), listOf(a, b).map { bet.chipsOn(it) })

        val doubled = bet.saying(a, bet(10)).saying(a, double)

        assertEquals(listOf(listOf(5, 5, 5, 5), listOf(5, 5, 5, 5)), listOf(a, b).map { doubled.chipsOn(it) })

        val over = doubled.saying(b, stand)

        assertEquals("a won 20 with its 20, and b lost its 20", listOf(listOf(25, 5, 5, 5), emptyList()), listOf(a, b).map { over.chipsOn(it) })
        assertEquals(emptyList<Int>(), over.saying(a, nextHand).chipsOn(a))
    }

    @Test
    fun aSeatThatGoesOverLosesAtOnceEvenIfTheDealerGoesOverToo() {
        val bust = hand("10C 9C 6D 8D KS 6H JS QS").saying(a, hit)

        assertEquals(listOf(double, stand, hit), bust.offered(b))

        val over = bust.saying(b, stand)

        assertEquals(mapOf(a to -10, b to 10), over.won)
        assertEquals(listOf("Chips" to "90", "Lost" to "10", "Bust" to "26"), over.facts(a))
        assertEquals(Notice("The dealer has 26 (bust)"), Blackjack.notice(over, a))
    }

    @Test
    fun aSeatThatReachesTwentyOneHasNothingMoreToSay() {
        assertEquals(listOf(Blackjack.hand(b)), hand("10C 9C 6D 9D KS 8H 5S").saying(a, hit).toPlay)
    }

    @Test
    fun theDealerDrawsToSeventeenAndStandsOnASoftOne() {
        val drew = hand("10C 9C 8D 9D 2S 3H 4H 5D 3S KD").saying(a, stand).saying(b, stand)
        val soft = hand("10C 9C 8D 9D 6S AH KD").saying(a, stand).saying(b, stand)

        assertEquals(cards("2S 4H 5D 3S"), drew.table[Blackjack.upcards])
        assertEquals(cards("6S"), soft.table[Blackjack.upcards])
        assertEquals(mapOf(a to 10, b to 10), soft.won)
    }

    @Test
    fun theDealerDrawsNothingWhenEverySeatHasGoneOver() {
        val over = hand("10C 10D 6C 6D 2S 3H KS KD").saying(a, hit).saying(b, hit)

        assertEquals(cards("2S"), over.table[Blackjack.upcards])
        assertEquals(mapOf(a to -10, b to -10), over.won)
    }

    @Test
    fun aBlackjackPaysThreeToTwoAndBeatsAnotherTwentyOne() {
        val over = hand("AC 7C KC 7D 10S 6H 7S 5H").saying(b, hit)

        assertEquals(mapOf(a to 15, b to 0), over.won)
        assertEquals(listOf("Chips" to "115", "Won" to "15", "Blackjack" to ""), over.facts(a))
    }

    @Test
    fun theDealersBlackjackEndsTheHandAndOnlyABlackjackTiesIt() {
        val over = hand("AC 7C KC 7D AS KH")

        assertEquals(mapOf(a to 0, b to -10), over.won)
        assertEquals(Notice("The dealer has blackjack"), Blackjack.notice(over, a))
    }

    @Test
    fun acesCountAsElevenUntilThatGoesOver() {
        val two = hand("AC 9C AD 9D KS 8H 9H")

        assertTrue("Total" to "12" in two.facts(a))
        assertTrue("Total" to "21" in two.saying(a, hit).facts(a))
    }

    @Test
    fun theHandLiesOnTheTableUntilThoseWhoPlayedItCallForTheNext() {
        val over = hand("10C 9C 8D 9D KS 7H").saying(a, stand).saying(b, stand)

        assertEquals(listOf(nextHand), over.offered(b))
        assertEquals("with its last chips lost", listOf(nextHand), over.copy(chips = mapOf(a to 0, b to 110)).offered(a))
        assertEquals("out since before", emptyList<Move>(), over.copy(bets = over.bets - Blackjack.hand(a)).offered(a))

        val next = over.saying(b, nextHand)

        assertEquals(6, next.table[Blackjack.deck].size)
        assertEquals(listOf(bet(10), bet(20)), next.offered(a))
        assertTrue(Fact("Hand", "2 of 10") in Blackjack.facts(next, a))
        assertEquals(listOf("Chips" to "110"), next.facts(a))
    }

    @Test
    fun aSeatOutOfChipsIsDealtNoMoreHands() {
        val playing = game("10C 8D KS 7H").copy(chips = mapOf(a to 0, b to 40)).saying(b, bet(10))

        assertEquals(cards("10C 8D"), playing.table[Blackjack.hand(b)])
        assertEquals(listOf(Blackjack.hand(b)), playing.toPlay)
    }

    @Test
    fun theGameIsOverAfterTheLastHandAndTheMostChipsWin() {
        val rules = Rules.DEFAULT.with(Blackjack.handsOption, 5)
        val last = hand("10C 9C 10D 9D KS 9H").copy(hand = 5, rules = rules)
        val over = last.saying(a, stand).saying(b, stand)

        assertNull(Blackjack.outcome(last))
        assertEquals(Outcome(listOf(setOf(a), setOf(b))), Blackjack.outcome(over))
        assertEquals(Notice("wins the game", a), Blackjack.notice(over, b))
    }

    @Test
    fun theGameIsOverOnceNobodyHasAChip() {
        val over = hand("10C 9C 6D 9D KS 9H").copy(chips = mapOf(a to 0, b to 0)).saying(a, stand).saying(b, stand)

        assertEquals(Outcome(listOf(seats(2).toSet())), Blackjack.outcome(over))
        assertEquals(Notice("It's a tie for first place"), Blackjack.notice(over, a))
    }

    private fun <T : Any> with(option: RuleOption<T>, choice: T) = Rules.DEFAULT.with(option, choice)

    @Test
    fun aPairIsSplitIntoTwoHandsEachWithABetAndACardOfItsOwn() {
        val playing = hand("8C 9C 8D 10D 6S KH 3H 10H KS QC")
        val apart = playing.saying(a, split)

        fun BlackjackState.shows(pile: PileId) = Blackjack.view(this, b).piles.any { it.id == pile }

        assertEquals(listOf(split, double, stand, hit), playing.offered(a))
        assertFalse(playing.shows(Blackjack.secondHand(a)))
        assertTrue(apart.shows(Blackjack.secondHand(a)))
        assertEquals(cards("8C 3H"), apart.table[Blackjack.hand(a)])
        assertEquals(cards("8D 10H"), apart.table[Blackjack.secondHand(a)])
        assertEquals(listOf("Chips" to "80", "Bet" to "20", "11 and 18" to ""), apart.facts(a))
        assertEquals(Notice("plays the first hand", a), Blackjack.notice(apart, b))

        val second = apart.saying(a, double)

        assertEquals(Notice("plays the second hand", a), Blackjack.notice(second, b))
        assertEquals(listOf(double, stand, hit), second.offered(a))

        val over = second.saying(a, stand).saying(b, stand)

        assertEquals(mapOf(a to 30, b to 10), over.won)
        assertEquals(mapOf(a to 130, b to 110), over.chips)
    }

    @Test
    fun splitAcesGetOneCardEachAndAreNoBlackjack() {
        val apart = hand("AC 9C AD 10D 6S KH KC 5H 4S").saying(a, split)

        assertEquals(listOf(Blackjack.hand(b)), apart.toPlay)
        assertTrue("21 and 16" to "" in apart.facts(a))
        assertEquals(mapOf(a to 0, b to -10), apart.saying(b, stand).won)
    }

    @Test
    fun onlyAPairThatItsSeatCanBetOnAgainIsSplitAndOnlyWhereThatIsAllowed() {
        val pair = "8C 9C 8D 10D 6S KH"

        assertFalse(split in hand(pair, with(Blackjack.splitOption, false)).offered(a))
        assertFalse(split in hand(pair).copy(chips = mapOf(a to 9, b to 90)).offered(a))
        assertFalse(split in hand("KC 9C QD 10D 6S KH").offered(a))
    }

    @Test
    fun insuranceAgainstAnAcePaysTwiceItsCostIfTheDealerHasABlackjackAndIsLostIfNot() {
        val rules = with(Blackjack.insuranceOption, true)

        fun BlackjackState.answered() = saying(b, decline).saying(a, insure)

        val asked = hand("10C 9C 8D 8H AS KH", rules)
        assertEquals(listOf(insure, decline), asked.offered(a))
        assertEquals(listOf("Chips" to "85", "Bet" to "10 + 5", "Total" to "18"), asked.saying(a, insure).facts(a))
        assertEquals(mapOf(a to 100, b to 90), asked.answered().chips)

        val played = hand("10C 9C 8D 8H AS 6H", rules).answered().saying(a, stand).saying(b, stand)
        assertEquals(mapOf(a to 5, b to 0), played.won)
        assertEquals(mapOf(a to 105, b to 100), played.chips)
    }

    @Test
    fun whatAHandWonIsToldWithItsInsuranceAndABlackjackThatWinsIsCheeredByAll() {
        fun BlackjackState.paid() = Blackjack.view(this, b).piles.single { it.id == Blackjack.hand(a) }.paid
        fun BlackjackState.cheers() = listOf(a, b).map { Blackjack.notice(this, it)?.sound }

        val won = hand("AC 9C KD 8H 7S KH").saying(b, stand)
        val insured = hand("AC 9C KD 8H AS 6H", with(Blackjack.insuranceOption, true)).saying(a, insure).saying(b, decline).saying(b, stand)
        val plain = hand("10C 9C 9D 8H 7S KH").saying(a, stand).saying(b, stand)

        assertEquals(listOf(15, 10, 10), listOf(won, insured, plain).map { it.paid() })
        assertEquals(listOf(Sound.CHEER, Sound.CHEER), won.cheers())
        assertEquals(listOf(null, null), plain.cheers())
    }

    @Test
    fun onlySeatsThatCanPayForInsuranceAreAskedAndOnlyIfAnAceShows() {
        val rules = with(Blackjack.insuranceOption, true)
        val poor = game("10C 9C 8D 8H AS 6H", rules).copy(chips = mapOf(a to 10, b to 100)).saying(a, bet(10)).saying(b, bet(10))

        assertEquals(setOf(b), poor.toInsure)
        assertEquals(emptySet<Seat>(), hand("10C 9C 8D 8H KS AH", rules).toInsure)
    }

    @Test
    fun aSeatSurrendersItsFirstTwoCardsForHalfItsBet() {
        val playing = hand("10C 9C 6D 8H KS 7H 2C", with(Blackjack.surrenderOption, true))
        val over = playing.saying(a, surrender).saying(b, stand)

        assertEquals(listOf(surrender, double, stand, hit), playing.offered(a))
        assertFalse(surrender in playing.saying(a, hit).offered(a))
        assertEquals(mapOf(a to -5, b to 0), over.won)
        assertEquals(listOf("Chips" to "95", "Lost" to "5", "Surrendered" to ""), over.facts(a))
    }

    @Test
    fun theDealerDrawsNothingWhenEverySeatHasSurrendered() {
        val over = hand("10C 9C 6D 8H 2S 3H", with(Blackjack.surrenderOption, true)).saying(a, surrender).saying(b, surrender)

        assertEquals(cards("2S"), over.table[Blackjack.upcards])
    }

    @Test
    fun whereOnlySomeTotalsAreDoubledNoOthersAre() {
        fun doubled(cards: String, least: Int) = double in hand("$cards 10D KS 7H", with(Blackjack.doubleOption, least)).offered(a)

        assertTrue(doubled("4C 9C 5D", least = 9))
        assertFalse(doubled("4C 9C 5D", least = 10))
        assertTrue(doubled("6C 9C 5D", least = 10))
        assertFalse(doubled("7C 9C 5D", least = 9))
    }

    @Test
    fun aBlackjackPaysAsMuchAsTheTableSays() {
        fun won(pays: Int) = hand("AC 7C KC 8D 10S 9H", with(Blackjack.blackjackPaysOption, pays)).saying(b, stand).won?.get(a)

        assertEquals(listOf(15, 12, 10), listOf(150, 120, 100).map(::won))
    }

    @Test
    fun theDealerHitsASoftSeventeenWhereThatIsTheRule() {
        val over = hand("10C 9C 8D 10D 6S AH 4D", with(Blackjack.softOption, true)).saying(a, stand).saying(b, stand)

        assertEquals(cards("6S 4D"), over.table[Blackjack.upcards])
        assertEquals(mapOf(a to -10, b to -10), over.won)
    }

    @Test
    fun theDealerWinsTiesWhereThatIsTheRuleButNotBetweenBlackjacks() {
        val rules = with(Blackjack.tiesOption, true)

        assertEquals(mapOf(a to -10, b to 10), hand("10C 10D 7D 8D KS 7H", rules).saying(a, stand).saying(b, stand).won)
        assertEquals(mapOf(a to 0, b to -10), hand("AC 7C KC 8D AS KH", rules).won)
    }

    @Test
    fun fiveCardsWinWhateverTheDealerHasWhereThatIsTheRule() {
        val five = hand("2C 10C 3D 9D KS 9H 2S 4H 5D", with(Blackjack.fiveCardsOption, true)).saying(a, hit, hit, hit)

        assertEquals(listOf(Blackjack.hand(b)), five.toPlay)
        assertEquals(mapOf(a to 10, b to 0), five.saying(b, stand).won)
    }

    @Test
    fun theTableSaysHowManyChipsASeatStartsWithAndMayBet() {
        val dealt = game("", with(Blackjack.limits.chipsOption, 1_000_000).with(Blackjack.limits.smallestBetOption, 1_000))

        assertEquals(listOf("Chips" to "1M"), dealt.facts(a))
        assertEquals(listOf("Bet 1K", "Bet 50K", "Bet 100K", "Bet 200K").map(Move::Say), dealt.offered(a))
    }

    @Test
    fun theCardsOfEachHandAreDiscardedForAllToSeeAndDrawnAgainOnceTheDeckRunsOut() {
        val next = hand("10C 9C 8D 9D KS 7H 2C 3C 4C 5C 6C 7C").saying(a, stand).saying(b, stand).saying(a, nextHand)

        assertEquals(cards("10C 8D 9C 9D 7H KS").toSet(), Blackjack.view(next, b).piles.single { it.id == Blackjack.discard }.pieces.toSet())

        val dealt = next.saying(a, bet(10)).saying(b, bet(10))

        assertEquals(cards("2C 4C"), dealt.table[Blackjack.hand(a)])
        assertEquals(0, dealt.table[Blackjack.deck].size)

        val drawn = dealt.saying(a, hit)

        assertEquals(0, drawn.table[Blackjack.discard].size)
        assertEquals(5, drawn.table[Blackjack.deck].size)
    }

    @Test
    fun theDiscardsAreShuffledInBetweenHandsIfTooFewCardsAreLeftToDealOrThatIsTheRule() {
        fun assertShuffled(cards: String, rules: Rules = Rules.DEFAULT) {
            val swept = Blackjack.play(hand(cards, rules).saying(a, stand).saying(b, stand), a, nextHand)
            val shuffled = checkNotNull(Blackjack.onward(swept))

            assertEquals(6, swept.table[Blackjack.discard].size)
            assertEquals(Notice("The dealer shuffles"), Blackjack.notice(swept, a))
            assertEquals(cards(cards).toSet(), shuffled.table[Blackjack.deck].toSet())
            assertNull(Blackjack.onward(shuffled))
        }

        assertShuffled("10C 9C 8D 9D KS 7H 2C 3C 4C 5C 6C")
        assertShuffled("10C 9C 8D 9D KS 7H 2C 3C 4C 5C 6C 7C", with(Blackjack.shuffleOption, true))
    }

    @Test
    fun aPlayerAloneIsToldTheChipsTheyEndWith() {
        val last = Blackjack.laidOut(players = 1, cards("10C KS 9D 8H").reversed()).copy(hand = 10)

        assertEquals(Notice("You end with 110 chips"), Blackjack.notice(last.saying(a, bet(10)).saying(a, stand), a))
    }
}
