package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Faces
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
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.buyIn
import com.sqftware.gamenight.table.cashOut
import com.sqftware.gamenight.table.goingHome
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.mostlyStaying
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlackjackContractTest : CardGameContract<BlackjackState>(Blackjack) {
    override val seeds = 1L..2L

    override fun pack(players: Int, rules: Rules) = pack(rules[Blackjack.decksOption])

    // With more decks, few games last until a shuffle, and so many cards take long to check
    override fun alongside(option: RuleOption<*>) = if (option == Blackjack.decksOption) Rules.DEFAULT else Rules.DEFAULT.with(Blackjack.decksOption, 1)

    override fun choose(snapshot: Snapshot, random: Random) = snapshot.goingHome(random) ?: snapshot.mostlyStaying(random)

    override fun checks(playthrough: Playthrough<BlackjackState>): List<MatchCheck<BlackjackState>> =
        super.checks(playthrough) + ::chipsAreNeverOwedAndOnlySeatsThatHaveBetAreDealtCards + ::theChipsOnTheTableAreWhatEachSeatHasUp + noMoreThanOneCardIsDealtAtATimeAndNoneAsABetIsSettled()

    private fun chipsAreNeverOwedAndOnlySeatsThatHaveBetAreDealtCards(match: Match<BlackjackState>, told: String) {
        val state = match.state

        assertTrue(told, state.stakes.chips.values.all { it >= 0 })
        assertTrue(told, match.seats.all { it in state.brought || state.table[Blackjack.hand(it)].isEmpty() })
    }

    private fun theChipsOnTheTableAreWhatEachSeatHasUp(match: Match<BlackjackState>, told: String) {
        for (seat in match.seats) {
            val lying = Blackjack.stakes(match.state).filterKeys { it.seat == seat }.values.sumOf { it.sum() }

            assertEquals("$told, $seat", match.state.stakes.on(seat).values.sum(), lying)
        }
    }

    private fun noMoreThanOneCardIsDealtAtATimeAndNoneAsABetIsSettled(): MatchCheck<BlackjackState> {
        var before: BlackjackState? = null

        return { match, told ->
            val now = match.state

            before?.run {
                val dealt = table[Blackjack.deck].size - now.table[Blackjack.deck].size

                assertTrue(told, dealt <= if ((undecided - now.undecided).isEmpty()) 1 else 0)
            }
            before = now
        }
    }
}

/** Cards are written in the order they are dealt: one to each seat, the one the dealer shows, another to each seat and the hidden one, then those drawn. */
class BlackjackTest {
    private val a = Seat(0)
    private val b = Seat(1)

    private fun game(cards: String, rules: Rules = Rules.DEFAULT) = Blackjack.laidOut(players = 2, cards(cards).reversed(), rules)

    /** A hand both seats have bet 10 on. */
    private fun hand(cards: String, rules: Rules = Rules.DEFAULT) = game(cards, rules).saying(a, bet(10)).saying(b, bet(10))

    private fun <T : Any> with(option: RuleOption<T>, choice: T) = Rules.DEFAULT.with(option, choice)

    /** Each state that [word] leads to, the rest of them by themselves. */
    private fun BlackjackState.after(seat: Seat, word: Move) = generateSequence(Blackjack.play(this, seat, word), Blackjack::onward).toList()

    private fun BlackjackState.saying(seat: Seat, vararg words: Move) = words.fold(this) { state, word -> Blackjack.making(state, seat, word) }

    private fun BlackjackState.having(vararg chips: Pair<Seat, Int>) = copy(stakes = stakes.copy(chips = mapOf(*chips)))

    private fun BlackjackState.offered(seat: Seat) = Blackjack.legalMoves(this, seat)

    private fun BlackjackState.facts(seat: Seat) = Blackjack.facts(this, a).filter { it.seats == setOf(seat) }.map { it.label to it.value }

    private fun BlackjackState.said() = Blackjack.notice(this, a)?.text

    private fun BlackjackState.shown(seat: Seat) = Blackjack.view(this, b).piles.single { it.id == Blackjack.hand(seat) }

    private fun BlackjackState.handsOf(seat: Seat) = (1..4).map { table[Blackjack.hand(seat, it)] }.filter { it.isNotEmpty() }

    private val BlackjackState.isHoleUp get() = table.faces(Blackjack.hole) == Faces.UP

    private val BlackjackState.worth get() = seats(2).associateWith(stakes::worth)

    /** What each seat that bet is ahead by, or behind. */
    private val BlackjackState.won get() = brought.mapValues { (seat, had) -> stakes.worth(seat) - had }

    @Test
    fun everySeatBetsAtOnceAndTheCardsAreDealtOneByOneAroundTheTableOnceAllHave() {
        val start = game("2C 3C 6C 4C 5C 7C")
        val oneBet = start.saying(b, bet(20))

        assertEquals(listOf(bet(10), bet(20), cashOut), start.offered(a))
        assertEquals("Place your bets", oneBet.said())
        assertEquals(emptyList<Move>(), oneBet.offered(b))
        assertEquals(listOf("Chips" to "80", "Bet" to "20"), oneBet.facts(b))

        val steps = oneBet.after(a, bet(10))
        val came = steps.zipWithNext { before, after -> after.table.ids.single { after.table[it].size > before.table[it].size } }
        val around = listOf(a, b).map { Blackjack.hand(it) }

        assertEquals(around + Blackjack.upcards + around + Blackjack.hole, came)
        assertEquals(listOf(cards("2C 4C"), cards("3C 5C"), cards("6C"), cards("7C")), (around + Blackjack.upcards + Blackjack.hole).map { steps.last().table[it] })
    }

    @Test
    fun aSeatBetsOnlyWhatItCanAffordOrTheLittleItHasLeft() {
        fun offered(chips: Int) = game("").having(a to chips, b to 100).offered(a)

        assertEquals(listOf(bet(10), cashOut), offered(chips = 19))
        assertEquals(listOf(bet(10), bet(20), cashOut), offered(chips = 100))
        assertEquals(listOf(bet(3), cashOut), offered(chips = 3))
        assertEquals(emptyList<Move>(), offered(chips = 0))
    }

    @Test
    fun theDealersHiddenCardIsSeenAndCountedOnlyAtTheShowdown() {
        val playing = hand("10C 9C KS 10D 9D 8H")
        val shown = playing.saying(a, stand).saying(b, stand)

        fun BlackjackState.hole() = Blackjack.view(this, a).piles.single { it.id == Blackjack.hole }.pieces

        assertEquals(listOf(null), playing.hole())
        assertTrue(Fact("Dealer", "10") in Blackjack.facts(playing, a))
        assertEquals(cards("8H"), shown.hole())
        assertTrue(Fact("Dealer", "18") in Blackjack.facts(shown, a))
        assertEquals("The dealer has 18", shown.said())
    }

    @Test
    fun theDealerTurnsOverTheHiddenCardThenDrawsOneAtATimeAndSettlesOnlyOnceThatIsSeen() {
        val steps = hand("10C 9C 2S 10D 9D 3H 4C 5C 6D").saying(a, stand).after(b, stand)

        assertEquals(listOf(false, true, true, true, true, true), steps.map { it.isHoleUp })
        assertEquals(listOf(1, 1, 2, 3, 4, 4), steps.map { it.table[Blackjack.upcards].size })
        assertEquals(List(5) { mapOf(a to 0, b to 0) } + mapOf(a to 0, b to -10), steps.map { it.won })
        assertEquals(List(4) { "The dealer plays" } + List(2) { "The dealer has 20" }, steps.map { it.said() })
    }

    @Test
    fun seatsPlayInTurnAndDoubleOnlyBeforeTheyTakeACard() {
        val playing = hand("2C 9C KS 3D 8D 8H 4S")

        assertEquals(listOf(double, stand, hit), playing.offered(a))
        assertEquals(emptyList<Move>(), playing.offered(b))

        val hitOnce = playing.saying(a, hit)

        assertEquals(listOf(stand, hit), hitOnce.offered(a))
        assertEquals(listOf("Chips" to "90", "Bet" to "10", "Total" to "9"), hitOnce.facts(a))
        assertEquals(listOf(double, stand, hit), hitOnce.saying(a, stand).offered(b))
    }

    @Test
    fun aSeatThatCannotCoverItsBetAgainMayNotDouble() {
        val dealt = hand("2C 9C KS 3D 9D 8H")

        assertEquals(listOf(stand, hit), dealt.having(a to 9, b to 90).offered(a))
    }

    @Test
    fun aDoubleTakesOneCardForTwiceTheBet() {
        val over = hand("5C 9C KS 6D 9D 8H 5S").saying(a, double).saying(b, stand)

        assertEquals(mapOf(a to -20, b to 0), over.won)
        assertEquals(listOf("Chips" to "80", "Lost" to "20", "Total" to "16"), over.facts(a))
        assertEquals(listOf("Chips" to "100", "Even" to "", "Total" to "18"), over.facts(b))
    }

    @Test
    fun aBetLiesOnItsHandInChipsFromBeforeTheDealUntilTheNextHand() {
        val bet = game("5C 9C KS 6D 9D 9H 10S").saying(b, bet(20))

        fun BlackjackState.chips() = listOf(a, b).map { shown(it).chips }

        assertEquals(listOf(emptyList(), listOf(5, 5, 5, 5)), bet.chips())

        val doubled = bet.saying(a, bet(10)).saying(a, double)

        assertEquals(listOf(listOf(5, 5, 5, 5), listOf(5, 5, 5, 5)), doubled.chips())

        val over = doubled.saying(b, stand)

        assertEquals("a won 20 with its 20, and b lost its 20", listOf(listOf(25, 5, 5, 5), emptyList()), over.chips())
        assertEquals(emptyList<Int>(), over.saying(a, nextHand).shown(a).chips)
    }

    @Test
    fun aSeatThatGoesOverLosesItsBetAtOnceButNotBeforeItsCardIsSeen() {
        val (over, lost) = hand("10C 9C KS 6D 8D 6H JS QS").after(a, hit)

        assertEquals(listOf("Chips" to "90", "Bet" to "10", "Bust" to "26"), over.facts(a))
        assertEquals(listOf("Chips" to "90", "Lost" to "10", "Bust" to "26"), lost.facts(a))
        assertEquals(emptyList<Int>(), lost.shown(a).chips)
        assertEquals(listOf(double, stand, hit), lost.offered(b))

        val end = lost.saying(b, stand)

        assertEquals("even if the dealer goes over too", mapOf(a to -10, b to 10), end.won)
        assertEquals("The dealer has 26 (bust)", end.said())
    }

    @Test
    fun aSeatThatReachesTwentyOneHasNothingMoreToSay() {
        assertEquals(listOf(Blackjack.hand(b)), hand("10C 9C KS 6D 9D 8H 5S").saying(a, hit).toPlay)
    }

    @Test
    fun theDealerDrawsToSeventeenAndStandsOnASoftOne() {
        val drew = hand("10C 9C 2S 8D 9D 3H 4H 5D 3S KD").saying(a, stand).saying(b, stand)
        val soft = hand("10C 9C 6S 8D 9D AH KD").saying(a, stand).saying(b, stand)

        assertEquals(cards("2S 4H 5D 3S"), drew.table[Blackjack.upcards])
        assertEquals(cards("6S"), soft.table[Blackjack.upcards])
        assertEquals(mapOf(a to 10, b to 10), soft.won)
    }

    @Test
    fun theDealerDrawsNothingWhenEverySeatHasGoneOverOrSurrendered() {
        val over = hand("10C 10D 2S 6C 6D 3H KS", with(Blackjack.surrenderOption, true)).saying(a, hit).saying(b, surrender)

        assertEquals(cards("2S"), over.table[Blackjack.upcards])
        assertEquals(mapOf(a to -10, b to -5), over.won)
    }

    @Test
    fun aBlackjackPaysThreeToTwoBeforeAnyonePlaysAndIsCheeredByAll() {
        val paid = hand("AC 6C 9S KC 8D 6H 7S 6C")
        val cheer = Notice("Blackjack pays 3:2", sound = Sound.CHEER)

        assertEquals(listOf("Chips" to "115", "Won" to "15", "Blackjack" to ""), paid.facts(a))
        assertEquals(15, paid.shown(a).paid)
        assertEquals(listOf(cheer, cheer), listOf(a, b).map { Blackjack.notice(paid, it) })
        assertEquals(listOf(double, stand, hit), paid.offered(b))
        assertEquals("the dealer's 21 comes too late for it", mapOf(a to 15, b to 0), paid.saying(b, hit).won)
    }

    @Test
    fun theDealerChecksForABlackjackBeforeAnyonePlaysWhereThereMayBeOne() {
        fun dealt(cards: String) = game(cards).saying(a, bet(10)).after(b, bet(10)).dropWhile { it.stage == Stage.DEALING }

        assertEquals(listOf(Stage.PLAYING), dealt("10C 7C 9S 8D 7D KH").map { it.stage })
        assertEquals(listOf("The dealer checks for a blackjack", "The dealer has no blackjack"), dealt("10C 7C KS 8D 7D 9H").map { it.said() })

        val over = dealt("AC 7C KS KC 7D AH")

        assertEquals(listOf("The dealer checks for a blackjack", "The dealer has blackjack", "The dealer has blackjack"), over.map { it.said() })
        assertEquals(listOf(false, true, true), over.map { it.isHoleUp })
        assertEquals("only another blackjack ties it", listOf(0, 0, -10), over.map { it.won[b] })
        assertEquals(0, over.last().won[a])
    }

    @Test
    fun acesCountAsElevenUntilThatGoesOver() {
        val two = hand("AC 9C KS AD 9D 8H 9H")

        assertTrue("Total" to "12" in two.facts(a))
        assertTrue("Total" to "21" in two.saying(a, hit).facts(a))
    }

    @Test
    fun theHandLiesOnTheTableUntilThoseWhoPlayedItCallForTheNext() {
        val over = hand("10C 9C KS 8D 9D 7H").saying(a, stand).saying(b, stand)

        assertEquals(listOf(nextHand), over.offered(b))

        val next = over.saying(b, nextHand)

        assertEquals(6, next.table[Blackjack.deck].size)
        assertEquals(listOf(bet(10), bet(20), cashOut), next.offered(a))
        assertTrue(Fact("Hand", "2") in Blackjack.facts(next, a))
        assertEquals(listOf("Chips" to "110"), next.facts(a))
    }

    @Test
    fun aSeatThatLostItsLastChipsStillSeesTheHandOut() {
        val over = hand("10C 9C KS 6D 9D 7H").having(a to 0, b to 90).saying(a, stand).saying(b, stand)

        assertNull(Blackjack.outcome(over))
        assertEquals(listOf(nextHand), over.offered(a))
        assertEquals(emptyList<Move>(), over.saying(b, nextHand).offered(a))
    }

    @Test
    fun aSeatOutOfChipsIsDealtNoMoreHands() {
        val playing = game("10C KS 8D 7H").having(a to 0, b to 40).saying(b, bet(10))

        assertEquals(cards("10C 8D"), playing.table[Blackjack.hand(b)])
        assertEquals(listOf(Blackjack.hand(b)), playing.toPlay)
    }

    @Test
    fun theGameIsOverOnceAllHaveCashedOutAndTheMostChipsWin() {
        val left = hand("10C 9C KS 10D 9D 9H").saying(a, stand).saying(b, stand).saying(a, nextHand, cashOut)

        assertNull(Blackjack.outcome(left))
        assertEquals(listOf(buyIn), left.offered(a))
        assertEquals(listOf("Chips" to "110", "Cashed out" to ""), left.facts(a))
        assertEquals(listOf(bet(10), bet(20), cashOut), left.saying(a, buyIn).offered(a))

        val over = left.saying(b, cashOut)

        assertEquals(Outcome(listOf(setOf(a), setOf(b))), Blackjack.outcome(over))
        assertEquals(Notice("wins the game", a), Blackjack.notice(over, b))
    }

    @Test
    fun oneWhoBuysBackInNeedNotWaitForThoseWhoHaveLostAllTheyHad() {
        val over = game("10C KS 6D 9D").having(a to 10, b to 100).saying(b, cashOut).saying(a, bet(10)).saying(b, buyIn).saying(a, stand)

        assertEquals(mapOf(a to 0, b to 100), over.worth)
        assertEquals(listOf(nextHand), over.offered(b))
    }

    @Test
    fun theRestAreDealtOnceTheLastWhoHasNotBetCashesOut() {
        val dealt = game("10C KS 8D 7H").saying(b, bet(10)).saying(a, cashOut)

        assertEquals(cards("10C 8D"), dealt.table[Blackjack.hand(b)])
        assertEquals(listOf(buyIn), dealt.offered(a))
        assertEquals("though a may buy back in", setOf(b), Blackjack.waitingOn(dealt, able = setOf(a, b)))
    }

    @Test
    fun theGameIsOverOnceNobodyHasAChip() {
        val over = hand("10C 9C KS 6D 9D 9H").having(a to 0, b to 0).saying(a, stand).saying(b, stand)

        assertEquals(Outcome(listOf(seats(2).toSet())), Blackjack.outcome(over))
        assertEquals("It's a tie for first place", over.said())
    }

    @Test
    fun aPairIsSplitIntoTwoHandsAndTheSecondGetsItsCardOnlyOnceTheFirstIsPlayed() {
        val playing = hand("8C 9C 6S 8D 10D KH 3H KS 10H QC")
        val (pulledApart, apart) = playing.after(a, split)

        fun BlackjackState.shows(pile: PileId) = Blackjack.view(this, b).piles.any { it.id == pile }

        assertEquals(listOf(split, double, stand, hit), playing.offered(a))
        assertFalse(playing.shows(Blackjack.hand(a, 2)))
        assertTrue(pulledApart.shows(Blackjack.hand(a, 2)))
        assertEquals(listOf(cards("8C"), cards("8D")), pulledApart.handsOf(a))
        assertEquals(listOf(cards("8C 3H"), cards("8D")), apart.handsOf(a))
        assertEquals(listOf("Chips" to "80", "Bet" to "20", "11, 8" to ""), apart.facts(a))
        assertEquals(Notice("plays hand 1 of 2", a), Blackjack.notice(apart, b))

        val second = apart.saying(a, double)

        assertEquals(listOf(cards("8C 3H KS"), cards("8D 10H")), second.handsOf(a))
        assertEquals(Notice("plays hand 2 of 2", a), Blackjack.notice(second, b))
        assertEquals(listOf(double, stand, hit), second.offered(a))

        val over = second.saying(a, stand).saying(b, stand)

        assertEquals(mapOf(a to 30, b to 10), over.won)
    }

    @Test
    fun aPairIsSplitAgainUpToFourHandsWhichArePlayedAsTheyLie() {
        val three = hand("8C 9C 6S 8D 10D KH 8H 2C 8S 3C 4C 8C").saying(a, split, split)

        assertEquals(listOf(cards("8C 2C"), cards("8D"), cards("8H")), three.handsOf(a))

        val four = three.saying(a, stand, split)

        assertEquals(listOf(cards("8C 2C"), cards("8D 3C"), cards("8H"), cards("8S")), four.handsOf(a))

        val last = four.saying(a, stand, stand)

        assertEquals(cards("8S 8C"), last.handsOf(a).last())
        assertEquals("four are the most", listOf(double, stand, hit), last.offered(a))
        assertEquals(listOf(double, stand, hit), last.saying(a, stand).offered(b))
    }

    @Test
    fun splitAcesGetOneCardEachAndAreNoBlackjack() {
        val apart = hand("AC 9C 6S AD 10D KH KC 5H 4S").saying(a, split)

        assertEquals(listOf(Blackjack.hand(b)), apart.toPlay)
        assertTrue("21, 16" to "" in apart.facts(a))
        assertEquals(mapOf(a to 0, b to -10), apart.saying(b, stand).won)
    }

    @Test
    fun onlyTwoCardsThatCountTheSameAndThatTheirSeatCanBetOnAgainAreSplitAndOnlyWhereThatIsAllowed() {
        val pair = "8C 9C 6S 8D 10D KH"

        assertTrue(split in hand("KC 9C 6S QD 10D KH").offered(a))
        assertFalse(split in hand("KC 9C 6S 9D 10D KH").offered(a))
        assertFalse(split in hand(pair, with(Blackjack.splitOption, false)).offered(a))
        assertFalse(split in hand(pair).having(a to 9, b to 90).offered(a))
    }

    @Test
    fun insuranceIsPaidOnlyOnceTheDealersBlackjackHasBeenTurnedOver() {
        val asked = hand("10C 9C AS 8D 8H KH")

        assertEquals(listOf(insure, decline), asked.offered(a))
        assertEquals(listOf("Chips" to "85", "Bet" to "10 + 5", "Total" to "18"), asked.saying(a, insure).facts(a))

        val steps = asked.saying(a, insure).after(b, decline)

        assertEquals(listOf("The dealer checks for a blackjack", "The dealer has blackjack", "Insurance pays 2:1", "The dealer has blackjack"), steps.map { it.said() })
        assertEquals(listOf(false, true, true, true), steps.map { it.isHoleUp })
        assertEquals(listOf(0, 0, 10, 0), steps.map { it.shown(a).paid })
        assertEquals("the bet itself is lost after that", listOf(0, 0, 10, 0), steps.map { it.won[a] })
        assertEquals(mapOf(a to 100, b to 90), steps.last().worth)
    }

    @Test
    fun insuranceIsLostBeforeAnyonePlaysIfTheDealerHasNoBlackjack() {
        val played = hand("10C 9C AS 8D 8H 6H").saying(b, decline).saying(a, insure)

        assertEquals("No blackjack, so insurance loses", played.said())
        assertEquals(listOf("Chips" to "85", "Bet" to "10", "Total" to "18"), played.facts(a))
        assertEquals(mapOf(a to 5, b to 0), played.saying(a, stand).saying(b, stand).won)
    }

    @Test
    fun onlySeatsThatCanPayForInsuranceAreAskedAndOnlyIfAnAceShowsWhereItIsOffered() {
        val poor = game("10C 9C AS 8D 8H 6H").having(a to 10, b to 100).saying(a, bet(10)).saying(b, bet(10))

        assertEquals(setOf(b), poor.toInsure)
        assertEquals(emptySet<Seat>(), hand("10C 9C KS 8D 8H AH").toInsure)
        assertEquals(emptySet<Seat>(), hand("10C 9C AS 8D 8H 6H", with(Blackjack.insuranceOption, false)).toInsure)
    }

    @Test
    fun aSeatSurrendersItsFirstTwoCardsForHalfItsBetBackAtOnce() {
        val playing = hand("10C 9C KS 6D 8H 7H 2C", with(Blackjack.surrenderOption, true))
        val gaveUp = playing.saying(a, surrender)

        assertEquals(listOf(surrender, double, stand, hit), playing.offered(a))
        assertFalse(surrender in playing.saying(a, hit).offered(a))
        assertEquals(listOf("Chips" to "95", "Lost" to "5", "Surrendered" to ""), gaveUp.facts(a))
        assertEquals(mapOf(a to -5, b to 0), gaveUp.saying(b, stand).won)
    }

    @Test
    fun whereOnlySomeTotalsAreDoubledNoOthersAre() {
        fun doubled(first: String, least: Int) = double in hand("$first 9C KS 5D 10D 7H", with(Blackjack.doubleOption, least)).offered(a)

        assertTrue(doubled("4C", least = 9))
        assertFalse(doubled("4C", least = 10))
        assertTrue(doubled("6C", least = 10))
        assertFalse(doubled("7C", least = 9))
    }

    @Test
    fun aBlackjackPaysAsMuchAsTheTableSays() {
        fun won(pays: Int) = hand("AC 7C 10S KC 8D 9H", with(Blackjack.blackjackPaysOption, pays)).won[a]

        assertEquals(listOf(15, 12, 10), listOf(150, 120, 100).map(::won))
    }

    @Test
    fun theDealerHitsASoftSeventeenWhereThatIsTheRule() {
        val over = hand("10C 9C 6S 8D 10D AH 4D", with(Blackjack.softOption, true)).saying(a, stand).saying(b, stand)

        assertEquals(cards("6S 4D"), over.table[Blackjack.upcards])
        assertEquals(mapOf(a to -10, b to -10), over.won)
    }

    @Test
    fun theDealerWinsTiesWhereThatIsTheRuleButNotBetweenBlackjacks() {
        val rules = with(Blackjack.tiesOption, true)

        assertEquals(mapOf(a to -10, b to 10), hand("10C 10D KS 7D 8D 7H", rules).saying(a, stand).saying(b, stand).won)
        assertEquals(mapOf(a to 0, b to -10), hand("AC 7C KS KC 8D AH", rules).won)
    }

    @Test
    fun fiveCardsWinAtOnceWhateverTheDealerHasWhereThatIsTheRule() {
        val five = hand("2C 10C KS 3D 9D 9H 2S 4H 5D", with(Blackjack.fiveCardsOption, true)).saying(a, hit, hit, hit)

        assertEquals(listOf(Blackjack.hand(b)), five.toPlay)
        assertEquals(mapOf(a to 10, b to 0), five.won)
        assertEquals(mapOf(a to 10, b to 0), five.saying(b, stand).won)

        val one = hand("2C 10C KS 2D 9D 9H 2S 3S 4S 5S 8S", with(Blackjack.fiveCardsOption, true)).saying(a, split, hit, hit, hit)

        assertEquals("what it won is no bet", listOf("Chips" to "80", "Bet" to "10", "16, 10" to ""), one.facts(a))
    }

    @Test
    fun theTableSaysHowManyChipsASeatStartsWithAndMayBet() {
        val dealt = game("", with(Blackjack.limits.chipsOption, 1_000_000).with(Blackjack.limits.smallestBetOption, 1_000))

        assertEquals(listOf("Chips" to "1M"), dealt.facts(a))
        assertEquals(listOf("Bet 1K", "Bet 50K", "Bet 100K", "Bet 200K").map(Move::Say) + cashOut, dealt.offered(a))
    }

    @Test
    fun theDiscardsAreSeenByAllAndShuffledInAmidAHandOnlyIfTheDeckRunsOut() {
        val next = hand("10C 9C KS 8D 9D 7H" + " 2C".repeat(20)).saying(a, stand).saying(b, stand).saying(a, nextHand)

        assertEquals(cards("10C 8D 9C 9D 7H KS").toSet(), Blackjack.view(next, b).piles.single { it.id == Blackjack.discard }.pieces.toSet())

        val dealt = next.saying(a, bet(10)).saying(b, bet(10))
        val last = dealt.copy(table = dealt.table.moveTop(Blackjack.deck, dealt.table[Blackjack.deck].size - 1, Blackjack.discard))
        val (drawn, shuffled) = last.after(a, hit)

        assertEquals("The dealer shuffles", drawn.said())
        assertEquals(0, shuffled.table[Blackjack.discard].size)
        assertEquals(last.table[Blackjack.discard].size, shuffled.table[Blackjack.deck].size)
        assertEquals(last.offered(a) - double - split, shuffled.offered(a))
    }

    @Test
    fun theDiscardsAreShuffledInBetweenHandsOnceAsManyCardsAreDealtAsTheRulesSayOrTooFewAreLeft() {
        /** With so many of [cards] still [left] in the deck after a hand. */
        fun isShuffled(cards: Int, left: Int, penetration: Int): Boolean {
            val over = hand("10C 9C KS 8D 9D 7H" + " 2C".repeat(cards - 6), with(Blackjack.shuffleOption, penetration)).saying(a, stand).saying(b, stand)
            val swept = over.copy(table = over.table.moveTop(Blackjack.deck, cards - 6 - left, Blackjack.discard)).after(a, nextHand)

            assertEquals(if (swept.size > 1) "The dealer shuffles" else "Place your bets", swept.first().said())
            assertEquals(if (swept.size > 1) cards else left, swept.last().table[Blackjack.deck].size)

            return swept.size > 1
        }

        assertEquals(listOf(true, false), listOf(50, 51).map { isShuffled(cards = 100, left = it, penetration = 50) })
        assertEquals(listOf(true, false), listOf(15, 16).map { isShuffled(cards = 100, left = it, penetration = 85) })
        assertEquals("with too few for another hand", listOf(true, false), listOf(11, 12).map { isShuffled(cards = 40, left = it, penetration = 85) })
        assertTrue(isShuffled(cards = 100, left = 94, penetration = 0))
    }

    @Test
    fun aPlayerAloneIsToldTheChipsTheyEndWith() {
        val won = Blackjack.laidOut(players = 1, cards("10C KS 9D 8H").reversed()).saying(a, bet(10)).saying(a, stand, nextHand)

        assertEquals("You end with 110 chips", won.saying(a, cashOut).said())
    }
}
