package com.sqftware.gamenight.games.spades

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.cards.tricksTaken
import com.sqftware.gamenight.cards.twoJokers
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
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeAt
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.tieAt
import com.sqftware.gamenight.table.together
import kotlin.random.Random

data class SpadesState(
    val tricks: Tricks,
    val rules: Rules,
    /** Feeds the next deal. */
    val seed: Long,
    val dealer: Seat,
    val bids: Map<Seat, Int>,
    val scores: Scores,
    /** The tricks each side has taken over its bids since it last paid for ten. */
    val bags: Scores,
    /** What the last hand came to. */
    val earned: Scores,
)

/** Spades: partners bid how many tricks they will take, and score by taking that many. Spades are always trump. */
object Spades : CardGame<SpadesState> {
    val targetOption = RuleOption.Pick("spades.target", "Points that win the game", choices = listOf(300, 500), default = 500)
    val nilOption = RuleOption.Switch("spades.nil", "Nil bids", default = true)
    val bagsOption = RuleOption.Switch("spades.bags", "Ten bags cost 100", default = true)
    val breakFirst = RuleOption.Switch("spades.breakFirst", "Spades can't lead until one is played", default = true)
    val jokersOption = RuleOption.Switch("spades.jokers", "Jokers are the highest spades", default = false)

    override val name = "Spades"
    override val players = 4..4
    override val options = listOf(targetOption, nilOption, bagsOption, breakFirst, jokersOption)
    override val inPlay = MidGame(27)
    override val hasHands = true
    override val isSortedBySuit = true

    override fun teams(players: Int, rules: Rules) = teamsAcross(2, each = 2)

    override fun teams(state: SpadesState) = partners

    private const val HAND = 13

    /** What a bid of no tricks wins or costs. */
    private const val NIL = 100

    /** How many bags a side may not collect, and what they cost. */
    private const val BAGS = 10
    private const val BAGS_COST = 100

    private val everyone = seats(4)
    private val bidWords = listOf("Nil") + (1..HAND).map { "$it" }

    /** Jokers are spades, above the ace, and the red one is the higher. */
    private val order = CardOrder(
        Suit.SPADES,
        suit = { if (it.isJoker) Suit.SPADES else it.suit },
        height = { if (it.isJoker && it.suit.isRed) it.rank.ordinal + 1 else it.rank.ordinal },
    )

    /** The jokers take the place of two low cards, so that the pack still deals out evenly. */
    internal fun packFor(rules: Rules): List<Card> =
        if (rules[jokersOption]) standardDeck() - listOf(Suit.CLUBS, Suit.DIAMONDS).map { Card(Rank.TWO, it) }.toSet() + twoJokers else standardDeck()

    override fun howToPlay(rules: Rules) = paragraphs(
        "Two against two, with partners across from each other.",
        "First, everyone bids how many tricks they think they'll take. Your side needs to take what the two of you bid, added together.",
        "Each trick, everyone plays one card. Play the suit that was led if you have it, or any card if you don't. " +
            "The highest spade wins the trick, or if there is none, the highest card of the suit led. Aces are high. The winner leads the next trick.",
        "The jokers are the highest spades, with the red one on top. They replace the 2s of clubs and diamonds.".takeIf { rules[jokersOption] },
        "Nobody may lead a spade until one has been played, unless they have nothing else.".takeIf { rules[breakFirst] },
        "Make your bid and your side scores 10 points for each trick bid, and 1 for each extra trick. Miss it and you lose 10 for each trick bid." +
            if (rules[bagsOption]) " Extra tricks are called bags, and every ten of them cost your side 100 points." else "",
        (
            "Bid nil if you think you won't take a single trick. It scores your side 100 if you're right and costs 100 if you're wrong, " +
                "and any you take don't help your partner's bid: they only count as extra ones."
            ).takeIf { rules[nilOption] },
        "The first side to ${rules[targetOption]} points wins. If both get there in the same hand, the higher score wins, and if it's a tie, you play another hand.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): SpadesState =
        deal(List(players) { emptyList() }, undealt = packFor(rules), rules, seed).dealtBy(Seat(0))

    /** A game with hands as given and the first seat to bid and lead, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, undealt: List<Card> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): SpadesState {
        val tricks = Tricks(Tricks.table(hands, undealt, "Out of play"), everyone, leader = Seat(0))
        val none = partners.associateWith { 0 }

        return SpadesState(tricks, rules, seed, dealer = Seat(3), bids = emptyMap(), scores = none, bags = none, earned = none)
    }

    override fun table(state: SpadesState) = state.tricks.table

    override fun notice(state: SpadesState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when {
        state.tricks.over -> state.scores.tieAt(state.rules[targetOption], "hand") ?: state.handWord()
        seat == state.bidder -> Notice("How many tricks will you take?")
        else -> state.tricks.winner?.let { Notice(if (state.brokeNil(it) && state.tricks.taken(it) == 1) "breaks their nil!" else "wins the trick", it) }
    }

    override fun facts(state: SpadesState, seat: Seat) = buildList {
        state.scores.mapTo(this) { (side, score) ->
            val change = state.earned.getValue(side)

            Fact("Score", if (state.tricks.over) "$score (${if (change > 0) "+" else ""}$change)" else "$score", side)
        }
        // Not beside the change in the score, as the line that would take moves every card down
        if (state.rules[bagsOption] && !state.tricks.over) {
            addAll(state.bags.facts("Bags"))
        }
        add(Fact("Dealer", seats = setOf(state.dealer)))
        state.bids.mapTo(this) { (seat, bid) -> Fact("Bid", if (state.brokeNil(seat)) "Nil, broken" else bidWords[bid], setOf(seat)) }
        if (state.bidder == null) {
            partners.mapTo(this) { Fact("Tricks", "${state.takenForBid(it)} of ${state.bid(it)}", it) }
        }
    }

    override fun view(state: SpadesState, seat: Seat): TableView = super.view(state, seat).copy(ask = state.ask(seat))

    override fun choices(state: SpadesState, seat: Seat): List<Choice<SpadesState>> = when {
        state.tricks.over -> listOf(nextHand.together { state.dealtBy(everyone.inTurnAfter(state.dealer).first()) })
        state.bidder != null -> if (seat == state.bidder) state.bidding(seat) else emptyList()
        else -> state.tricks.choices(seat, order, { state.isBarred(it) }) { state.after(it) }
    }

    override fun premoves(state: SpadesState, seat: Seat): List<Premove> = if (state.bidder != null) emptyList() else state.tricks.premoves(seat, order)

    override fun outcome(state: SpadesState): Outcome? = state.scores.outcomeAt(state.rules[targetOption])

    override val stats: Stats<SpadesState> = Stats(
        sum("Tricks bid") { seat -> if (isHandOver) after.bids.getValue(seat) else 0 },
        tricksTaken { it.tricks },
        count("Bids missed") { seat -> isHandOver && partners.any { seat in it && after.over(it) < 0 } },
        count("Nils made") { seat -> isHandOver && after.bids[seat] == 0 && !after.brokeNil(seat) },
        count("Nils broken") { seat -> isHandOver && after.brokeNil(seat) },
        mostScored("Best hand", scores = SpadesState::scores),
        rounds = Rounds("hand", points = SpadesState::scores) { isHandOver },
    )

    private val Change<SpadesState>.isHandOver get() = starts { it.tricks.over }

    private val SpadesState.bidder: Seat? get() = if (bids.size == everyone.size) null else (listOf(tricks.leader) + everyone.inTurnAfter(tricks.leader)).first { it !in bids }

    private fun SpadesState.bidding(seat: Seat) = ((if (rules[nilOption]) 0 else 1)..HAND).map { bid -> bidding(bid).then { copy(bids = bids + (seat to bid)) } }

    internal fun bidding(bid: Int) = if (bid == 0) Move.Say("Bid nil") else Move.Say("Bid $bid", bid = Bid(bid))

    private fun isSpade(card: Card) = order.suit(card) == Suit.SPADES

    private fun SpadesState.isBarred(card: Card) = rules[breakFirst] && tricks.led == null && isSpade(card) && !tricks.isBroken(::isSpade)

    private fun SpadesState.ask(seat: Seat) = if (bidder == null && tricks.holdsBack(seat, order) { isBarred(it) }) "You can't lead a spade yet" else ""

    private fun SpadesState.dealtBy(dealer: Seat): SpadesState {
        val random = Random(seed)
        val dealt = Tricks.dealt(tricks.table, everyone, HAND, leader = everyone.inTurnAfter(dealer).first(), random)

        return copy(tricks = dealt, seed = random.nextLong(), dealer = dealer, bids = emptyMap())
    }

    private fun SpadesState.after(tricks: Tricks) = copy(tricks = tricks).run { if (tricks.over) scored() else this }

    private fun SpadesState.bid(side: Set<Seat>) = side.sumOf { bids.getValue(it) }

    private fun SpadesState.takenOnNil(side: Set<Seat>) = side.filter { bids[it] == 0 }.sumOf { tricks.taken(it) }

    /** Those that break a nil are no help to its partner. */
    private fun SpadesState.takenForBid(side: Set<Seat>) = tricks.taken(side) - takenOnNil(side)

    /** How many more tricks a side took than it bid, or with fewer, how far below none. */
    private fun SpadesState.over(side: Set<Seat>) = takenForBid(side) - bid(side)

    private fun SpadesState.bagsOf(side: Set<Seat>) = maxOf(over(side), 0) + takenOnNil(side)

    private fun SpadesState.brokeNil(seat: Seat) = bids[seat] == 0 && tricks.taken(seat) > 0

    private fun SpadesState.scored(): SpadesState {
        val collected = bags.adding { bagsOf(it) }

        val earned = scores.mapValues { (side, _) ->
            val forBid = bid(side) * (if (over(side) >= 0) 10 else -10) + bagsOf(side)
            val forNils = side.filter { bids[it] == 0 }.sumOf { if (brokeNil(it)) -NIL else NIL }
            val forBags = if (rules[bagsOption]) collected.getValue(side) / BAGS * BAGS_COST else 0

            forBid + forNils - forBags
        }

        return copy(scores = scores.adding(earned::getValue), earned = earned, bags = collected.mapValues { it.value % BAGS })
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
