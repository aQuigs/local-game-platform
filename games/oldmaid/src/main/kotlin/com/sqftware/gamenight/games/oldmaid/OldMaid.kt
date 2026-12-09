package com.sqftware.gamenight.games.oldmaid

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.dealtOut
import com.sqftware.gamenight.cards.positionsInSets
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.cards.twoJokers
import com.sqftware.gamenight.platform.Choice
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.inTurnAfter
import com.sqftware.gamenight.platform.seats
import com.sqftware.gamenight.platform.then
import kotlin.random.Random

data class OldMaidState(
    val table: Table,
    val players: Int,
    /** Picks the next card to be taken, and moves on with every use, so a replay takes the same cards. */
    val seed: Long,
    val turn: Seat,
    /** The seats with no card left, first out first; seats the deal itself left with none share an entry. */
    val out: List<Set<Seat>>,
    val notice: Notice?,
    val rules: Rules,
)

/**
 * Old Maid: pairs leave the game, and one queen, or a joker, has no partner. Each seat in turn takes an unseen card from the seat
 * before it, and the one left holding that card loses.
 */
object OldMaid : CardGame<OldMaidState> {
    val joker = RuleOption.Switch("oldmaid.joker", "The Old Maid is a joker", default = false)
    val colors = RuleOption.Switch("oldmaid.colors", "Pairs match in color", default = false)

    override val name = "Old Maid"
    override val players = 2..5
    override val options = listOf(joker, colors)
    override val hasHands = true

    /** With one queen gone, the last of the other three can never be paired. */
    internal fun packFor(rules: Rules) = if (rules[joker]) standardDeck() + twoJokers.last() else standardDeck() - Card(Rank.QUEEN, Suit.CLUBS)

    override fun howToPlay(rules: Rules) = listOf(
        "Don't be left with the Old Maid. " +
            if (rules[joker]) "It's a joker, which nothing pairs with." else "One queen is taken out of the pack, so one of the other three can never be paired.",
        "All the cards are dealt out. Two cards of the same rank${if (rules[colors]) " and color" else ""} are a pair, and pairs go face up in the middle as soon as you have them.",
        "On your turn, take a card from the hand of the player before you, without seeing which. If it makes a pair, the pair goes too.",
        "Once your hand is empty, you're safe. The player left holding the ${if (rules[joker]) "joker" else "last queen"} is the Old Maid and loses.",
    )

    fun hand(seat: Seat) = PileId("hand", seat)

    val pairs = PileId("pairs")

    override fun start(players: Int, rules: Rules, seed: Long): OldMaidState {
        val random = Random(seed)

        return deal(packFor(rules).shuffled(random).dealtOut(players), random.nextLong(), rules)
    }

    /** A game from hands as given, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, seed: Long = 0, rules: Rules = Rules.DEFAULT): OldMaidState {
        val everyone = seats(hands.size)
        val piles = buildMap {
            for (seat in everyone) {
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
            }
            put(pairs, Pile(emptyList(), Faces.UP, "Pairs"))
        }
        val laid = everyone.fold(Table(piles)) { table, seat -> table.withPairsLaid(seat, rules) }

        // The last seat is the one before the first
        return OldMaidState(laid, hands.size, seed, turn = everyone.last(), out = emptyList(), notice = null, rules)
            .withEmptyHandsOut()
            .turnPassed()
    }

    override fun table(state: OldMaidState) = state.table

    override fun notice(state: OldMaidState, seat: Seat) = outcome(state)?.let { Notice("is the Old Maid", it.places.last().single()) } ?: state.notice

    override fun choices(state: OldMaidState, seat: Seat): List<Choice<OldMaidState>> =
        if (seat == state.turn) listOf(CardMove.Flip(hand(state.before(seat)), hand(seat)).then { state.taking(it) }) else emptyList()

    /** A pair is laid once its seat has seen the card that makes it. */
    override fun onward(state: OldMaidState): OldMaidState? {
        val laid = state.table.withPairsLaid(state.turn, state.rules)
        if (laid == state.table) return null

        return state.copy(table = laid, notice = Notice("lays ${laid[pairs].last().rank.counted(2)}", state.turn)).withEmptyHandsOut().turnPassed()
    }

    override fun outcome(state: OldMaidState): Outcome? {
        val holding = state.holding

        return if (holding.size > 1 || state.hasPair) null else Outcome(state.out + listOf(holding))
    }

    private fun OldMaidState.taking(flip: CardMove.Flip): OldMaidState {
        val random = Random(seed)
        val position = table[flip.from].indices.random(random)
        val taken = copy(table = table.move(flip.from, listOf(position), flip.to), seed = random.nextLong(), notice = Notice("takes a card", turn)).withEmptyHandsOut()

        return if (taken.hasPair) taken else taken.turnPassed()
    }

    private val OldMaidState.hasPair get() = table.withPairsLaid(turn, rules) != table

    private val OldMaidState.holding: Set<Seat> get() = seats(players).toSet() - out.flatten().toSet()

    private fun OldMaidState.before(seat: Seat) = (holding - seat).inTurnAfter(seat).last()

    private fun OldMaidState.turnPassed() = copy(turn = holding.inTurnAfter(turn).first())

    private fun OldMaidState.withEmptyHandsOut(): OldMaidState {
        val empty = holding.filterTo(mutableSetOf()) { table[hand(it)].isEmpty() }

        return if (empty.isEmpty()) this else copy(out = out + listOf(empty))
    }

    private fun Table.withPairsLaid(seat: Seat, rules: Rules): Table {
        val paired = this[hand(seat)].positionsInSets(2) { it.rank to (rules[colors] && it.suit.isRed) }

        return move(hand(seat), paired, pairs)
    }
}
