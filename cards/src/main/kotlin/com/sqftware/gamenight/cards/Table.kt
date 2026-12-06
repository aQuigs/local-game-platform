package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Seat
import kotlin.random.Random

/** Names a pile. One that belongs to a seat carries the seat, so each player has, say, a deck of their own. */
data class PileId(val name: String, val seat: Seat? = null)

/** Who sees the faces of a pile's cards. */
enum class Faces {
    UP,

    /** Only the seat the pile belongs to, as with a hand. */
    OWNER,
    DOWN,
}

/** The cards in one place, from the bottom to the top. */
data class Pile(val cards: List<Card>, val faces: Faces)

/** A pile as one seat sees it: a card it may not see is null, so a view holds no more than its seat should know. */
data class PileView(val id: PileId, val cards: List<Card?>)

data class TableView(val piles: List<PileView>)

/**
 * Every card in a game and where it lies. A game deals the piles once; after that cards only move between them, so none
 * can be made or lost, and what a seat sees follows from each pile's [Faces] alone.
 */
data class Table(private val piles: Map<PileId, Pile>) {
    val ids: Set<PileId> get() = piles.keys

    val cards: List<Card> get() = piles.values.flatMap { it.cards }

    operator fun get(id: PileId): List<Card> = pile(id).cards

    /** Takes the cards at [positions] in [from] and lays them on [to] one at a time in the order given, so the last ends on top. */
    fun move(from: PileId, positions: List<Int>, to: PileId): Table {
        require(from != to) { "$from cannot be moved onto itself" }
        require(positions.distinct().size == positions.size) { "$positions names a card of $from twice" }

        val source = pile(from)
        val target = pile(to)
        val moved = positions.map { source.cards[it] }
        val left = source.cards.filterIndexed { position, _ -> position !in positions }

        return Table(piles + (from to source.copy(cards = left)) + (to to target.copy(cards = target.cards + moved)))
    }

    /** Turns the top [count] cards of [from] onto [to] one at a time, so the card that was on top ends lowest of them. */
    fun moveTop(from: PileId, count: Int, to: PileId): Table {
        val held = this[from].size
        require(count in 0..held) { "$from holds $held cards, so $count cannot be turned" }

        return move(from, (held - 1 downTo held - count).toList(), to)
    }

    fun moveAll(from: PileId, to: PileId): Table = move(from, this[from].indices.toList(), to)

    fun shuffle(id: PileId, random: Random): Table = Table(piles + (id to pile(id).copy(cards = this[id].shuffled(random))))

    fun viewFor(seat: Seat) = TableView(
        piles.map { (id, pile) ->
            val shown = pile.faces == Faces.UP || (pile.faces == Faces.OWNER && id.seat == seat)

            PileView(id, if (shown) pile.cards else pile.cards.map { null })
        },
    )

    private fun pile(id: PileId) = piles[id] ?: throw IllegalArgumentException("No pile $id on the table, only ${piles.keys}")
}
