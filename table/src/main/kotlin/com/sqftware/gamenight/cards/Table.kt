package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.filledPlaces
import kotlin.random.Random

enum class Faces {
    UP,

    /** Seen by the seat the pile belongs to, as with a hand. */
    OWNER,
    DOWN,
}

typealias Pile = PileOf<Card>

typealias Table = TableOf<Card>

/**
 * [cards] run from the bottom to the top. One that leaves a row that [keepsGaps] leaves its place empty, where in any other pile
 * the rest close up. Those [shownTo] see it whatever its [faces], as whoever asked to see a hand does.
 */
data class PileOf<C : Piece>(
    val cards: List<C>,
    val faces: Faces,
    val label: String,
    val layout: PileLayout = PileLayout.STACK,
    val place: PilePlace = PilePlace.AtSeat,
    val keepsGaps: Boolean = false,
    val gaps: Set<Int> = emptySet(),
    val kind: PieceKind = PieceKind.CARD,
    val shownTo: Set<Seat> = emptySet(),
) {
    init {
        require(!keepsGaps || layout == PileLayout.ROW) { "$label is no row, so it has no places to keep" }
    }

    fun without(positions: List<Int>): PileOf<C> {
        val left = cards.filterIndexed { position, _ -> position !in positions }
        val places = filledPlaces(cards.size, gaps)

        return copy(cards = left, gaps = if (keepsGaps && left.isNotEmpty()) gaps + positions.map { places[it] } else emptySet())
    }
}

/**
 * Every card in a game and where it lies. A game lays out the piles once, with spares for any it starts in play, as Rummy
 * does melds, which its view leaves out while they are empty. After that cards only move between them or are
 * turned over where they lie, so none can be made or lost, and what a seat sees follows from each pile's [Faces] alone.
 */
data class TableOf<C : Piece>(private val piles: Map<PileId, PileOf<C>>) {
    val ids: Set<PileId> get() = piles.keys

    val cards: List<C> get() = piles.values.flatMap { it.cards }

    operator fun get(id: PileId): List<C> = pile(id).cards

    /** Takes the cards at [positions] in [from] and lays them on [to] one at a time in the order given, so the last ends on top. */
    fun move(from: PileId, positions: List<Int>, to: PileId): TableOf<C> = moved(from, positions, to) { held, moved -> held + moved }

    /** Takes the cards at [positions] in [from] and slides them under [to] one at a time in the order given, so the last ends at the bottom. */
    fun moveUnder(from: PileId, positions: List<Int>, to: PileId): TableOf<C> = moved(from, positions, to) { held, moved -> moved.reversed() + held }

    private fun moved(from: PileId, positions: List<Int>, to: PileId, joined: (held: List<C>, moved: List<C>) -> List<C>): TableOf<C> {
        require(from != to) { "$from cannot be moved onto itself" }
        require(positions.distinct().size == positions.size) { "$positions names a card of $from twice" }

        val source = pile(from)
        val target = pile(to)
        val moved = positions.map { source.cards[it] }

        return TableOf(piles + (from to source.without(positions)) + (to to target.copy(cards = joined(target.cards, moved))))
    }

    /** Turns the top [count] cards of [from] onto [to] one at a time, so the card that was on top ends lowest of them. */
    fun moveTop(from: PileId, count: Int, to: PileId): TableOf<C> {
        val held = this[from].size
        require(count in 0..held) { "$from holds $held cards, so $count cannot be turned" }

        return move(from, (held - 1 downTo held - count).toList(), to)
    }

    fun swap(swap: Move.Swap): TableOf<C> = with(swap) {
        val one = pile(from)
        val another = pile(with)
        fun PileOf<C>.holding(card: C, at: Int) = copy(cards = cards.toMutableList().also { it[at] = card })

        TableOf(piles + (from to one.holding(another.cards[other], position)) + (with to another.holding(one.cards[position], other)))
    }

    fun moveAll(from: PileId, to: PileId): TableOf<C> = move(from, this[from].indices.toList(), to)

    /** Turns [from] over and puts it under [to], so that its cards come up again in the order they were laid on it. */
    fun moveAllUnder(from: PileId, to: PileId): TableOf<C> = moveUnder(from, this[from].indices.toList(), to)

    fun shuffle(id: PileId, random: Random): TableOf<C> = TableOf(piles + (id to pile(id).copy(cards = this[id].shuffled(random))))

    /** Every card on the table squared up in [into], as before a game deals again. */
    fun gathered(into: PileId): TableOf<C> = (ids - into).fold(this) { table, id -> table.moveAll(id, into) }

    /** Deals [each] cards off the top of [from] to every pile of [to], one at a time and in turn. */
    fun dealt(from: PileId, to: List<PileId>, each: Int): TableOf<C> =
        (1..each).fold(this) { round, _ -> to.fold(round) { table, pile -> table.moveTop(from, 1, pile) } }

    /** Turns [id] over where it lies, so that it shows its cards to [faces] from now on, laid out as a [layout]. */
    fun turned(id: PileId, faces: Faces, layout: PileLayout = pile(id).layout): TableOf<C> = TableOf(piles + (id to pile(id).copy(faces = faces, layout = layout)))

    fun faces(id: PileId): Faces = pile(id).faces

    /** Shows [id] to [seats] too, and from now on to no others. */
    fun shown(id: PileId, seats: Set<Seat>): TableOf<C> = TableOf(piles + (id to pile(id).copy(shownTo = seats)))

    /** The piles as [seat] sees them, with so much staked on each. */
    fun viewFor(seat: Seat, stakes: Map<PileId, Int> = emptyMap()): List<PileView> = piles.map { (id, pile) ->
        val shown = pile.faces == Faces.UP || (pile.faces == Faces.OWNER && id.seat == seat) || seat in pile.shownTo
        // Another seat's hand is drawn as a few backs, until its cards are there to read
        val layout = if (shown && id.seat != null && id.seat != seat && pile.layout == PileLayout.SPREAD) PileLayout.ROW else pile.layout

        PileView(id, pile.label, layout, if (shown) pile.cards else pile.cards.map { null }, pile.place, pile.gaps, chips(stakes[id] ?: 0), pile.kind)
    }

    private fun pile(id: PileId) = piles[id] ?: throw IllegalArgumentException("No pile $id on the table, only ${piles.keys}")
}
