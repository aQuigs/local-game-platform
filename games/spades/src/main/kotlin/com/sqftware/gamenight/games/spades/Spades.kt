package com.sqftware.gamenight.games.spades

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Scores
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.adding
import com.sqftware.gamenight.cards.facts
import com.sqftware.gamenight.cards.lastWord
import com.sqftware.gamenight.cards.nextHand
import com.sqftware.gamenight.cards.outcome
import com.sqftware.gamenight.cards.partners
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.inTurnAfter
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

data class SpadesState(
    val tricks: Tricks,
    val target: Int,
    /** Feeds the next deal. */
    val seed: Long,
    val dealer: Seat,
    val bids: Map<Seat, Int>,
    val scores: Scores,
    /** The tricks each side has taken over its bids since it last paid for ten. */
    val bags: Scores,
)

/** Spades: partners bid how many tricks they will take, and score by taking that many. Spades are always trump. */
object Spades : CardGame<SpadesState> {
    val targetOption = RuleOption.Pick("spades.target", "Points that win the game", choices = listOf(300, 500), default = 500)

    override val name = "Spades"
    override val players = 4..4
    override val options = listOf(targetOption)
    override val hasHands = true

    private const val HAND = 13

    /** What a bid of no tricks wins or costs. */
    private const val NIL = 100

    /** How many bags a side may not collect, and what they cost. */
    private const val BAGS = 10
    private const val BAGS_COST = 100

    private val everyone = seats(4)
    private val order = CardOrder(Suit.SPADES)
    private val bidWords = listOf("Nil") + (1..HAND).map { "$it" }

    override fun howToPlay(rules: Rules) = listOf(
        "Two against two: the first and third players to join are partners, and so are the second and fourth.",
        "First, everyone bids how many tricks they think they'll take. Your side needs to take what the two of you bid, added together.",
        "Each trick, everyone plays one card. Play the suit that was led if you have it, or any card if you don't. " +
            "The highest spade wins the trick, or if there is none, the highest card of the suit led. Aces are high. The winner leads the next trick.",
        "Nobody may lead a spade until one has been played, unless they have nothing else.",
        "Make your bid and your side scores 10 points for each trick bid, and 1 for each extra trick. Miss it and you lose 10 for each trick bid. " +
            "Extra tricks are called bags, and every ten of them cost your side 100 points.",
        "Bid nil if you think you won't take a single trick. It scores your side 100 if you're right and costs 100 if you're wrong, " +
            "and your partner's bid still counts.",
        "The first side to ${rules[targetOption]} points wins. If both get there in the same hand, the higher score wins.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): SpadesState =
        deal(List(players) { emptyList() }, undealt = standardDeck(), target = rules[targetOption], seed = seed).dealtBy(Seat(0))

    /** A game with hands as given and the first seat to bid and lead, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, undealt: List<Card> = emptyList(), target: Int = targetOption.default, seed: Long = 0): SpadesState {
        val tricks = Tricks(Tricks.table(hands, undealt, "Out of play"), everyone, leader = Seat(0))
        val none = partners.associateWith { 0 }

        return SpadesState(tricks, target, seed, dealer = Seat(3), bids = emptyMap(), scores = none, bags = none)
    }

    override fun table(state: SpadesState) = state.tricks.table

    override fun notice(state: SpadesState, seat: Seat): Notice? = outcome(state)?.lastWord(side = 2) ?: when {
        state.tricks.over -> state.handWord()
        seat == state.bidder -> Notice("How many tricks will you take?")
        else -> state.tricks.winner?.let { Notice("wins the trick", it) }
    }

    override fun facts(state: SpadesState, seat: Seat) = buildList {
        addAll(state.scores.facts())
        addAll(state.bags.facts("Bags"))
        add(Fact("Dealer", seats = setOf(state.dealer)))
        state.bids.mapTo(this) { (seat, bid) -> Fact("Bid", bidWords[bid], setOf(seat)) }
        if (state.bidder == null) {
            everyone.mapTo(this) { Fact("Tricks", "${state.tricks.taken(it)}", setOf(it)) }
        }
    }

    override fun legalMoves(state: SpadesState, seat: Seat): List<CardMove> = when {
        outcome(state) != null -> emptyList()
        state.tricks.over -> listOf(nextHand)
        state.bidder != null -> if (seat == state.bidder) bidWords.map(CardMove::Say) else emptyList()
        else -> state.tricks.plays(seat, order) { state.tricks.led == null && it.suit == Suit.SPADES && !state.tricks.isBroken(Suit.SPADES) }
    }

    override fun play(state: SpadesState, seat: Seat, move: CardMove): SpadesState = when (move) {
        is CardMove.Play -> state.played(move)
        nextHand -> state.dealtBy(everyone.inTurnAfter(state.dealer).first())
        is CardMove.Say -> state.copy(bids = state.bids + (seat to bidWords.indexOf(move.word)))
        is CardMove.Flip, is CardMove.Take, is CardMove.Swap -> throw IllegalArgumentException("Spades has no $move")
    }

    override fun outcome(state: SpadesState): Outcome? {
        val scores = state.scores.values

        // Sides level past the target play on
        return if (scores.any { it >= state.target } && scores.distinct().size > 1) state.scores.outcome() else null
    }

    private val SpadesState.bidder: Seat? get() = if (bids.size == everyone.size) null else (listOf(tricks.leader) + everyone.inTurnAfter(tricks.leader)).first { it !in bids }

    private fun SpadesState.dealtBy(dealer: Seat): SpadesState {
        val random = Random(seed)
        val dealt = Tricks.dealt(tricks.table, everyone, HAND, leader = everyone.inTurnAfter(dealer).first(), random)

        return copy(tricks = dealt, seed = random.nextLong(), dealer = dealer, bids = emptyMap())
    }

    private fun SpadesState.played(move: CardMove.Play): SpadesState {
        val played = copy(tricks = tricks.played(move, order))

        return if (played.tricks.over) played.scored() else played
    }

    private fun SpadesState.bid(side: Set<Seat>) = side.sumOf { bids.getValue(it) }

    /** How many more tricks a side took than it bid, or with fewer, how far below none. */
    private fun SpadesState.over(side: Set<Seat>) = side.sumOf { tricks.taken(it) } - bid(side)

    private fun SpadesState.brokeNil(seat: Seat) = bids[seat] == 0 && tricks.taken(seat) > 0

    private fun SpadesState.scored(): SpadesState {
        val collected = bags.adding { maxOf(over(it), 0) }

        val scored = scores.adding { side ->
            val forBid = if (over(side) >= 0) bid(side) * 10 + over(side) else bid(side) * -10
            val forNils = side.filter { bids[it] == 0 }.sumOf { if (brokeNil(it)) -NIL else NIL }
            val forBags = collected.getValue(side) / BAGS * BAGS_COST

            forBid + forNils - forBags
        }

        return copy(scores = scored, bags = collected.mapValues { it.value % BAGS })
    }

    private fun SpadesState.handWord(): Notice {
        val missed = partners.filter { side -> over(side) < 0 || side.any { brokeNil(it) } }

        return when (missed.size) {
            0 -> Notice("Both sides make their bids")
            1 -> Notice("and partner miss their bid", missed.single().first())
            else -> Notice("Both sides miss their bids")
        }
    }
}
