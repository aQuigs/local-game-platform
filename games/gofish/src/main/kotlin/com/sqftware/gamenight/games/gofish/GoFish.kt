package com.sqftware.gamenight.games.gofish

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGame
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Fact
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.Pile
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.Rank
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.lastWord
import com.sqftware.gamenight.cards.placedByHighest
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.inTurnAfter
import com.sqftware.gamenight.platform.seats
import kotlin.random.Random

data class GoFishState(
    val table: Table,
    val players: Int,
    val turn: Seat,
    /** The rank the seat whose turn it is asked for in vain, while it has yet to fish for it. */
    val fishingFor: Rank?,
    val notice: Notice?,
)

/**
 * Go Fish: collect books, all four cards of a rank. A seat asks another for a rank it holds itself, and goes again for as
 * long as it gets what it asks for. Told to go fish, it draws a card.
 */
object GoFish : CardGame<GoFishState> {
    override val name = "Go Fish"
    override val players = 2..5
    override val options = emptyList<RuleOption<*>>()
    override val hasHands = true

    private const val BOOK = 4

    override fun howToPlay(rules: Rules) = listOf(
        "Collect the most books. A book is all four cards of one rank.",
        "On your turn, ask another player for a rank you hold: pick one of your cards of that rank, then choose the player. " +
            "If they have any, they give you all of them, and you go again.",
        "If they have none, go fish: draw a card from the deck. If it's the rank you asked for, you go again. " +
            "If not, your turn is over.",
        "Books are laid face up as soon as you have them. If your hand is empty when your turn comes, you draw a card first. " +
            "When every book has been laid, the player with the most wins.",
    )

    fun hand(seat: Seat) = PileId("hand", seat)

    fun books(seat: Seat) = PileId("books", seat)

    val deck = PileId("deck")

    override fun start(players: Int, rules: Rules, seed: Long): GoFishState {
        val cards = standardDeck().shuffled(Random(seed))
        val each = if (players <= 3) 7 else 5

        return deal(cards.chunked(each).take(players), cards.drop(players * each))
    }

    /** A game from cards as given, bottom card first, for [start] and for tests that need to know every card. */
    internal fun deal(hands: List<List<Card>>, deck: List<Card> = emptyList()): GoFishState {
        val everyone = seats(hands.size)
        val piles = buildMap {
            for (seat in everyone) {
                put(hand(seat), Pile(hands[seat.index], Faces.OWNER, "Hand", PileLayout.SPREAD))
                put(books(seat), Pile(emptyList(), Faces.UP, "Laid"))
            }
            put(GoFish.deck, Pile(deck, Faces.DOWN, "Deck"))
        }
        val laid = everyone.fold(Table(piles)) { table, seat -> table.withBooksLaid(seat) }

        return GoFishState(laid, hands.size, everyone.first(), fishingFor = null, notice = null).turnTo(everyone.first())
    }

    override fun table(state: GoFishState) = state.table

    override fun notice(state: GoFishState, seat: Seat) = outcome(state)?.lastWord() ?: state.notice

    override fun facts(state: GoFishState, seat: Seat) = seats(state.players).map { Fact("Books", state.bookCount(it).toString(), setOf(it)) }

    override fun legalMoves(state: GoFishState, seat: Seat): List<CardMove> {
        if (seat != state.turn || outcome(state) != null) {
            return emptyList()
        }

        val toAsk = (seats(state.players) - seat).inTurnAfter(seat).filter { state.table[hand(it)].isNotEmpty() }

        // With nobody to ask, there is only the deck
        return if (state.fishingFor != null || toAsk.isEmpty()) {
            listOf(CardMove.Flip(deck, hand(seat)))
        } else {
            toAsk.flatMap { asked -> state.table[hand(seat)].indices.map { CardMove.Play(hand(seat), listOf(it), hand(asked)) } }
        }
    }

    override fun play(state: GoFishState, seat: Seat, move: CardMove): GoFishState = when (move) {
        is CardMove.Play -> state.asked(seat, checkNotNull(move.to.seat), state.table[move.from][move.positions.single()].rank)
        is CardMove.Flip -> state.fished(seat)
        is CardMove.Take, is CardMove.Say -> throw IllegalArgumentException("Go Fish has no $move")
    }

    override fun outcome(state: GoFishState): Outcome? {
        val everyone = seats(state.players)

        if (state.table[deck].isNotEmpty() || everyone.any { state.table[hand(it)].isNotEmpty() }) {
            return null
        }

        return placedByHighest(state.players) { state.bookCount(it) }
    }

    private fun GoFishState.bookCount(seat: Seat) = table[books(seat)].size / BOOK

    private fun GoFishState.asked(seat: Seat, other: Seat, rank: Rank): GoFishState {
        val given = table[hand(other)].indices.filter { table[hand(other)][it].rank == rank }

        return when {
            given.isNotEmpty() -> gained(seat, rank, table.move(hand(other), given, hand(seat)), "gets ${rank.counted(given.size)}").turnTo(seat)
            table[deck].isEmpty() -> copy(notice = Notice("has ${rank.counted(0)}", other)).turnTo(after(seat))
            else -> copy(notice = Notice("has ${rank.counted(0)}: go fish!", other), fishingFor = rank)
        }
    }

    private fun GoFishState.fished(seat: Seat): GoFishState {
        val rank = table[deck].last().rank
        val caught = rank == fishingFor
        val drawn = copy(fishingFor = null).gained(seat, rank, table.moveTop(deck, 1, hand(seat)), if (caught) "fishes ${rank.counted(1)}" else "goes fishing")

        return drawn.turnTo(if (caught) seat else after(seat))
    }

    /** [seat] has gained cards of [rank], which leaves the table [now]. A book it makes of them is news before how it [did] so. */
    private fun GoFishState.gained(seat: Seat, rank: Rank, now: Table, did: String): GoFishState {
        val laid = now.withBooksLaid(seat)

        return copy(table = laid, notice = Notice(if (laid == now) did else "lays a book: ${rank.counted(BOOK)}", seat))
    }

    private fun Table.withBooksLaid(seat: Seat): Table {
        val held = this[hand(seat)]
        val inBooks = held.indices.groupBy { held[it].rank }.values.filter { it.size == BOOK }.flatten()

        return move(hand(seat), inBooks, books(seat))
    }

    private fun GoFishState.after(seat: Seat) = seats(players).inTurnAfter(seat).first()

    /** Gives [seat] the turn, or the next seat with a card to ask with. An empty hand draws one while there is a deck. */
    private fun GoFishState.turnTo(seat: Seat): GoFishState {
        val next = (listOf(seat) + seats(players).inTurnAfter(seat)).firstOrNull { table[hand(it)].isNotEmpty() || table[deck].isNotEmpty() } ?: return this
        val drawn = if (table[hand(next)].isEmpty()) 1 else 0

        return copy(turn = next, table = table.moveTop(deck, drawn, hand(next)))
    }
}
