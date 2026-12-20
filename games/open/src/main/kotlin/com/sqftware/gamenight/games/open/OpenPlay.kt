package com.sqftware.gamenight.games.open

import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.drawsFrom
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random

data class OpenState(
    val table: Table,
    val players: Int,
    /** Feeds the next shuffle. */
    val seed: Long,
    val ended: Boolean,
    /** What was done last, since with no turns nothing else tells who did it. */
    val notice: Notice?,
    /** Who has asked to end the game, and is yet to say that it was no slip of the finger. */
    val ending: Set<Seat> = emptySet(),
)

/** Open Table: a deck and somewhere to put cards, with no rules and no turns, for any game the players know and the app does not. */
object OpenPlay : CardGame<OpenState> {
    val decks = RuleOption.Pick("open.decks", "Decks", choices = listOf(1, 2, 3), default = 1)
    val jokers = RuleOption.Switch("open.jokers", "Jokers", default = false)

    override val name = "Open Table"
    override val players = 1..5
    override val options = listOf(decks, jokers)
    override val inPlay = MidGame(10, deal = 1)
    override val hasHands = true
    override val takesTurns = false

    override fun howToPlay(rules: Rules) = paragraphs(
        "Play any card game you know, with ${listOf("a deck", "two decks", "three decks")[rules[decks] - 1]}${if (rules[jokers]) " and the jokers" else ""}. " +
            "The app keeps the cards and you keep the rules: nobody has a turn, and anyone can do anything at any time.",
        "Touch the deck to draw a card. Pick a card from your hand, then choose where it goes: on the table, face up in front of you, " +
            "face down on the cards you keep, back on the deck, or to another player.",
        "Pick a card from the table, or one you have laid in front of you, to put it in your hand. You can also take everything on the table, " +
            "to your hand or to the cards you keep.",
        "Use the buttons to turn a card from the deck onto the table, deal to everyone, or gather all the cards and shuffle them. " +
            "When you're done, end the game. Nobody wins or loses: that's up to you.",
    )

    private val gather = Move.Say("Gather and shuffle")

    val deck = PileId("deck")

    /** The cards face up in the middle, which are anyone's to take. */
    val middle = PileId("middle")

    fun hand(seat: Seat) = PileId("hand", seat)

    fun laid(seat: Seat) = PileId("laid", seat)

    fun kept(seat: Seat) = PileId("kept", seat)

    override fun start(players: Int, rules: Rules, seed: Long): OpenState {
        val random = Random(seed)

        return deal(List(players) { emptyList() }, pack(rules[decks], rules[jokers]).shuffled(random), random.nextLong())
    }

    /** A table with hands as given, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, deck: List<Card>, seed: Long = 0): OpenState {
        val piles = buildMap {
            hands.forEachIndexed { index, cards ->
                put(hand(Seat(index)), Pile(cards, Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(laid(Seat(index)), Pile(emptyList(), Faces.UP, "Laid", PileLayout.ROW))
                put(kept(Seat(index)), Pile(emptyList(), Faces.DOWN, "Kept"))
            }
            put(OpenPlay.deck, Pile(deck, Faces.DOWN, "Deck"))
            put(middle, Pile(emptyList(), Faces.UP, "Table", PileLayout.ROW))
        }

        return OpenState(Table(piles), hands.size, seed, ended = false, notice = null)
    }

    override fun table(state: OpenState) = state.table

    override fun notice(state: OpenState, seat: Seat) = state.notice

    // A card goes face down on the deck, a kept pile or someone else's hand
    override fun showsAtOnce(move: Move, view: TableView) = !(move is Move.Play && (move.to == deck || move.to.seat?.let(::kept) == move.to || move.to.seat?.let(::hand) == move.to && move.from.seat?.let(::hand) == move.from))

    // Asked of its seat alone, as the others play on meanwhile, and whoever watches is told of it no more than they are
    override fun view(state: OpenState, seat: Seat) = super.view(state, seat).copy(ask = if (seat in state.ending) "End the game for everyone?" else "")

    /** What is told of a card names it only where everyone sees it. */
    override fun choices(state: OpenState, seat: Seat): List<Choice<OpenState>> = buildList {
        if (seat in state.ending) {
            add(Move.Say("Yes, end it").then { state.copy(ended = true, ending = emptySet(), notice = Notice("ends the game", seat)) })
            add(Move.Say("Keep playing").then { state.copy(ending = state.ending - seat) })
            return@buildList
        }

        val table = state.table
        val held = hand(seat)

        fun doing(told: String, to: Table) = state.copy(table = to, notice = Notice(told, seat))

        fun plays(from: PileId, to: PileId, told: (Card) -> String) = table[from].mapIndexedTo(this) { position, card ->
            Move.Play(from, listOf(position), to).then { doing(told(card), table.move(from, listOf(position), to)) }
        }

        plays(held, middle) { "plays $it" }
        plays(held, laid(seat)) { "lays $it" }
        plays(held, kept(seat)) { "keeps a card" }
        plays(held, deck) { "puts a card on the deck" }
        (seats(state.players) - seat).forEach { other -> plays(held, hand(other)) { "gives a card away" } }
        listOf(middle, laid(seat)).forEach { from -> plays(from, held) { "picks up $it" } }

        if (table[middle].isNotEmpty()) {
            add(Move.Take(middle, held).then { doing("takes the table", table.moveAll(middle, held)) })
            // A word, since a pile taken to two places would be offered twice by the one name
            add(Move.Say("Keep table").then { doing("keeps the table", table.moveAll(middle, kept(seat))) })
        }

        if (table[deck].isNotEmpty()) {
            add(Move.Flip(deck, held).then { doing("draws a card", table.moveTop(deck, 1, held)) })
            add(Move.Say("Turn a card").then { doing("turns ${table[deck].last()}", table.moveTop(deck, 1, middle)) })
            listOf(1, 5, 7).mapTo(this) { each -> Move.Say("Deal $each each").then { doing("deals $each each", state.dealt(by = seat, each)) } }
        }
        add(gather.then { state.gathered().copy(notice = Notice("gathers and shuffles", seat)) })
        add(Move.Say("End game").then { state.copy(ending = state.ending + seat) })
    }

    override fun outcome(state: OpenState): Outcome? = if (state.ended) drawn(state.players) else null

    override val stats: Stats<OpenState> = Stats(
        drawsFrom(deck, "Cards drawn"),
        count("Cards played") { seat -> (moveOf(seat) as? Move.Play)?.to in listOf(middle, laid(seat)) },
        sum("Cards picked up") { seat -> if (this.seat == seat) pickedUp(hand(seat)) else 0 },
        totals = listOf(Total("shuffle") { if (move == gather) 1 else 0 }),
    )

    private fun Change<OpenState>.pickedUp(to: PileId) = when (val move = move) {
        is Move.Play if move.to == to -> 1
        is Move.Take if move.to == to -> before.table[move.from].size
        else -> 0
    }

    private fun OpenState.gathered(): OpenState {
        val random = Random(seed)

        return copy(table = table.gathered(deck).shuffle(deck, random), seed = random.nextLong())
    }

    /** One card at a time, starting after the seat that deals, until everyone has [each] or the deck runs out. */
    private fun OpenState.dealt(by: Seat, each: Int): Table {
        val cards = 1..minOf(each * players, table[deck].size)

        return cards.fold(table) { dealt, card -> dealt.moveTop(deck, 1, hand(Seat((by.index + card) % players))) }
    }
}
