package com.sqftware.gamenight.games.gofish

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.positionsInSets
import com.sqftware.gamenight.cards.positionsOf
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawsFrom
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** The seat whose turn it is asks another, [of], for a [rank]. */
data class Ask(val of: Seat, val rank: Rank)

data class GoFishState(
    val table: Table,
    val players: Int,
    val turn: Seat,
    /** What the seat whose turn it is has asked for, until it is answered. */
    val ask: Ask?,
    /** The rank the seat whose turn it is asked for in vain, while it has yet to fish for it. */
    val fishingFor: Rank?,
    val notice: Notice?,
    val rules: Rules,
)

/**
 * Go Fish: collect books, all four cards of a rank or just two. A seat asks another for a rank it holds itself, and goes again for as
 * long as it gets what it asks for. Told to go fish, it draws a card.
 */
object GoFish : CardGame<GoFishState> {
    val bookOption = RuleOption.Pick("gofish.book", "Cards in a book", choices = listOf(2, 4), default = 4)
    val goAgain = RuleOption.Switch("gofish.goAgain", "Fish what you asked for and go again", default = true)

    override val name = "Go Fish"
    override val players = 2..5
    override val options = listOf(bookOption, goAgain)
    override val inPlay = MidGame(105, deal = 2)
    override val hasHands = true

    override fun howToPlay(rules: Rules) = paragraphs(
        "Collect the most books. A book is ${if (rules[bookOption] == 4) "all four" else "two"} cards of one rank.",
        "On your turn, ask another player for a rank you hold: pick one of your cards of that rank, then choose the player. " +
            "If they have any, they give you all of them, and you go again.",
        "If they have none, go fish: draw a card from the deck. " +
            if (rules[goAgain]) "If it's the rank you asked for, you go again. If not, your turn is over." else "Then your turn is over.",
        "Books are laid face up as soon as you have them. If your hand is empty when your turn comes, you draw a card first. " +
            "When every book has been laid, the player with the most wins.",
    )

    fun hand(seat: Seat) = PileId("hand", seat)

    fun books(seat: Seat) = PileId("books", seat)

    val deck = PileId("deck")

    override fun start(players: Int, rules: Rules, seed: Long): GoFishState {
        val cards = standardDeck().shuffled(Random(seed))
        val each = if (players <= 3) 7 else 5

        return deal(cards.chunked(each).take(players), cards.drop(players * each), rules)
    }

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, deck: List<Card> = emptyList(), rules: Rules = Rules.DEFAULT): GoFishState {
        val everyone = seats(hands.size)
        val piles = buildMap {
            for (seat in everyone) {
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(books(seat), Pile(emptyList(), Faces.UP, "Laid"))
            }
            put(GoFish.deck, Pile(deck, Faces.DOWN, "Deck"))
        }
        val laid = everyone.fold(Table(piles)) { table, seat -> table.withBooksLaid(seat, rules[bookOption]) }

        return GoFishState(laid, hands.size, everyone.first(), ask = null, fishingFor = null, notice = null, rules).turnTo(everyone.first())
    }

    override fun table(state: GoFishState) = state.table

    override fun notice(state: GoFishState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun facts(state: GoFishState, seat: Seat) = seats(state.players).map { Fact("Books", state.bookCount(it).toString(), setOf(it)) }

    // Asking for a card brings whatever the other hand gives, which only the host knows
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: GoFishState, seat: Seat): TableView {
        val ask = when {
            seat != state.turn || state.ask != null || state.toAsk.isEmpty() -> ""
            state.toAsk.size == 1 -> "Pick a rank to ask for"
            else -> "Pick a rank and a player"
        }

        return super.view(state, seat).copy(ask = ask)
    }

    override fun choices(state: GoFishState, seat: Seat): List<Choice<GoFishState>> = when {
        state.ask != null -> if (seat == state.ask.of) listOf(state.answering(state.ask)) else emptyList()
        seat != state.turn -> emptyList()
        state.toAsk.isEmpty() -> listOf(Move.Flip(deck, hand(seat)).then { state.fished(seat) })
        else -> state.toAsk.flatMap { state.asks(seat, it) }
    }

    /** A book is laid once its seat has seen the cards that make it. */
    override fun onward(state: GoFishState): GoFishState? = seats(state.players).firstNotNullOfOrNull { seat ->
        val book = state.rules[bookOption]
        val laid = state.table.withBooksLaid(seat, book)

        if (laid == state.table) null else state.copy(table = laid, notice = Notice("lays a book: ${laid[books(seat)].last().rank.counted(book)}", seat)).turnTo(state.turn)
    }

    override fun outcome(state: GoFishState): Outcome? {
        val everyone = seats(state.players)

        if (state.table[deck].isNotEmpty() || everyone.any { state.table[hand(it)].isNotEmpty() }) {
            return null
        }

        return placedByHighest(state.players) { state.bookCount(it) }
    }

    override val stats: Stats<GoFishState> = Stats(
        sum("Cards taken") { seat -> if (before.turn == seat) given else 0 },
        sum("Cards given up") { seat -> if (this.seat == seat) given else 0 },
        drawsFrom(deck, "Cards fished"),
        count("Lucky catches") { seat -> moveOf(seat) is Move.Flip && before.table[deck].last().rank == before.fishingFor },
    )

    /** How many cards were given. */
    private val Change<GoFishState>.given: Int get() = before.ask?.takeIf { after.ask == null }?.let { before.held(it).size } ?: 0

    private fun GoFishState.bookCount(seat: Seat) = table[books(seat)].size / rules[bookOption]

    /** Whom the seat in turn may ask. With nobody, there is only the deck. */
    private val GoFishState.toAsk: List<Seat> get() = if (fishingFor != null) emptyList() else (seats(players) - turn).inTurnAfter(turn).filter { table[hand(it)].isNotEmpty() }

    private fun GoFishState.asks(seat: Seat, other: Seat) =
        table[hand(seat)].mapIndexed { position, card -> Move.Play(hand(seat), listOf(position), hand(other)).then { asked(seat, other, card.rank) } }

    private fun GoFishState.asked(seat: Seat, other: Seat, rank: Rank) = copy(ask = Ask(other, rank), notice = Notice("asks ${other.named} for ${rank.plural}", seat))

    /** What [ask] is for, by position in the hand of the seat asked. */
    private fun GoFishState.held(ask: Ask): List<Int> = table[hand(ask.of)].positionsOf(ask.rank)

    /** The only answer there is, since nobody lies: to give every card asked for, or to have none. */
    private fun GoFishState.answering(ask: Ask): Choice<GoFishState> {
        val given = held(ask)
        val cards = ask.rank.counted(given.size)

        return Move.Say(if (given.isEmpty()) "Go fish" else "Give $cards").then {
            val answered = copy(ask = null)

            when {
                given.isNotEmpty() -> answered.copy(table = table.move(hand(ask.of), given, hand(turn)), notice = Notice("gives up $cards", ask.of)).turnTo(turn)
                table[deck].isEmpty() -> answered.copy(notice = Notice("has $cards for ${turn.named}", ask.of)).turnTo(after(turn))
                else -> answered.copy(notice = Notice("has $cards: go fish!", ask.of), fishingFor = ask.rank)
            }
        }
    }

    private fun GoFishState.fished(seat: Seat): GoFishState {
        val rank = table[deck].last().rank
        val caught = rank == fishingFor && rules[goAgain]
        val drawn = table.moveTop(deck, 1, hand(seat))

        val said = if (caught) "fishes ${rank.counted(1)}" else "goes fishing${fishingFor?.let { " for ${it.plural}" }.orEmpty()}"

        return copy(table = drawn, fishingFor = null, notice = Notice(said, seat)).turnTo(if (caught) seat else after(seat))
    }

    private fun Table.withBooksLaid(seat: Seat, book: Int) = move(hand(seat), this[hand(seat)].positionsInSets(book), books(seat))

    private fun GoFishState.after(seat: Seat) = seats(players).inTurnAfter(seat).first()

    /** Gives [seat] the turn, or the next seat with a card to ask with. An empty hand draws one while there is a deck. */
    private fun GoFishState.turnTo(seat: Seat): GoFishState {
        val next = (listOf(seat) + seats(players).inTurnAfter(seat)).firstOrNull { table[hand(it)].isNotEmpty() || table[deck].isNotEmpty() } ?: return this
        val drawn = if (table[hand(next)].isEmpty()) 1 else 0

        return copy(turn = next, table = table.moveTop(deck, drawn, hand(next)))
    }
}
