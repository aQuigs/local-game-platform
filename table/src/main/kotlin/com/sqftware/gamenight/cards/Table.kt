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
import kotlinx.serialization.Serializable

enum class Faces {
    UP,

    /** Seen by the seat the pile belongs to, as with a hand. */
    OWNER,

    /** Seen by every seat but that one, as with a card held to its forehead. */
    OTHERS,

    /** Face down but for the top card, which every seat sees. */
    TOP,
    DOWN,
}

typealias Pile = PileOf<Card>

typealias Table = TableOf<Card>

/** [cards] run from the bottom to the top. One that leaves a row that [keepsGaps] leaves its place empty, where in any other pile the rest close up. [peekers] may look at cards that lie face down. Whoever sees the rest, nobody sees those at the [covered] positions. */
@Serializable
data class PileOf<C : Piece>(
    val cards: List<C>,
    val faces: Faces,
    val label: String,
    val layout: PileLayout = PileLayout.STACK,
    val place: PilePlace = PilePlace.AtSeat,
    val keepsGaps: Boolean = false,
    val gaps: Set<Int> = emptySet(),
    val kind: PieceKind = PieceKind.CARD,
    val peekers: Set<Seat> = emptySet(),
    val covered: Set<Int> = emptySet(),
) {
    init {
        require(!keepsGaps || layout == PileLayout.ROW) { "$label is no row, so it has no places to keep" }
    }

    fun without(positions: List<Int>): PileOf<C> {
        val left = cards.filterIndexed { position, _ -> position !in positions }
        val places = filledPlaces(cards.size, gaps)

        return copy(
            cards = left,
            gaps = if (keepsGaps && left.isNotEmpty()) gaps + positions.map { places[it] } else emptySet(),
            covered = (covered - positions.toSet()).mapTo(mutableSetOf()) { at -> at - positions.count { it < at } },
        )
    }
}

/**
 * Every card in a game and where it lies. A game lays out the piles once, with spares for any it starts in play, as Rummy
 * does melds, which its view leaves out while they are empty. After that cards only move between them or are
 * turned over where they lie, so none can be made or lost, and what a seat sees follows from each pile's [Faces], peekers and covered cards alone.
 */
@Serializable
data class TableOf<C : Piece>(private val piles: Map<PileId, PileOf<C>>) {
    val ids: Set<PileId> get() = piles.keys

    val cards: List<C> get() = piles.values.flatMap { it.cards }

    operator fun get(id: PileId): List<C> = pile(id).cards

    /** Takes the cards at [positions] in [from] and lays them on [to] one at a time in the order given, so the last ends on top. */
    fun move(from: PileId, positions: List<Int>, to: PileId): TableOf<C> = moved(from, positions, to) { copy(cards = cards + it) }

    /** Takes the cards at [positions] in [from] and slides them under [to] one at a time in the order given, so the last ends at the bottom. */
    fun moveUnder(from: PileId, positions: List<Int>, to: PileId): TableOf<C> =
        moved(from, positions, to) { moved -> copy(cards = moved.reversed() + cards, covered = covered.mapTo(mutableSetOf()) { it + moved.size }) }

    private fun moved(from: PileId, positions: List<Int>, to: PileId, joined: PileOf<C>.(moved: List<C>) -> PileOf<C>): TableOf<C> {
        require(from != to) { "$from cannot be moved onto itself" }
        require(positions.distinct().size == positions.size) { "$positions names a card of $from twice" }

        val source = pile(from)
        val target = pile(to)
        val moved = positions.map { source.cards[it] }

        return TableOf(piles + (from to source.without(positions)) + (to to target.joined(moved)))
    }

    /** Turns the top [count] cards of [from] onto [to] one at a time, so the card that was on top ends lowest of them. */
    fun moveTop(from: PileId, count: Int, to: PileId): TableOf<C> {
        val held = this[from].size
        require(count in 0..held) { "$from holds $held cards, so $count cannot be turned" }

        return move(from, (held - 1 downTo held - count).toList(), to)
    }

    /** Slides the top card of [id] under the rest of it. */
    fun tucked(id: PileId): TableOf<C> =
        TableOf(piles + (id to pile(id).run { copy(cards = cards.takeLast(1) + cards.dropLast(1), covered = covered.mapTo(mutableSetOf()) { (it + 1) % cards.size }) }))

    /** All but the top card of [discards] shuffled by [seed] under [deck], as a deck that has run out is, with the seed of the next shuffle. */
    fun restocked(deck: PileId, discards: PileId, seed: Long): Pair<TableOf<C>, Long> {
        val random = Random(seed)

        return moveUnder(discards, (0 until this[discards].lastIndex).shuffled(random), deck) to random.nextLong()
    }

    /** [count] cards from the top of [deck] into [hand], once the deck is [restocked] if it holds fewer, or as many as there are then. */
    fun drawn(count: Int, deck: PileId, discards: PileId, hand: PileId, seed: Long): Pair<TableOf<C>, Long> {
        val (stocked, next) = if (this[deck].size < count) restocked(deck, discards, seed) else this to seed

        return stocked.moveTop(deck, minOf(count, stocked[deck].size), hand) to next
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

    /** [id] shuffled by [seed], with the seed of the next shuffle. */
    fun shuffled(id: PileId, seed: Long): Pair<TableOf<C>, Long> {
        val random = Random(seed)

        return shuffle(id, random) to random.nextLong()
    }

    /** [id] with its cards by their [height], the lowest at the bottom, for where they are played in the order they lie. */
    fun sorted(id: PileId, height: (C) -> Int): TableOf<C> = TableOf(piles + (id to pile(id).copy(cards = this[id].sortedBy(height))))

    /** Every card on the table squared up in [into], as before a game deals again. */
    fun gathered(into: PileId): TableOf<C> = (ids - into).fold(this) { table, id -> table.moveAll(id, into) }

    /** Deals [each] cards off the top of [from] to every pile of [to], one at a time and in turn. */
    fun dealt(from: PileId, to: List<PileId>, each: Int): TableOf<C> =
        (1..each).fold(this) { round, _ -> to.fold(round) { table, pile -> table.moveTop(from, 1, pile) } }

    /** Which of [to] gets the next card where they are dealt one at a time and in turn, each a step of its own, or null once all hold [upTo]. */
    fun nextToDeal(to: List<PileId>, upTo: Int): PileId? = to.minBy { this[it].size }.takeIf { this[it].size < upTo }

    /** As [moveTop] does one card, but it lies face down on [to], whoever sees the rest, until that is [turned]. */
    fun coverTop(from: PileId, to: PileId): TableOf<C> {
        val laid = moveTop(from, 1, to)
        val target = laid.pile(to)

        return TableOf(laid.piles + (to to target.copy(covered = target.covered + target.cards.lastIndex)))
    }

    /** Turns [id] over where it lies, so that it shows all its cards to [faces] from now on, laid out as a [layout]. */
    fun turned(id: PileId, faces: Faces, layout: PileLayout = pile(id).layout): TableOf<C> = TableOf(piles + (id to pile(id).copy(faces = faces, layout = layout, covered = emptySet())))

    /** Makes [id], which lies in the middle of the table, [seat]'s from now on. */
    fun owned(id: PileId, seat: Seat): TableOf<C> = TableOf(piles + (id to pile(id).copy(place = PilePlace.Owned(seat))))

    /** Leaves a gap in the row [id] wherever two cards side by side are [apart]. */
    fun spaced(id: PileId, apart: (C, C) -> Boolean): TableOf<C> {
        val ends = this[id].zipWithNext(apart).withIndex().filter { it.value }.map { it.index + 1 }

        return TableOf(piles + (id to pile(id).copy(gaps = ends.mapIndexedTo(mutableSetOf()) { before, end -> end + before })))
    }

    fun faces(id: PileId): Faces = pile(id).faces

    fun covered(id: PileId): Set<Int> = pile(id).covered

    /** The piles as [seat] sees them, with the chips staked on each. */
    fun viewFor(seat: Seat, stakes: Map<PileId, List<Int>> = emptyMap()): List<PileView> = piles.map { (id, pile) ->
        val shown = pile.faces == Faces.UP || pile.faces == if (id.seat == seat) Faces.OWNER else Faces.OTHERS
        val secret = if (!shown && seat in pile.peekers) pile.cards else emptyList()

        val pieces = when {
            shown -> pile.cards.mapIndexed { position, card -> card.takeUnless { position in pile.covered } }
            pile.faces == Faces.TOP -> pile.cards.dropLast(1).map { null } + pile.cards.takeLast(1)
            else -> pile.cards.map { null }
        }

        PileView(id, pile.label, pile.layout, pieces, pile.place, pile.gaps, stakes[id].orEmpty(), pile.kind, secret = secret)
    }

    private fun pile(id: PileId) = piles[id] ?: throw IllegalArgumentException("No pile $id on the table, only ${piles.keys}")
}
