package com.sqftware.gamenight.games.oldmaid

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.positionsInSets
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.cards.twoJokers
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.ORDINALS
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.dealtOut
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonByGoingOut
import kotlin.random.Random

data class OldMaidState(
    val table: Table,
    val players: Int,
    /** Picks the next card to be taken, or shuffles the hand it is taken from, and moves on with every use, so a replay takes the same cards. */
    val seed: Long,
    val turn: Seat,
    /** The seats with no card left, first out first; seats the deal itself left with none share an entry. */
    val out: List<Set<Seat>>,
    val notice: Notice?,
    val rules: Rules,
    /** Whether the seat in turn has chosen its card, which is then seen to reach its hand before that is shuffled for the next. */
    val hasChosen: Boolean = false,
)

/**
 * Old Maid: pairs leave the game, and one queen, or a joker, has no partner. Each seat in turn takes an unseen card from the seat
 * before it, and the one left holding that card loses.
 */
object OldMaid : CardGame<OldMaidState> {
    val joker = RuleOption.Switch("oldmaid.joker", "The Old Maid is a joker", default = false)
    val colors = RuleOption.Switch("oldmaid.colors", "Pairs match in color", default = false)
    val chooseOption = RuleOption.Switch("oldmaid.choose", "Choose which card to take", default = false)

    override val name = "Old Maid"
    override val players = 2..5
    override val options = listOf(joker, colors, chooseOption)
    override val inPlay = MidGame(10, deal = 2)
    override val hasHands = true

    /** With one queen gone, the last of the other three can never be paired. */
    internal fun packFor(rules: Rules) = if (rules[joker]) standardDeck() + twoJokers.last() else standardDeck() - Card(Rank.QUEEN, Suit.CLUBS)

    /** The hand that a seat chooses from, whosever it is. */
    internal val offered = PileId("offered")

    override fun howToPlay(rules: Rules) = paragraphs(
        "Don't be left with the Old Maid. " +
            if (rules[joker]) "It's a joker, which nothing pairs with." else "One queen is taken out of the pack, so one of the other three can never be paired.",
        "All the cards are dealt out. Two cards of the same rank${if (rules[colors]) " and color" else ""} are a pair, and pairs go face up in the middle as soon as you have them.",
        "On your turn, ${if (rules[chooseOption]) "choose a card from the hand of the player before you, which you see only the backs of" else "take a card from the hand of the player before you, without seeing which"}. If it makes a pair, the pair goes too.",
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

    /** Once a seat may choose, it sees the hand that is held out to it as [offered], with the whole width of the table to choose from. */
    override fun view(state: OldMaidState, seat: Seat): TableView {
        val seen = super.view(state, seat)
        val isChoosing = state.rules[chooseOption] && seat == state.turn && outcome(state) == null && onward(state) == null
        if (!isChoosing) return seen

        val owner = state.before(seat)

        return seen.copy(piles = seen.piles.map { if (it.id == hand(owner)) it.copy(id = offered, layout = PileLayout.ROW, place = PilePlace.Owned(owner)) else it })
    }

    override fun choices(state: OldMaidState, seat: Seat): List<Choice<OldMaidState>> {
        if (seat != state.turn) return emptyList()

        val from = hand(state.before(seat))

        return if (state.rules[chooseOption]) {
            state.table[from].indices.map { at -> Move.Play(offered, listOf(at), hand(seat), word = "Take").then { state.taking(from, at).copy(hasChosen = true) } }
        } else {
            listOf(Move.Flip(from, hand(seat)).then { state.takingAny(from) })
        }
    }

    /** A pair is laid once its seat has seen the card that makes it. */
    override fun onward(state: OldMaidState): OldMaidState? {
        val laid = state.table.withPairsLaid(state.turn, state.rules)
        if (laid == state.table) return if (state.hasChosen) state.turnPassed() else null

        return state.copy(table = laid, notice = Notice("lays ${laid[pairs].last().rank.counted(2)}", state.turn)).withEmptyHandsOut().turnPassed()
    }

    override fun outcome(state: OldMaidState): Outcome? {
        val holding = state.holding

        return if (holding.size > 1 || state.hasPair) null else wonByGoingOut(state.players, state.out)
    }

    override val stats: Stats<OldMaidState> = Stats(
        count("Pairs made") { seat -> before.turn == seat && after.table[pairs].size > before.table[pairs].size },
        count("Old Maid taken") { seat -> after.oldMaid.let { it in after.table[hand(seat)] && it !in before.table[hand(seat)] } },
        count("Old Maid passed on") { seat -> after.oldMaid.let { it in before.table[hand(seat)] && it !in after.table[hand(seat)] } },
    )

    /** The card that can have no partner, from when no other could be left over in its place. */
    private val OldMaidState.oldMaid: Card? get() = seats(players).flatMap { table[hand(it)] }.groupBy { rules.pairedBy(it) }.values.singleOrNull { it.size == 1 }?.single()

    /** What two cards have to share to be a pair. */
    private fun Rules.pairedBy(card: Card) = card.rank to (this[colors] && card.suit.isRed)

    private fun OldMaidState.takingAny(from: PileId): OldMaidState {
        val random = Random(seed)
        val position = table[from].indices.random(random)

        return copy(seed = random.nextLong()).taking(from, position)
    }

    private fun OldMaidState.taking(from: PileId, position: Int): OldMaidState {
        val taken = copy(table = table.move(from, listOf(position), hand(turn)), notice = Notice("takes a card", turn)).withEmptyHandsOut()

        return if (taken.hasPair || rules[chooseOption]) taken else taken.turnPassed()
    }

    private val OldMaidState.hasPair get() = table.withPairsLaid(turn, rules) != table

    private val OldMaidState.holding: Set<Seat> get() = seats(players).toSet() - out.flatten().toSet()

    private fun OldMaidState.before(seat: Seat) = (holding - seat).inTurnAfter(seat).last()

    /** A hand to choose from is shuffled first, or the next seat would know where the last card taken lies. */
    private fun OldMaidState.turnPassed(): OldMaidState {
        val next = holding.inTurnAfter(turn).first()
        if (!rules[chooseOption] || holding.size < 2) return copy(turn = next)

        val random = Random(seed)

        return copy(table = table.shuffle(hand(before(next)), random), seed = random.nextLong(), turn = next, hasChosen = false)
    }

    private fun OldMaidState.withEmptyHandsOut(): OldMaidState {
        val empty = holding.filterTo(mutableSetOf()) { table[hand(it)].isEmpty() }
        if (empty.isEmpty()) return this

        val said = empty.singleOrNull()?.let { Notice("is out ${ORDINALS[players - holding.size]}!", it, Sound.CHEER) }

        return copy(out = out + listOf(empty), notice = said ?: notice)
    }

    private fun Table.withPairsLaid(seat: Seat, rules: Rules): Table {
        val paired = this[hand(seat)].positionsInSets(2) { rules.pairedBy(it) }

        return move(hand(seat), paired, pairs)
    }
}
