package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.Contenders
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.lastWord
import com.sqftware.gamenight.cards.nextHand
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

data class WhistState(
    val tricks: Tricks,
    /** Feeds the next deal, and breaks a tie for who names its trump. */
    val seed: Long,
    /** How many cards each seat was dealt this hand. */
    val cards: Int,
    /** Null until the seat to lead has named it. */
    val trump: Suit?,
    val contenders: Contenders,
)

/** Knockout Whist: each hand is a card shorter than the last, and a seat that takes no trick in one is out. */
object Whist : CardGame<WhistState> {
    override val name = "Knockout Whist"
    override val players = 2..5
    override val options = emptyList<RuleOption<*>>()
    override val hasHands = true

    /** How many cards the first hand deals each seat. */
    private const val LONGEST = 7

    private val suitWords = Suit.entries.map { CardMove.Say(it.word) }

    override fun howToPlay(rules: Rules) = listOf(
        "Don't get knocked out. Take at least one trick in every hand, or you're out of the game.",
        "The first hand is seven cards each. Every hand after that is one card shorter, down to a single card.",
        "Each trick, everyone plays one card. Play the suit that was led if you have it, or any card if you don't. " +
            "The highest card of the trump suit wins the trick, or if there is none, the highest card of the suit led. Aces are high. " +
            "The winner leads the next trick.",
        "In the first hand, a card turned up from the deck sets the trump suit. After that, whoever took the most tricks in the last hand " +
            "looks at their new cards, names the trump suit and leads. A tie is settled at random.",
        "The last player still in wins.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): WhistState {
        val dealt = deal(List(players) { emptyList() }, standardDeck(), seed = seed).dealt(to = seats(players), LONGEST, leader = Seat(1))
        val table = dealt.tricks.table.moveTop(Tricks.undealt, 1, Tricks.turnedUp)

        return dealt.copy(tricks = dealt.tricks.copy(table = table), trump = table[Tricks.turnedUp].single().suit)
    }

    /** A game with hands as given and the first seat to lead, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, undealt: List<Card>, trump: Suit? = null, seed: Long = 0): WhistState {
        val tricks = Tricks(Tricks.table(hands, undealt, "Deck", mapOf(Tricks.turnedUpPile())), seats(hands.size), leader = Seat(0))

        return WhistState(tricks, seed, hands.first().size, trump, Contenders(hands.size))
    }

    override fun table(state: WhistState) = state.tricks.table

    override fun notice(state: WhistState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when {
        state.tricks.over -> Notice("names trump next", state.best)
        state.trump == null -> if (seat == state.tricks.leader) Notice("Name the trump suit") else null
        else -> state.tricks.winner?.let { Notice("wins the trick", it) }
    }

    override fun facts(state: WhistState, seat: Seat) = listOfNotNull(state.trump?.let { Fact("Trump", it.word) }) +
        state.tricks.playing.map { Fact("Tricks", "${state.tricks.taken(it)}", setOf(it)) } +
        state.contenders.out.flatten().map { Fact("Out", seats = setOf(it)) }

    override fun legalMoves(state: WhistState, seat: Seat): List<CardMove> = when {
        outcome(state) != null -> emptyList()
        state.tricks.over -> if (seat in state.contenders.stillIn) listOf(nextHand) else emptyList()
        state.trump == null -> if (seat == state.tricks.leader) suitWords else emptyList()
        else -> state.tricks.plays(seat, CardOrder(state.trump))
    }

    override fun play(state: WhistState, seat: Seat, move: CardMove): WhistState = when (move) {
        is CardMove.Play -> state.played(move)
        nextHand -> state.dealt(state.contenders.stillIn.toList(), state.cards - 1, leader = state.best)
        is CardMove.Say -> state.copy(trump = Suit.entries[suitWords.indexOf(move)])
        is CardMove.Flip, is CardMove.Take, is CardMove.Swap -> throw IllegalArgumentException("Whist has no $move")
    }

    override fun outcome(state: WhistState): Outcome? = state.contenders.outcome

    /** The seat that took the most tricks of a hand that is over. */
    private val WhistState.best: Seat get() = tricks.playing.groupBy { tricks.taken(it) }.maxBy { it.key }.value.random(Random(seed))

    private fun WhistState.dealt(to: List<Seat>, cards: Int, leader: Seat): WhistState {
        val random = Random(seed)

        return copy(tricks = Tricks.dealt(tricks.table, to, cards, leader, random), seed = random.nextLong(), cards = cards, trump = null)
    }

    private fun WhistState.played(move: CardMove.Play): WhistState {
        val played = copy(tricks = tricks.played(move, CardOrder(trump)))
        val tookNone = tricks.playing.filterTo(mutableSetOf()) { played.tricks.taken(it) == 0 }

        return if (played.tricks.over) played.copy(contenders = contenders.without(tookNone)) else played
    }
}
