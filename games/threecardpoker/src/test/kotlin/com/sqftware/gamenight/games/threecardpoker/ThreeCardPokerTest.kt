package com.sqftware.gamenight.games.threecardpoker

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker.deal
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker.dealer
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker.fold
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker.pileOf
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker.play
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker.queenHigh
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker.sitOut
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.dealtOut
import com.sqftware.gamenight.table.goingHome
import com.sqftware.gamenight.table.leaveToCiWhenQuick
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.lowStakes
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.mostlyStaying
import com.sqftware.gamenight.table.next
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.rack
import com.sqftware.gamenight.table.sameBets
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreeCardPokerContractTest : CardGameContract<ThreeCardPokerState>(ThreeCardPoker) {
    /** A seat's own cards lie on the felt, and the bets of the others on theirs. */
    override fun asOnTable(pile: PileView) = if (pile.id.seat == null) pile else pile.copy(layout = PileLayout.SPREAD, place = PilePlace.AtSeat, chips = emptyList())

    override fun choose(snapshot: Snapshot, random: Random): Move {
        snapshot.goingHome(random)?.let { return it }

        val move = snapshot.mostlyStaying(random)

        return deal.takeIf { it in snapshot.moves && random.nextBoolean() } ?: (move as? Move.Arrange)?.plays?.random(random) ?: move
    }

    override fun checks(playthrough: Playthrough<ThreeCardPokerState>) = super.checks(playthrough) + ::nobodyOwesTheHouseNorIsDealtInWithoutABet

    private fun nobodyOwesTheHouseNorIsDealtInWithoutABet(match: Match<ThreeCardPokerState>, told: String) {
        val stakes = match.state.stakes

        for (seat in match.seats) {
            assertTrue(told, stakes.chips.getValue(seat) >= 0)
            assertTrue(told, !match.state.isPlaying || stakes.on(seat).isNotEmpty() || match.state.table[ThreeCardPoker.cards(seat)].isEmpty())
        }
    }
}

class HandTest {
    private val all = standardDeck().choose(3).map { it.hand }

    /** As Wizard of Odds and the state regulators count them. */
    @Test
    fun ofAllHandsThereAreAsManyOfEachKindAsIsPublished() {
        val counted = mapOf(Kind.HIGH_CARD to 16_440, Kind.PAIR to 3_744, Kind.FLUSH to 1_096, Kind.STRAIGHT to 720, Kind.THREE_OF_A_KIND to 52, Kind.STRAIGHT_FLUSH to 48)

        assertEquals(22_100, all.size)
        assertEquals(counted, all.groupingBy { it.kind }.eachCount())
    }

    @Test
    fun aPairPlusKeepsTheHouseAsMuchAsIsPublished() {
        assertEquals("7.28% of what is bet", -0.0728, all.sumOf { if (it.kind == Kind.HIGH_CARD) -1 else it.kind.pays } / 22_100.0, 0.00005)
    }

    @Test
    fun theHigherCardsDecideBetweenTwoOfAKindAndAnAceIsLowOnlyInTheLowestStraight() {
        val ranked = listOf("2C 3H 5D", "JC 10H 8D", "QC 3H 2D", "QC 4H 2D", "AC KH JD", "2C 2H 3D", "2C 2H AD", "3C 3H 2D", "AC AH KD", "2C 3C 5C", "AC KC JC", "AC 2H 3D", "2C 3H 4D", "QC KH AD", "2C 2H 2D", "AC AH AD", "AC 2C 3C", "QC KC AC")

        assertEquals(ranked, ranked.shuffled(Random(1)).sortedBy { cards(it).hand })
        assertEquals("a pair of three goes by its rank before the odd card", 0, cards("9C 9H 4D").hand.compareTo(cards("9D 9S 4C").hand))
        assertEquals(0, cards("AC 9H 4D").hand.compareTo(cards("9D 4S AS").hand))
        assertFalse("kings and aces don't go on to a 2", cards("KC AH 2D").hand.kind == Kind.STRAIGHT)
        assertEquals(listOf(false, true), listOf("JC 10H 8D", "QC 3H 2D").map { cards(it).hand >= queenHigh })
    }

    @Test
    fun aHandIsCalledAsAPlayerSaysIt() {
        val called = listOf("QC 3H 2D" to "queen high", "10C 3H 2D" to "10 high", "8C 8H 2D" to "a pair of 8s", "2C 9C 8C" to "a flush", "8C 9H 10D" to "a straight", "6C 6H 6D" to "three 6s", "8C 9C 10C" to "a straight flush")

        assertEquals(called.map { it.second }, called.map { (hand) -> "${cards(hand).hand}" })
    }
}

/** Cards are written hand by hand: three of each seat with a bet, and three of the dealer. */
class ThreeCardPokerTest {
    private val low = ThreeCardPoker.limits.lowStakes
    private val ann = Seat(0)
    private val bea = Seat(1)

    private fun game(cards: String, players: Int = 1) = ThreeCardPoker.laidOut(players, cards(cards).dealtOut(3).flatten().reversed(), low)

    private fun ThreeCardPokerState.offered(seat: Seat = ann) = ThreeCardPoker.legalMoves(this, seat)

    private fun ThreeCardPokerState.goneOn() = generateSequence(this, ThreeCardPoker::onward).last()

    private fun ThreeCardPokerState.saying(word: Move, seat: Seat = ann): ThreeCardPokerState {
        assertTrue("$seat may not $word", word in offered(seat))

        return ThreeCardPoker.making(this, seat, word).goneOn()
    }

    /** With a chip more on [bet]: the second smallest, of 5. */
    private fun ThreeCardPokerState.betting(bet: Bet = Bet.ANTE, seat: Seat = ann, chip: Int = 1) = ThreeCardPoker.making(this, seat, Move.Play(rack, listOf(chip), pileOf(bet, seat), most = 1))

    private fun ThreeCardPokerState.having(chips: Int) = copy(stakes = stakes.copy(chips = stakes.chips + (ann to chips)))

    private fun ThreeCardPokerState.gained(seat: Seat = ann) = stakes.gained(seat)

    private fun ThreeCardPokerState.view(seat: Seat = ann) = ThreeCardPoker.view(this, seat)

    private fun ThreeCardPokerState.told(seat: Seat = ann) = view(seat).notice?.text

    /** What 5 on the Ante, and 5 to play, come to with these cards against the dealer's. */
    private fun played(cards: String) = game(cards).betting().saying(deal).saying(play)

    private val nothing = "JS 9D 4C"
    private val queen = "QS 9D 4C"

    @Test
    fun theHigherHandWinsOnTheAnteAndOnPlayWhereTheDealerQualifies() {
        val won = played("KC 7H 2D $queen")
        assertEquals(10, won.gained())
        assertEquals("the Ante stays up and Play comes down", mapOf(Bet.ANTE to 5), won.stakes.on(ann))
        assertEquals("Your king high beats the dealer's queen high", won.told())

        val lost = played("QC 7H 2D $queen")
        assertEquals(-10, lost.gained())
        assertEquals(emptyMap<Bet, Int>(), lost.stakes.on(ann))
        assertEquals("The dealer's queen high beats yours", lost.told())

        val tied = played("QC 9H 4S $queen")
        assertEquals(0, tied.gained())
        assertEquals(mapOf(Bet.ANTE to 5), tied.stakes.on(ann))
        assertEquals("Your queen high ties the dealer's", tied.told())
    }

    @Test
    fun aDealerBelowQueenHighPaysTheAnteAloneWhateverItsPlayerHas() {
        for (cards in listOf("KC 7H 2D", "9C 7H 2D")) {
            val over = played("$cards $nothing")

            assertEquals(cards, 5, over.gained())
            assertEquals(mapOf(Bet.ANTE to 5), over.stakes.on(ann))
            assertEquals("The dealer's jack high doesn't qualify", over.told())
        }
    }

    @Test
    fun aBonusIsPaidOnTheAnteOfWhoeverPlaysAStraightOrBetterEvenIfItIsBeaten() {
        val hands = mapOf("4C 5H 6D" to 1, "7C 7H 7D" to 4, "4C 5C 6C" to 5, "2C 7C 9C" to 0, "AC AH 9D" to 0)

        for ((cards, bonus) in hands) assertEquals(cards, 10 + 5 * bonus, played("$cards $queen").gained())
        assertEquals("the dealer doesn't qualify", 5 + 5, played("4C 5H 6D $nothing").gained())
        assertEquals("beaten by a higher straight", 5 - 10, played("4C 5H 6D 5D 6S 7H").gained())
        assertEquals("beaten by a straight flush", 20 - 10, played("7C 7H 7D 5S 6S 7S").gained())
        assertEquals("folded", -5, game("4C 5H 6D $nothing").betting().saying(deal).saying(fold).gained())
        assertEquals("Your three 7s beat the dealer's queen high", played("7C 7H 7D $queen").told())
    }

    @Test
    fun eachIsToldWhatBecameOfEachBet() {
        fun ThreeCardPokerState.came(seat: Seat = ann) = view(seat).facts.filter { it.seats.isEmpty() }.joinToString { it.words }
        fun over(cards: String) = game(cards).betting().betting(Bet.PAIR_PLUS).saying(deal).saying(play).came()

        assertEquals("Pair Plus +150, Ante +5, Bonus +20, Play +5", over("7C 7H 7D $queen"))
        assertEquals("Pair Plus +30, Ante -5, Bonus +5, Play -5", over("4C 5H 6D 5D 6S 7H"))
        assertEquals("Pair Plus -5, Ante +5, Play back", over("KC 7H 2D $nothing"))
        assertEquals("Pair Plus -5, Ante back, Play back", over("QC 9H 4S $queen"))

        val folded = game("7C 7H 7D $queen", players = 2).betting().betting(Bet.PAIR_PLUS).saying(deal).saying(sitOut, bea).saying(fold)
        assertEquals(listOf("Pair Plus -5, Ante -5", "Hand 2"), listOf(ann, bea).map { folded.came(it) })
    }

    @Test
    fun aPairPlusPaysByTheCardsAloneAndAsksNothing() {
        val hands = mapOf("4C 5C 6C" to 40, "7C 7H 7D" to 30, "4C 5H 6D" to 6, "2C 7C 9C" to 3, "2C 2H 9D" to 1, "AC KH 9D" to -1)

        for (dealers in listOf(nothing, queen, "KS KD KH")) {
            for ((cards, pays) in hands) {
                val over = game("$cards $dealers").betting(Bet.PAIR_PLUS).saying(deal)

                assertFalse(over.isPlaying)
                assertEquals("$cards against $dealers", 5 * pays, over.gained())
                assertEquals(if (pays > 0) mapOf(Bet.PAIR_PLUS to 5) else emptyMap(), over.stakes.on(ann))
            }
        }
        assertEquals("nothing to beat the dealer with", "The dealer has queen high", game("AC KH 9D $queen").betting(Bet.PAIR_PLUS).saying(deal).told())
    }

    @Test
    fun oneWhoFoldsLosesThePairPlusTooAndShowsNoCards() {
        val asked = game("7C 7H 7D 2C 4H 9S $queen", players = 2).betting().betting(Bet.PAIR_PLUS).betting(seat = bea).saying(deal).saying(deal, bea)
        val over = asked.saying(fold).saying(play, bea)

        assertEquals(-10, over.gained())
        assertEquals("the dealer has queen high", listOf("The dealer has queen high", "The dealer's queen high beats your 9 high"), listOf(over.told(), over.told(bea)))
        assertEquals(listOf(null, null, null), over.view(bea).pile(ThreeCardPoker.discard)?.pieces)
    }

    @Test
    fun aGoodHandIsCheeredOnlyByWhoGainedByIt() {
        fun heard(cards: String) = played(cards).view().notice?.sound

        assertEquals(listOf(Sound.CHEER, null, null), listOf("4C 5H 6D $queen", "2C 7C 9C $queen", "4C 5H 6D 5D 6S 7H").map(::heard))
    }

    @Test
    fun eachSeesOnlyTheirOwnCardsUntilTheDealersAreTurnedUp() {
        val asked = game("KC 7H 2D 2C 4H 9S $queen", players = 2).betting().betting(Bet.PAIR_PLUS, bea).saying(deal).saying(deal, bea)
        fun ThreeCardPokerState.seen(by: Seat) = listOf(ThreeCardPoker.cards(ann), ThreeCardPoker.cards(bea), dealer).map { id -> view(by).pile(id)?.pieces.orEmpty().filterNotNull().size }

        assertEquals("only one with an Ante is asked", setOf(ann), ThreeCardPoker.waitingOn(asked, setOf(ann)))
        assertEquals(listOf(listOf(3, 0, 0), listOf(0, 3, 0)), listOf(ann, bea).map { asked.seen(it) })
        assertEquals("You have king high", asked.view().facts.single { it.isSecret }.words)
        assertTrue(asked.view(bea).facts.none { it.isSecret })

        val over = asked.saying(play)
        assertEquals(listOf(listOf(3, 3, 3), listOf(3, 3, 3)), listOf(ann, bea).map { over.seen(it) })
    }

    @Test
    fun aHandIsDealtOnlyWithEnoughLeftToPlayIt() {
        val short = game("KC 7H 2D $queen").having(8).betting()
        assertFalse(deal in short.offered())
        assertEquals("Keep 5 for Play", short.view().ask)

        assertTrue(deal in game("KC 7H 2D $queen").having(10).betting().offered())
        assertTrue("a Pair Plus needs no more", deal in game("KC 7H 2D $queen").having(5).betting(Bet.PAIR_PLUS).offered())
        val raised = game("KC 7H 2D $queen", players = 2).having(12).betting().saying(deal).betting()
        assertEquals("not done after all", setOf(ann, bea), raised.stakes.awaited)
        assertFalse("nor may one with a bet up sit out", sitOut in game("KC 7H 2D $queen", players = 2).having(8).betting().offered())
    }

    @Test
    fun theSameBetsAreOfferedOnlyWithEnoughLeftToPlayThem() {
        fun lost(chips: Int) = game("QC 7H 2D $queen").having(chips).betting().saying(deal).saying(play)

        assertEquals(listOf(false, true), listOf(19, 20).map { sameBets in lost(it).offered() })
        assertTrue(deal in lost(20).saying(sameBets).offered())
    }

    @Test
    fun cardsAreDealtOneAtATimeAroundTheTableAndToTheDealerLast() {
        val begun = ThreeCardPoker.play(game("KC 7H 2D 2C 4H 9S $queen", players = 2).betting().betting(seat = bea).saying(deal), bea, deal)
        val steps = generateSequence(begun, ThreeCardPoker::onward).map { state -> listOf(ThreeCardPoker.cards(ann), ThreeCardPoker.cards(bea), dealer).map { state.table[it].size } }.toList()

        assertEquals(listOf("000", "100", "110", "111", "211", "221", "222", "322", "332", "333"), steps.map { it.joinToString("") })
    }

    @Test
    fun theNextHandIsDealtFaceDownFromAWholeDeckShuffledAgain() {
        val whole = game("KC 7H 2D $queen").run { copy(table = ThreeCardPoker.start(1, low, 5).table) }
        val asked = whole.betting().saying(deal).saying(play).run { if (stakes.on(ann).isEmpty()) saying(sameBets) else this }.saying(deal)

        assertEquals(2, asked.hands)
        assertEquals(52 - 6, asked.table[ThreeCardPoker.view(asked, ann).piles.first { it.label == "Deck" }.id].size)
        assertEquals(listOf(null, null, null), asked.view().pile(dealer)?.pieces)
        assertEquals(setOf(ann), asked.toAnswer)
    }

    @Test
    fun overThousandsOfGamesEveryChipIsAccountedFor() {
        leaveToCiWhenQuick()

        for (seed in 1L..3_000L) {
            val random = Random(seed)
            val matches = generateSequence(Match.start(ThreeCardPoker, players = 1 + (seed % 6).toInt(), low, seed)) { it.next(random) }

            matches.take(200).zipWithNext().forEach { (one, next) ->
                val (before, after) = one.state to next.state

                for (seat in one.seats) {
                    val gained = after.stakes.worth(seat) - before.stakes.worth(seat)

                    assertEquals("seed $seed, version ${next.version}, $seat", if (before.isPlaying && !after.isPlaying) paid(before, seat) else 0, gained)
                }
            }
        }
    }

    /** What the bets of [seat] come to, worked out apart from how the game does. */
    private fun paid(state: ThreeCardPokerState, seat: Seat): Int {
        val (plus, ante, play) = Bet.entries.map { state.stakes.on(seat, it) }
        val own = state.table[ThreeCardPoker.cards(seat)].ifEmpty { return -(plus + ante) }.hand
        val dealers = state.table[dealer].hand

        val onPlus = plus * listOf(-1, 1, 3, 6, 30, 40)[own.kind.ordinal]
        val bonus = ante * listOf(0, 0, 0, 1, 4, 5)[own.kind.ordinal]
        val onCards = if (dealers.kind == Kind.HIGH_CARD && dealers.ranks[0] < queenHigh.ranks[0]) ante else (ante + play) * own.compareTo(dealers).coerceIn(-1, 1)

        return onPlus + bonus + onCards
    }
}
