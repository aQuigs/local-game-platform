package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.lastWord
import com.sqftware.gamenight.cards.nextHand
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.placedByHighest
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import kotlin.math.sign
import kotlin.random.Random

data class BlackjackState(
    val table: Table,
    /** How many hands the game lasts, and which of them is on the table. */
    val hands: Int,
    val hand: Int,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    /** What each seat has besides its bet. */
    val chips: Map<Seat, Int>,
    val bets: Map<Seat, Int>,
    /** The seats with a hand still to play, in turn. */
    val toPlay: List<Seat>,
    /** What each bet won, or lost if less than nothing, once the dealer has played. */
    val won: Map<Seat, Int>?,
)

/**
 * Blackjack: every seat bets that its hand will come closer to 21 than the dealer's without going over. The rules play
 * the dealer, which has no seat. The chips are play money, and whoever has the most at the end wins.
 */
object Blackjack : CardGame<BlackjackState> {
    val handsOption = RuleOption.Pick("blackjack.hands", "Hands", choices = listOf(5, 10, 20), default = 10)
    val decksOption = RuleOption.Pick("blackjack.decks", "Decks", choices = listOf(1, 2, 4, 6), default = 1)

    override val name = "Blackjack"
    override val players = 2..5
    override val options = listOf(handsOption, decksOption)
    override val hasHands = false

    private const val CHIPS = 100
    private const val BEST = 21
    private const val DEALER_STANDS = 17

    private val usualBets = listOf(5, 10, 25)

    override fun howToPlay(rules: Rules) = listOf(
        "Have the most chips after ${rules[handsOption]} hands. Everyone starts with $CHIPS and plays against the dealer, not each other. " +
            "The ${if (rules[decksOption] == 1) "deck is" else "${rules[decksOption]} decks are"} shuffled before every hand.",
        "Place a bet, and you get two cards. Get closer to $BEST than the dealer without going over. " +
            "Number cards count what they say, jacks, queens and kings 10, and aces 1 or 11, whichever is better.",
        "On your turn, hit to take a card or stand to stop. Go over $BEST and you lose your bet. " +
            "Double, before you take a card, doubles your bet for exactly one more card.",
        "Then the dealer turns over the hidden card and hits up to $DEALER_STANDS. Beat the dealer and you win as much as you bet. " +
            "Tie and you get your bet back. An ace with a 10 or a face card is a blackjack: it beats any other $BEST and wins half as much again.",
    )

    val hit = CardMove.Say("Hit")
    val stand = CardMove.Say("Stand")
    val double = CardMove.Say("Double")

    fun bet(chips: Int) = CardMove.Say("Bet $chips")

    fun hand(seat: Seat) = PileId("hand", seat)

    val deck = PileId("deck")

    /** The dealer's hand is the card it keeps face down until every seat has played, and the rest. */
    val hole = PileId("hole")
    val upcards = PileId("upcards")

    override fun start(players: Int, rules: Rules, seed: Long): BlackjackState = laidOut(players, pack(rules[decksOption]), rules, seed).shuffled()

    /** A game whose first hand is dealt from [cards] as given, bottom card first, for tests that need to know every card. */
    internal fun laidOut(players: Int, cards: List<Card>, rules: Rules = Rules.DEFAULT, seed: Long = 0): BlackjackState {
        val piles = buildMap {
            seats(players).forEach { put(hand(it), Pile(emptyList(), Faces.UP, "Hand", PileLayout.ROW)) }
            put(deck, Pile(cards, Faces.DOWN, "Deck"))
            put(hole, Pile(emptyList(), Faces.DOWN, "Dealer"))
            put(upcards, Pile(emptyList(), Faces.UP, "Dealer", PileLayout.ROW))
        }

        return BlackjackState(
            Table(piles),
            rules[handsOption],
            hand = 1,
            seed,
            chips = seats(players).associateWith { CHIPS },
            bets = emptyMap(),
            toPlay = emptyList(),
            won = null,
        )
    }

    override fun table(state: BlackjackState) = state.table

    override fun notice(state: BlackjackState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when {
        state.won != null -> Notice("The dealer has ${state.table.dealer.worth()}")
        state.isDealersTurn -> Notice("The dealer plays")
        state.toPlay.isEmpty() -> Notice("Place your bets")
        else -> null
    }

    override fun facts(state: BlackjackState, seat: Seat): List<Fact> = buildList {
        add(Fact("Hand", "${state.hand} of ${state.hands}"))
        // Until the showdown, the dealer is worth no more than it shows
        val dealer = if (state.table.faces(hole) == Faces.DOWN) state.table[upcards] else state.table.dealer
        if (dealer.isNotEmpty()) {
            add(Fact("Dealer", dealer.worth()))
        }

        for ((owner, chips) in state.chips) {
            val whose = setOf(owner)
            val won = state.won?.get(owner)
            val cards = state.table[hand(owner)]

            add(Fact("Chips", "$chips", whose))
            when {
                won == null -> state.bets[owner]?.let { add(Fact("Bet", "$it", whose)) }
                won == 0 -> add(Fact("Tied", seats = whose))
                else -> add(if (won > 0) Fact("Won", "$won", whose) else Fact("Lost", "${-won}", whose))
            }
            if (cards.isNotEmpty()) {
                add(Fact("Total", cards.worth(), whose))
            }
        }
    }

    override fun legalMoves(state: BlackjackState, seat: Seat): List<CardMove> = when {
        outcome(state) != null -> emptyList()
        state.won != null -> listOf(nextHand).filter { state.chips.getValue(seat) > 0 }
        state.toPlay.isEmpty() -> if (seat in state.toBet) state.affordable(seat).map(::bet) else emptyList()
        seat == state.toPlay.first() -> listOfNotNull(hit, stand, double.takeIf { state.mayDouble(seat) })
        else -> emptyList()
    }

    override fun play(state: BlackjackState, seat: Seat, move: CardMove): BlackjackState = when (move) {
        hit -> state.drawing(seat).run { if (table[hand(seat)].total < BEST) this else finished(seat) }
        stand -> state.finished(seat)
        double -> state.staking(seat, state.bets.getValue(seat)).drawing(seat).finished(seat)
        nextHand -> state.copy(hand = state.hand + 1, bets = emptyMap(), won = null).shuffled()
        else -> state.staking(seat, state.affordable(seat).first { bet(it) == move }).run { if (toBet.isEmpty()) dealt() else this }
    }

    /** The dealer turns over the hidden card, then draws a card at a time. */
    override fun onward(state: BlackjackState): BlackjackState? = state.takeIf { it.isDealersTurn }?.run {
        val shown = copy(table = if (table.faces(hole) == Faces.DOWN) table.turned(hole, Faces.UP) else table.moveTop(deck, 1, upcards))

        if (shown.dealerDraws) shown else shown.settled()
    }

    override fun outcome(state: BlackjackState): Outcome? {
        val over = state.won != null && (state.hand == state.hands || state.chips.values.all { it == 0 })

        return if (over) placedByHighest(state.chips.size, state.chips::getValue) else null
    }

    private val BlackjackState.toBet get() = chips.keys.filter { it !in bets && chips.getValue(it) > 0 }

    /** A seat with too few chips for any bet may still bet those. */
    private fun BlackjackState.affordable(seat: Seat): List<Int> {
        val chips = chips.getValue(seat)

        return usualBets.filter { it <= chips }.ifEmpty { listOf(chips) }
    }

    private fun BlackjackState.mayDouble(seat: Seat) = table[hand(seat)].size == 2 && chips.getValue(seat) >= bets.getValue(seat)

    private fun BlackjackState.staking(seat: Seat, amount: Int) =
        copy(chips = chips + (seat to chips.getValue(seat) - amount), bets = bets + (seat to (bets[seat] ?: 0) + amount))

    private fun BlackjackState.drawing(seat: Seat) = copy(table = table.moveTop(deck, 1, hand(seat)))

    private fun BlackjackState.shuffled(): BlackjackState {
        val random = Random(seed)

        return copy(table = table.gathered(deck).turned(hole, Faces.DOWN).shuffle(deck, random), seed = random.nextLong())
    }

    /** A blackjack leaves its seat nothing to play for but the showdown, and the dealer's leaves nobody anything. */
    private fun BlackjackState.dealt(): BlackjackState {
        val betting = chips.keys.filter { it in bets }
        val dealt = table.dealt(deck, betting.map(::hand), each = 2).dealt(deck, listOf(upcards, hole), each = 1)
        val toPlay = if (dealt.dealer.isBlackjack) emptyList() else betting.filterNot { dealt[hand(it)].isBlackjack }

        return copy(table = dealt, toPlay = toPlay)
    }

    private fun BlackjackState.finished(seat: Seat) = copy(toPlay = toPlay - seat)

    private val BlackjackState.isDealersTurn get() = won == null && toPlay.isEmpty() && table[hole].isNotEmpty()

    /** Against nothing but busts and blackjacks, no card the dealer draws would change who wins. */
    private val BlackjackState.dealerDraws get() = table.dealer.total < DEALER_STANDS && bets.keys.any { table[hand(it)].run { total <= BEST && !isBlackjack } }

    private fun BlackjackState.settled(): BlackjackState {
        val won = bets.mapValues { (seat, bet) -> winnings(bet, table[hand(seat)], table.dealer) }

        return copy(won = won, chips = chips.mapValues { (seat, left) -> left + (bets[seat] ?: 0) + (won[seat] ?: 0) })
    }

    private fun winnings(bet: Int, hand: List<Card>, dealer: List<Card>): Int = when {
        hand.total > BEST -> -bet
        hand.isBlackjack && !dealer.isBlackjack -> bet * 3 / 2
        dealer.isBlackjack && !hand.isBlackjack -> -bet
        dealer.total > BEST -> bet
        else -> bet * (hand.total - dealer.total).sign
    }

    private val Table.dealer get() = this[upcards] + this[hole]

    private val List<Card>.total: Int get() {
        val low = sumOf { it.rank.aceLow.coerceAtMost(10) }

        return if (low + 10 <= BEST && any { it.rank == Rank.ACE }) low + 10 else low
    }

    private val List<Card>.isBlackjack get() = size == 2 && total == BEST

    private fun List<Card>.worth() = when {
        isBlackjack -> "blackjack"
        total > BEST -> "$total (bust)"
        else -> "$total"
    }
}
