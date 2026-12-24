package com.sqftware.gamenight.games.ohhell

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.cards.tricksTaken
import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import kotlin.random.Random

data class OhHellState(
    val tricks: Tricks,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    val dealer: Seat,
    /** Which hand of the game this is, from 0. */
    val hand: Int,
    val bids: Map<Seat, Int>,
    val scores: Scores,
)

/** Oh Hell: each seat bids how many tricks it will take, and wants exactly that many, over hands that shrink to a card each and grow again. */
object OhHell : CardGame<OhHellState> {
    val cardsOption = RuleOption.Pick("ohhell.cards", "Cards in the first hand", choices = listOf(5, 7, 10), default = 7, most = mapOf(10 to 5))
    val backUp = RuleOption.Switch("ohhell.backUp", "Hands grow back after one card", default = true)
    val unevenBids = RuleOption.Switch("ohhell.unevenBids", "Bids can't add up", default = true)
    val missesScoreNothing = RuleOption.Switch("ohhell.missesScoreNothing", "A missed bid scores nothing", default = false)

    override val name = "Oh Hell"
    override val wire = 258
    override val players = 3..7
    override val options = listOf(cardsOption, backUp, unevenBids, missesScoreNothing)
    override val inPlay = MidGame(20)
    override val hasHands = true
    override val isSortedBySuit = true

    /** What taking exactly as many tricks as bid is worth, beside a point for each. */
    internal const val EXACT = 10

    /** How many cards each seat is dealt in each hand of the game. */
    internal fun hands(rules: Rules): List<Int> = rules[cardsOption].let { most -> (most downTo 1) + if (rules[backUp]) 2..most else emptyList() }

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): OhHellState =
        deal(List(players) { emptyList() }, standardDeck(), rules = rules, seed = seed).dealtBy(Seat(0), hand = 0)

    /** The [hand] given, with the first seat to bid and lead, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, undealt: List<Card>, turnedUp: List<Card> = emptyList(), hand: Int = 0, rules: Rules = Rules.DEFAULT, seed: Long = 0): OhHellState {
        val everyone = seats(hands.size)

        return OhHellState(Tricks(Tricks.table(hands, undealt, "Deck", mapOf(Tricks.turnedUpPile(turnedUp))), everyone, leader = everyone.first()), rules, seed, everyone.last(), hand, bids = emptyMap(), scores = everyone.associate { setOf(it) to 0 })
    }

    override fun table(state: OhHellState) = state.tricks.table

    override fun notice(state: OhHellState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when {
        state.tricks.over -> state.handWord()
        seat == state.bidder -> Notice("How many tricks will you take?" + state.barred?.let { " It can't be $it" }.orEmpty())
        else -> state.tricks.winner?.let { Notice("wins the trick", it) }
    }

    override fun facts(state: OhHellState, seat: Seat): List<Fact> = with(state) {
        buildList {
            add(Fact("Hand", "${hand + 1} of ${hands(rules).size}"))
            add(Fact("Trump", trump.word))
            if (bidder == null) add(Fact("Bids", "${bids.values.sum()} for $cards"))
            add(Fact("Dealer", seats = setOf(dealer)))
            scores.mapTo(this) { (side, score) -> Fact("Score", if (tricks.over) "$score (+${earned(side)})" else "$score", side) }
            bids.mapTo(this) { (seat, bid) -> if (bidder == null) Fact("Tricks", "${tricks.taken(seat)} of $bid", setOf(seat)) else Fact("Bid", "$bid", setOf(seat)) }
        }
    }

    override fun choices(state: OhHellState, seat: Seat): List<Choice<OhHellState>> = when {
        state.tricks.over -> listOf(nextHand.together { state.dealtBy(state.dealer.after(state.tricks.playing.size), state.hand + 1) })
        state.bidder != null -> if (seat == state.bidder) state.bidding(seat) else emptyList()
        else -> state.tricks.choices(seat, state.order) { state.after(it) }
    }

    override fun premoves(state: OhHellState, seat: Seat): List<Premove> = if (state.bidder != null) emptyList() else state.tricks.premoves(seat, state.order)

    override fun outcome(state: OhHellState): Outcome? = if (state.tricks.over && state.hand == hands(state.rules).lastIndex) state.scores.outcome() else null

    override val stats: Stats<OhHellState> = Stats(
        count("Bids made") { seat -> isHandOver && after.madeBid(seat) },
        sum("Tricks bid") { seat -> if (isHandOver) after.bids.getValue(seat) else 0 },
        tricksTaken { it.tricks },
        mostScored("Best hand", scores = OhHellState::scores),
        rounds = Rounds("hand", points = OhHellState::scores) { isHandOver },
    )

    private val Change<OhHellState>.isHandOver get() = starts { it.tricks.over }

    private val OhHellState.cards get() = hands(rules)[hand]

    private val OhHellState.trump: Suit get() = tricks.table[Tricks.turnedUp].single().suit

    private val OhHellState.order get() = CardOrder(trump)

    private val OhHellState.bidder: Seat? get() = tricks.playing.inTurnAfter(dealer).firstOrNull { it !in bids }

    /** What the dealer may not bid, as the bids would come to as many tricks as there are. */
    private val OhHellState.barred: Int? get() = (cards - bids.values.sum()).takeIf { rules[unevenBids] && bidder == dealer && it >= 0 }

    internal fun bidding(bid: Int) = Move.Say("Bid $bid", bid = if (bid == 0) null else Bid(bid))

    private fun OhHellState.bidding(seat: Seat) = ((0..cards) - setOfNotNull(barred)).map { bid -> bidding(bid).then { copy(bids = bids + (seat to bid)) } }

    private fun OhHellState.dealtBy(dealer: Seat, hand: Int): OhHellState {
        val random = Random(seed)
        val dealt = Tricks.dealt(tricks.table, tricks.playing, hands(rules)[hand], leader = dealer.after(tricks.playing.size), random)

        return copy(tricks = dealt.turningUp(), seed = random.nextLong(), dealer = dealer, hand = hand, bids = emptyMap())
    }

    private fun OhHellState.madeBid(seat: Seat) = tricks.taken(seat) == bids[seat]

    private fun OhHellState.earned(side: Set<Seat>) = side.sumOf { points(tricks.taken(it), madeBid(it), rules) }

    private fun OhHellState.after(tricks: Tricks) = copy(tricks = tricks).run { if (tricks.over) copy(scores = scores.adding { earned(it) }) else this }

    /** For having [taken] so many tricks, by [rules]. */
    internal fun points(taken: Int, madeBid: Boolean, rules: Rules) = if (madeBid) EXACT + taken else if (rules[missesScoreNothing]) 0 else taken

    private fun OhHellState.handWord(): Notice {
        val made = tricks.playing.filter { madeBid(it) }

        return when (made.size) {
            0 -> Notice("Oh hell! Nobody makes their bid")
            1 -> Notice("makes their bid", made.single())
            tricks.playing.size -> Notice("Everyone makes their bid")
            else -> Notice("${made.named} make their bids")
        }
    }
}
