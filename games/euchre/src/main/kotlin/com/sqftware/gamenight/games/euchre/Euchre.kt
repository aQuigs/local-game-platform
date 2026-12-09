package com.sqftware.gamenight.games.euchre

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Scores
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.adding
import com.sqftware.gamenight.cards.collect
import com.sqftware.gamenight.cards.facts
import com.sqftware.gamenight.cards.lastWord
import com.sqftware.gamenight.cards.nextHand
import com.sqftware.gamenight.cards.outcome
import com.sqftware.gamenight.cards.partners
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.cards.twoJokers
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.inTurnAfter
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

/** Who named the trump suit, and whether they play without their partner, once they have said. */
data class Maker(val seat: Seat, val alone: Boolean? = null)

data class EuchreState(
    val tricks: Tricks,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    val dealer: Seat,
    /** How many seats have passed on naming trump this hand: each may once on the card turned up, and once on the other suits. */
    val passes: Int,
    val trump: Suit?,
    val maker: Maker?,
    val scores: Scores,
    /** What the last seat to speak said, until a card is played. */
    val said: Notice?,
)

/** Euchre: partners name a trump suit, whose jacks are the highest cards, and then must take three of the five tricks. */
object Euchre : CardGame<EuchreState> {
    val stickTheDealer = RuleOption.Switch("euchre.stickTheDealer", "Stick the dealer", default = true)
    val aloneOption = RuleOption.Switch("euchre.alone", "Playing alone", default = true)
    val jokerOption = RuleOption.Switch("euchre.joker", "A joker is the highest trump", default = false)
    val targetOption = RuleOption.Pick("euchre.target", "Points that win the game", choices = listOf(5, 7, 10), default = 10)

    override val name = "Euchre"
    override val players = 4..4
    override val options = listOf(stickTheDealer, aloneOption, jokerOption, targetOption)
    override val hasHands = true

    private const val HAND = 5

    private val everyone = seats(4)
    private val orderUp = CardMove.Say("Order up")
    private val pass = CardMove.Say("Pass")
    private val alone = CardMove.Say("Alone")
    private val together = CardMove.Say("With partner")

    private val joker = twoJokers.single { it.suit == Suit.SPADES }

    /** The nines and higher of every suit. */
    internal fun packFor(rules: Rules): List<Card> = standardDeck().filter { it.rank >= Rank.NINE } + listOfNotNull(joker.takeIf { rules[jokerOption] })

    override fun howToPlay(rules: Rules) = listOf(
        "Two against two: the first and third players to join are partners, and so are the second and fourth. The first side to ${rules[targetOption]} points wins.",
        "It's played with the 9s up to the aces${if (rules[jokerOption]) " and a joker" else ""}. Everyone gets five cards, and one more is turned up.",
        "First, pick the trump suit. In turn, order up the turned-up card to make its suit trump, or pass. If it's ordered up, the dealer takes it and " +
            "discards a card. If everyone passes, go around again: name one of the other suits or pass. " +
            if (rules[stickTheDealer]) "If it comes back to the dealer, they have to name one." else "If everyone passes again, the next dealer deals a new hand.",
        (if (rules[jokerOption]) "The joker is the highest trump. If it's the card turned up, its suit is spades. Next is the jack of trump, and then" else "The jack of trump is the highest card. Next is") +
            " the other jack of the same color, which counts as a trump. Then ace, king, queen, 10, 9.",
        "Each trick, everyone plays one card. Play the suit that was led if you have it, or any card if you don't. " +
            "The highest trump wins the trick, or if there is none, the highest card of the suit led. The winner leads the next trick.",
        "The side that named trump needs three tricks to score 1 point, or all five to score 2. If they fall short, the other side scores 2." +
            if (rules[aloneOption]) " Whoever named trump can play alone, without their partner, and then all five tricks score 4." else "",
    )

    override fun start(players: Int, rules: Rules, seed: Long): EuchreState =
        deal(List(players) { emptyList() }, kitty = packFor(rules), turnedUp = emptyList(), rules, seed).dealtBy(Seat(0))

    /** A hand with cards as given and the first seat to speak, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, kitty: List<Card>, turnedUp: List<Card>, rules: Rules = Rules.DEFAULT, seed: Long = 0): EuchreState {
        val tricks = Tricks(Tricks.table(hands, kitty, "Kitty", mapOf(Tricks.turnedUpPile(turnedUp))), everyone, leader = Seat(0))

        return EuchreState(tricks, rules, seed, dealer = Seat(3), passes = 0, trump = null, maker = null, scores = partners.associateWith { 0 }, said = null)
    }

    override fun table(state: EuchreState) = state.tricks.table

    override fun notice(state: EuchreState, seat: Seat): Notice? = outcome(state)?.lastWord(side = 2) ?: when {
        state.tricks.over -> state.handWord()
        state.passedOut -> Notice("Everyone passes")
        state.discarding && seat == state.dealer -> Notice("Pick a card to discard")
        else -> state.said ?: state.tricks.winner?.let { Notice("wins the trick", it) }
    }

    override fun facts(state: EuchreState, seat: Seat) = buildList {
        addAll(state.scores.facts())
        add(Fact("Dealer", seats = setOf(state.dealer)))
        state.trump?.let { add(Fact("Trump", it.word)) }
        state.maker?.let { add(Fact("Maker", if (it.alone == true) "Alone" else "", setOf(it.seat))) }
        if (state.maker != null) {
            partners.mapTo(this) { Fact("Tricks", "${state.taken(it)}", it) }
        }
    }

    override fun legalMoves(state: EuchreState, seat: Seat): List<CardMove> = when {
        outcome(state) != null -> emptyList()
        state.tricks.over || state.passedOut -> listOf(nextHand)
        state.maker == null -> if (seat == state.bidder) state.bids() else emptyList()
        state.maker.alone == null -> if (seat == state.maker.seat) listOf(together, alone) else emptyList()
        state.discarding -> if (seat == state.dealer) state.discards() else emptyList()
        else -> state.tricks.moves(seat, order(state.trump))
    }

    override fun play(state: EuchreState, seat: Seat, move: CardMove): EuchreState = when (move) {
        is CardMove.Play -> if (state.discarding) state.discarded(move) else state.played(move)
        collect -> state.copy(tricks = state.tricks.collected())
        nextHand -> state.dealtBy(everyone.inTurnAfter(state.dealer).first())
        pass -> state.passed(seat)
        alone, together -> state.started(isAlone = move == alone)
        orderUp -> state.made(seat, checkNotNull(state.turnedUp).suit, "orders it up")
        is CardMove.Say -> Suit.entries.first { it.word == move.word }.let { state.made(seat, it, "names ${it.word.lowercase()}") }
        is CardMove.Flip, is CardMove.Take, is CardMove.Swap -> throw IllegalArgumentException("Euchre has no $move")
    }

    override fun outcome(state: EuchreState): Outcome? = if (state.scores.values.any { it >= state.rules[targetOption] }) state.scores.outcome() else null

    /** The joker, if there is one, is the highest trump. The jack of trump is next, and then the other jack of its color, which is a trump too. */
    internal fun order(trump: Suit?): CardOrder {
        val right = trump?.let { Card(Rank.JACK, it) }
        val left = trump?.let { Card(Rank.JACK, it.sameColor) }

        return CardOrder(
            trump,
            suit = { if (trump != null && (it == left || it == joker)) trump else it.suit },
            height = {
                when (it) {
                    joker -> Rank.inSuit.size + 2
                    right -> Rank.inSuit.size + 1
                    left -> Rank.inSuit.size
                    else -> it.rank.ordinal
                }
            },
        )
    }

    /** The other suit of the same color. */
    private val Suit.sameColor get() = Suit.entries.first { it != this && it.isRed == isRed }

    private val EuchreState.passedOut get() = passes == 2 * everyone.size

    private val EuchreState.discarding get() = tricks.table[Tricks.hand(dealer)].size > HAND

    /** The seat to name trump or pass, until one has named it. */
    private val EuchreState.bidder get() = Seat((dealer.index + 1 + passes) % everyone.size)

    private val EuchreState.turnedUp: Card? get() = tricks.table[Tricks.turnedUp].singleOrNull()

    private fun EuchreState.bids(): List<CardMove> {
        if (turnedUp != null) {
            return listOf(orderUp, pass)
        }

        val suits = (Suit.entries - tricks.table[Tricks.undealt].last().suit).map { CardMove.Say(it.word) }

        return if (rules[stickTheDealer] && bidder == dealer) suits else suits + pass
    }

    private fun EuchreState.discards(): List<CardMove> = tricks.table[Tricks.hand(dealer)].indices.map { CardMove.Play(Tricks.hand(dealer), listOf(it), Tricks.undealt) }

    private fun EuchreState.dealtBy(dealer: Seat): EuchreState {
        val random = Random(seed)
        val dealt = Tricks.dealt(tricks.table, everyone, HAND, leader = everyone.inTurnAfter(dealer).first(), random)
        val turned = dealt.copy(table = dealt.table.moveTop(Tricks.undealt, 1, Tricks.turnedUp))

        return copy(tricks = turned, seed = random.nextLong(), dealer = dealer, passes = 0, trump = null, maker = null, said = null)
    }

    /** The last seat to pass on the card turned up turns it down, onto the kitty, where its suit is the one nobody may name. */
    private fun EuchreState.passed(seat: Seat): EuchreState {
        val table = if (passes + 1 == everyone.size) tricks.table.moveAll(Tricks.turnedUp, Tricks.undealt) else tricks.table

        return copy(tricks = tricks.copy(table = table), passes = passes + 1, said = Notice("passes", seat))
    }

    private fun EuchreState.made(seat: Seat, trump: Suit, words: String): EuchreState {
        val made = copy(trump = trump, maker = Maker(seat), said = Notice(words, seat))

        return if (rules[aloneOption]) made else made.started(isAlone = false)
    }

    /** The maker has said how they play, so the dealer takes a card that was ordered up, unless it is the partner left out. */
    private fun EuchreState.started(isAlone: Boolean): EuchreState {
        val maker = checkNotNull(maker).seat
        val playing = if (isAlone) everyone - Seat((maker.index + 2) % everyone.size) else everyone
        val table = if (dealer in playing) tricks.table.moveAll(Tricks.turnedUp, Tricks.hand(dealer)) else tricks.table

        return copy(
            tricks = Tricks(table, playing, leader = playing.inTurnAfter(dealer).first()),
            maker = Maker(maker, isAlone),
            said = if (isAlone) Notice("plays alone", maker) else said,
        )
    }

    private fun EuchreState.discarded(move: CardMove.Play) = copy(tricks = tricks.copy(table = tricks.table.move(move.from, move.positions, move.to)))

    private fun EuchreState.played(move: CardMove.Play): EuchreState {
        val played = copy(tricks = tricks.played(move, order(trump)), said = null)

        return if (played.tricks.over) played.copy(scores = scores.adding { if (it == played.scorers) played.worth else 0 }) else played
    }

    private fun EuchreState.taken(side: Set<Seat>) = side.sumOf { tricks.taken(it) }

    private val EuchreState.makers get() = partners.first { checkNotNull(maker).seat in it }

    /** The side that takes the hand's points: the makers with three tricks, or else the other. */
    private val EuchreState.scorers get() = partners.first { taken(it) > HAND / 2 }

    private val EuchreState.worth get() = when {
        scorers != makers -> 2
        taken(makers) < HAND -> 1
        else -> if (maker?.alone == true) 4 else 2
    }

    private fun EuchreState.handWord(): Notice {
        val points = if (worth == 1) "1 point" else "$worth points"

        return Notice(if (scorers == makers) "and partner score $points" else "and partner euchre them for $points", scorers.first())
    }
}
