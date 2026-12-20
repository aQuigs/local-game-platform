package com.sqftware.gamenight.games.bridge

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.cards.tricksTaken
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sheet
import com.sqftware.gamenight.table.SheetLine
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.adding
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.facts
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.mostScored
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import kotlin.random.Random

data class BridgeState(
    val tricks: Tricks,
    val rules: Rules,
    /** Feeds each shuffle and moves on with every use, so a replay shuffles the same way. */
    val seed: Long,
    val auction: Auction,
    /** How many hands have been played out. */
    val hands: Int = 0,
    val scores: Scores = none,
    /** What each side has toward its next game, and how many it has won, in a rubber. */
    val below: Scores = none,
    val games: Scores = none,
    /** What the last hand came to. */
    val gained: Int = 0,
) {
    /** Whether the deck is yet to be dealt, as when a hand that all passed has been thrown in. */
    val isUndealt: Boolean get() = tricks.table[Tricks.undealt].isNotEmpty()

    /** What is being played, once the auction is over. */
    val contract: Contract? get() = auction.contract.takeIf { auction.isOver }

    val isPassedOut: Boolean get() = auction.isOver && auction.contract == null

    val isHandOver: Boolean get() = isPassedOut || tricks.over

    /** Which hand this is, from 1. */
    val hand: Int get() = if (tricks.over) hands else hands + 1

    private companion object {
        val none = partners.associateWith { 0 }
    }
}

/** Contract bridge: partners bid for how many tricks they will take and with what trump, and one of them plays both their hands. */
object Bridge : CardGame<BridgeState> {
    val isRubber = RuleOption.Switch("bridge.rubber", "Play a rubber", default = true)

    override val name = "Bridge"
    override val players = 4..4
    override val options = listOf(isRubber)
    override val inPlay = MidGame(25, deal = 2)
    override val hasHands = true
    override val isSortedBySuit = true

    private const val HAND = 13
    private const val HANDS = 4

    override fun howToPlay(rules: Rules) = paragraphs(
        "Two against two, with partners across from each other. First comes the auction, starting with the dealer. A bid is how many tricks over six your side will take, " +
            "and which suit will be trump, if any: 2 hearts means eight tricks with hearts as trump. Each bid has to be higher than the last. " +
            "For the same number, clubs are lowest, then diamonds, hearts, spades and no trump.",
        "Or pass, or double the other side's bid to raise the stakes. They can redouble. Three passes in a row end it, and the last bid is the contract.",
        "Whoever on that side first named the trump suit is the declarer. The player to their left leads a card, and then the declarer's partner, the dummy, lays their hand face up. " +
            "The declarer plays both hands.",
        "Follow the suit that was led if you can. The highest trump wins the trick, or if there is none, the highest card of the suit led. Aces are high.",
        "Make the contract and each trick you bid scores 20 in clubs or diamonds, or 30 in hearts, spades or no trump, with 10 more for the first in no trump. " +
            "Extra tricks and bids of six or seven score a bonus. Fall short and the other side scores for every trick you're missing.",
        if (rules[isRubber]) {
            "Bid and make 100 points' worth of tricks, in one hand or several, to win a game. Then both sides start toward the next. The first side to two games gets a bonus of 500, or 700 " +
                "if the other side has none. The most points wins. A side that has won a game is vulnerable: its bonuses are bigger, and so is the cost of falling short."
        } else {
            "Play four hands, dealing one each. Bid and make 100 points' worth of tricks in one hand for a bonus of 300, or 500 if you're vulnerable. Anything less gets 50. The dealer's side is vulnerable in " +
                "the second and third hands, and both are in the fourth: bonuses are bigger, and so is the cost of falling short. The most points wins."
        },
    )

    val dealing = Move.Say("Deal")
    val layDown = Move.Say("Lay down")

    override fun start(players: Int, rules: Rules, seed: Long): BridgeState = deal(List(players) { emptyList() }, undealt = standardDeck().shuffled(Random(seed)), rules, seed)

    /** A game with hands as given and the first seat to deal, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, undealt: List<Card> = emptyList(), rules: Rules = Rules.DEFAULT, seed: Long = 0): BridgeState {
        val laid = mapOf(Tricks.laid to Pile(emptyList(), Faces.UP, "Dummy", PileLayout.ROW))

        val table = Tricks.table(hands, undealt, "Deck", laid).turned(Tricks.undealt, Faces.DOWN, PileLayout.STACK)

        return BridgeState(Tricks(table, everyone, leader = Seat(1)), rules, seed, Auction(dealer = Seat(0)))
    }

    override fun table(state: BridgeState) = state.tricks.table

    override fun teams(players: Int, rules: Rules) = teamsAcross(2, each = 2)

    override fun teams(state: BridgeState) = partners

    override fun view(state: BridgeState, seat: Seat): TableView {
        val whole = super.view(state, seat)

        // Until there is something to play, there is nothing to play to
        if (state.contract == null) {
            val sheet = if (state.isUndealt) null else state.auction.sheetFor(seat)

            return whole.copy(piles = whole.piles.filter { it.pieces.isNotEmpty() }, sheet = sheet)
        }

        val spare = listOfNotNull(Tricks.undealt, state.tricks.exposed?.let(Tricks::hand))

        return whole.copy(piles = whole.piles.filter { it.id !in spare })
    }

    /** In columns from [seat]'s on, so that the first line has blanks for those before the dealer. */
    private fun Auction.sheetFor(seat: Seat): Sheet {
        fun column(of: Seat) = (of.index - seat.index).mod(everyone.size)
        val blanks = column(dealer)

        return Sheet(
            List((blanks + calls.size) / everyone.size + 1) { line ->
                SheetLine("Round ${line + 1}", everyone.map { calls.getOrNull(line * everyone.size + column(it) - blanks)?.mark.orEmpty() })
            },
        )
    }

    /** As it is written down. */
    private val Move.Say.mark: String get() = bid?.let { "${it.count}${it.suit?.symbol ?: "NT"}" } ?: word

    override fun notice(state: BridgeState, seat: Seat): Notice? = outcome(state)?.lastWord() ?: when {
        state.isPassedOut -> Notice("Everyone passes")
        state.tricks.over -> state.handWord()
        state.tricks.winner != null -> Notice("wins the trick", state.tricks.winner)
        seat != state.actor || state.tricks.turn != state.contract?.dummy -> null
        state.tricks.exposed == null -> Notice("Lay down your hand")
        else -> Notice("Play a card from dummy")
    }

    override fun facts(state: BridgeState, seat: Seat) = buildList {
        val contract = state.contract

        if (!state.rules[isRubber]) {
            add(Fact("Hand", "${state.hand} of $HANDS"))
        }
        // A seat has not the room for both how the game stands and how the hand does
        if (contract == null || state.isHandOver) {
            addAll(state.scores.facts())
            addAll(state.below.filterValues { it > 0 }.facts("Part score"))
            partners.filter { state.isVulnerable(it) }.mapTo(this) { Fact("Vulnerable", seats = it) }
        } else {
            add(Fact("Contract", "$contract"))
            if (seat != contract.declarer) {
                add(Fact("Declarer", seats = setOf(contract.declarer)))
            }
            partners.mapTo(this) { Fact("Tricks", "${state.tricks.taken(it)}${if (contract.declarer in it) " of ${contract.level + BOOK}" else ""}", it) }
        }
        if (contract == null) {
            add(Fact("Dealer", seats = setOf(state.auction.dealer)))
        }
        if (!state.auction.isOver && !state.isUndealt) {
            add(state.standing(partners.first { seat !in it }))
        }
    }

    /** How the other side stands, for the whole table as their seats are out of sight behind the sheet. */
    private fun BridgeState.standing(them: Set<Seat>): Fact {
        val partScore = below.getValue(them)
        val words = listOfNotNull("${scores.getValue(them)}", "part score $partScore".takeIf { partScore > 0 }, "vulnerable".takeIf { isVulnerable(them) })

        return Fact("Opponents", words.joinToString())
    }

    override fun choices(state: BridgeState, seat: Seat): List<Choice<BridgeState>> {
        val contract = state.contract
        val dealer = state.nextDealer

        return when {
            dealer != null -> if (seat == dealer) listOf(dealing.then { state.dealtBy(dealer) }) else emptyList()
            seat != state.actor -> emptyList()
            contract == null -> state.auction.legal().map { call -> call.then { state.calling(it) } }
            state.tricks.turn == contract.dummy && state.tricks.exposed == null -> listOf(layDown.then { state.laidDown(contract) })
            else -> state.tricks.choices(checkNotNull(state.tricks.turn), CardOrder(contract.trump)) { state.after(it) }
        }
    }

    /** Never for the dummy, who only lays its hand down, nor for the declarer but while the seat before it plays, since otherwise it plays from the dummy first. */
    override fun premoves(state: BridgeState, seat: Seat): List<Premove> {
        val contract = state.contract

        return when {
            contract == null || seat == state.actor || seat == contract.dummy -> emptyList()
            seat == contract.declarer && state.tricks.turn != contract.dummy.left -> emptyList()
            else -> state.tricks.premoves(seat, CardOrder(contract.trump))
        }
    }

    override fun outcome(state: BridgeState): Outcome? {
        val isOver = if (state.rules[isRubber]) state.games.values.any { it == 2 } else state.hands == HANDS

        return if (isOver) state.scores.outcome() else null
    }

    override val stats: Stats<BridgeState> = Stats(
        tricksTaken { it.tricks },
        count("Contracts made") { seat -> overBid(seat)?.let { it >= 0 } },
        count("Contracts missed") { seat -> overBid(seat)?.let { it < 0 } },
        count("Doubles called") { seat -> moveOf(seat) == double },
        mostScored("Best hand", scores = BridgeState::scores),
        rounds = Rounds("hand", points = BridgeState::scores) { isPlayedOut },
    )

    private val Change<BridgeState>.isPlayedOut get() = starts { it.tricks.over }

    /** How many more tricks than it bid the side of [declarer] took, if this ends a hand that it played. */
    private fun Change<BridgeState>.overBid(declarer: Seat): Int? = if (isPlayedOut) after.contract?.takeIf { it.declarer == declarer }?.let { after.over(it) } else null

    /** Who bids or plays next: the declarer for the dummy, who only lays it down. */
    private val BridgeState.actor: Seat? get() = when (val contract = contract) {
        null -> auction.turn
        else -> if (tricks.turn == contract.dummy && tricks.exposed != null) contract.declarer else tricks.turn
    }

    private fun BridgeState.isVulnerable(side: Set<Seat>) = when {
        rules[isRubber] -> games.getValue(side) > 0
        hand == 1 -> false
        hand == HANDS -> true
        else -> auction.dealer in side
    }

    private fun BridgeState.dealtBy(dealer: Seat): BridgeState {
        val random = Random(seed)
        val dealt = Tricks.dealt(tricks.table, everyone, HAND, leader = dealer.left, random)

        return copy(tricks = dealt, seed = random.nextLong(), auction = Auction(dealer))
    }

    /** Who is to deal, if it is time to. A hand that all pass is dealt again in a game of so many, and in a rubber by the next dealer. */
    private val BridgeState.nextDealer: Seat? get() = when {
        isPassedOut && rules[isRubber] || tricks.over -> auction.dealer.left
        isUndealt -> auction.dealer
        else -> null
    }

    private fun BridgeState.calling(call: Move.Say): BridgeState {
        val called = copy(auction = auction.copy(calls = auction.calls + call))

        val contract = called.contract

        return when {
            called.isPassedOut -> called.copy(tricks = tricks.copy(table = tricks.table.gathered(Tricks.undealt)))
            contract != null -> called.copy(tricks = tricks.copy(table = tricks.table.owned(Tricks.laid, contract.dummy), leader = contract.declarer.left))
            else -> called
        }
    }

    /** With trump on the left, red and black suits by turns, and the highest of each first. */
    private fun BridgeState.laidDown(contract: Contract): BridgeState {
        val hand = tricks.table[Tricks.hand(contract.dummy)]
        val suits = listOf(Suit.SPADES, Suit.HEARTS, Suit.CLUBS, Suit.DIAMONDS)
        val trump = suits.indexOf(contract.trump).coerceAtLeast(0)
        val sorted = hand.indices.sortedWith(compareBy({ (suits.indexOf(hand[it].suit) - trump).mod(suits.size) }, { -hand[it].rank.ordinal }))

        return copy(tricks = tricks.copy(table = tricks.table.move(Tricks.hand(contract.dummy), sorted, Tricks.laid), exposed = contract.dummy).bySuit())
    }

    private fun Tricks.bySuit() = copy(table = table.spaced(Tricks.laid) { one, other -> one.suit != other.suit })

    private fun BridgeState.after(tricks: Tricks) = copy(tricks = tricks.bySuit()).run { if (tricks.over) copy(hands = hands + 1).scored(checkNotNull(contract)) else this }

    private fun BridgeState.scored(contract: Contract): BridgeState {
        val side = contract.declarer.side
        val over = over(contract)
        val isVulnerable = isVulnerable(side)

        if (over < 0) {
            return gaining(partners.first { it != side }, contract.penalty(-over, isVulnerable))
        }

        val points = contract.trickScore + contract.bonus(over, isVulnerable)

        if (!rules[isRubber]) {
            return gaining(side, points + if (contract.trickScore < GAME) 50 else if (isVulnerable) 500 else 300)
        }

        val toward = below.adding(side, contract.trickScore)
        if (toward.getValue(side) < GAME) {
            return gaining(side, points).copy(below = toward)
        }

        val won = games.adding(side, 1)
        val forRubber = if (won.getValue(side) < 2) 0 else if (won.values.sum() == 2) 700 else 500

        return gaining(side, points + forRubber).copy(below = below.mapValues { 0 }, games = won)
    }

    private fun BridgeState.gaining(side: Set<Seat>, points: Int) = copy(scores = scores.adding(side, points), gained = points)

    private fun Scores.adding(to: Set<Seat>, points: Int) = adding { if (it == to) points else 0 }

    /** How many more tricks than it bid the declarer's side took. */
    private fun BridgeState.over(contract: Contract) = tricks.taken(contract.declarer.side) - contract.level - BOOK

    private fun BridgeState.handWord(): Notice {
        val contract = checkNotNull(contract)
        val over = over(contract)
        val isGame = rules[isRubber] && below.getValue(contract.declarer.side) == 0
        val word = when {
            over < 0 -> "goes down ${-over}: $gained points for the other side"
            else -> "makes $contract${if (over > 0) " with $over over" else ""}: $gained points${if (isGame) " and a game" else ""}"
        }

        return Notice(word, contract.declarer)
    }
}
