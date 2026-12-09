package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Seat
import kotlin.random.Random
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PileId(val name: String, val seat: Seat? = null)

enum class Faces {
    UP,

    /** Seen by the seat the pile belongs to, as with a hand. */
    OWNER,
    DOWN,
}

enum class PileLayout {
    /** Squared up, so only the top card and how many lie under it matter. */
    STACK,

    /** Thrown one on another, so that the last few show. */
    HEAP,

    /** Side by side, with every card showing. */
    ROW,

    /** Side by side and apart, so that any one card can be picked out: a hand, or cards laid out to choose from. */
    SPREAD,

    /** Out of the way: cards that have left play, where all that matters is how many. Only for a pile no seat owns, so far. */
    ASIDE,
}

/** Which way one pile lies from another: so far to the right and so far down. */
enum class Direction(val x: Int, val y: Int) {
    UP(0, -1),
    UP_RIGHT(1, -1),
    RIGHT(1, 0),
    DOWN_RIGHT(1, 1),
    DOWN(0, 1),
    DOWN_LEFT(-1, 1),
    LEFT(-1, 0),
    UP_LEFT(-1, -1),
}

/** Where a seat's pile lies. One nobody owns lies in the middle of the table, whether or not this says so. */
@Serializable
sealed interface PilePlace {
    @Serializable
    @SerialName("seat")
    data object AtSeat : PilePlace

    /** In the middle of the table, in front of its seat. */
    @Serializable
    @SerialName("middle")
    data object InMiddle : PilePlace

    /** On [pile], which is the same seat's, place for place: its first card on that pile's first, and so on. */
    @Serializable
    @SerialName("over")
    data class Over(val pile: PileId) : PilePlace

    /** Out from [pile], which has the same owner, with its cards turned along the line between the two: sideways beside it, and aslant off its corners. */
    @Serializable
    @SerialName("around")
    data class Around(val pile: PileId, val direction: Direction) : PilePlace
}

/** [cards] run from the bottom to the top. One that leaves a row that [keepsGaps] leaves its place empty, where in any other pile the rest close up. */
data class Pile(
    val cards: List<Card>,
    val faces: Faces,
    val label: String,
    val layout: PileLayout = PileLayout.STACK,
    val place: PilePlace = PilePlace.AtSeat,
    val keepsGaps: Boolean = false,
    val gaps: Set<Int> = emptySet(),
) {
    init {
        require(!keepsGaps || layout == PileLayout.ROW) { "$label is no row, so it has no places to keep" }
    }

    fun without(positions: List<Int>): Pile {
        val left = cards.filterIndexed { position, _ -> position !in positions }
        val places = filledPlaces(cards.size, gaps)

        return copy(cards = left, gaps = if (keepsGaps && left.isNotEmpty()) gaps + positions.map { places[it] } else emptySet())
    }
}

/**
 * A pile as one seat sees it: a card it may not see is null, so a view holds no more than its seat should know. They may be
 * dice instead, as [kind] says. [gaps] are the places along a row, counted from 0, that cards have left empty. [chips] are
 * what is bet on it, by what each is worth, from the bottom. [faded] are the positions of those to look past, as dice that
 * are no part of what was bid. [rolls] are how often each of its dice has been rolled, which tells one just rolled from one
 * that was kept, whatever they show.
 */
@Serializable
data class PileView(
    val id: PileId,
    val label: String,
    val layout: PileLayout,
    val cards: List<Piece?>,
    val place: PilePlace = PilePlace.AtSeat,
    val gaps: Set<Int> = emptySet(),
    val chips: List<Int> = emptyList(),
    val kind: PieceKind = PieceKind.CARD,
    val faded: Set<Int> = emptySet(),
    val rolls: List<Int> = emptyList(),
) {
    /** The place along a row of each card in turn. */
    val places: List<Int> get() = filledPlaces(cards.size, gaps)
}

private fun filledPlaces(cards: Int, gaps: Set<Int>): List<Int> = (0 until cards + gaps.size) - gaps

/** A line of table talk about where the game stands, such as who won the round; [seat] is whom it is about, if anyone. */
@Serializable
data class Notice(val text: String, val seat: Seat? = null)

/**
 * Something a table keeps that no pile shows: a score, a bid, the tricks a side has taken, the trump suit. [seats] is
 * whose it is: one seat, partners, or with none the whole table's. A [value] may be empty where the [label] says it all,
 * as for the dealer.
 */
@Serializable
data class Fact(val label: String, val value: String = "", val seats: Set<Seat> = emptySet())

/** The [points] of one [side] of two, kept as is customary in Euchre: by how many marks show of two fives, one lying on the other. */
@Serializable
data class SideScore(val side: Set<Seat>, val points: Int)

/** A line of a [Sheet]: what is written on it in each seat's column in turn, where a [sum] is worked out from other lines. */
@Serializable
data class SheetLine(val label: String, val marks: List<String>, val sum: Boolean = false)

/** The scores a table keeps in writing, where a seat chooses which line to score on. No two lines have the same label. */
@Serializable
data class Sheet(val lines: List<SheetLine>)

/** [partners] are the other seats on the side of the one whose view it is. [hasChoices] is as for [CardGame]. */
@Serializable
data class TableView(
    val piles: List<PileView>,
    val notice: Notice? = null,
    val facts: List<Fact> = emptyList(),
    val partners: Set<Seat> = emptySet(),
    val scores: List<SideScore> = emptyList(),
    val hasChoices: Boolean = true,
    val sheet: Sheet? = null,
)

/**
 * Every card in a game and where it lies. A game lays out the piles once; after that cards only move between them or are
 * turned over where they lie, so none can be made or lost, and what a seat sees follows from each pile's [Faces] alone.
 */
data class Table(private val piles: Map<PileId, Pile>) {
    val ids: Set<PileId> get() = piles.keys

    val cards: List<Card> get() = piles.values.flatMap { it.cards }

    operator fun get(id: PileId): List<Card> = pile(id).cards

    /** Takes the cards at [positions] in [from] and lays them on [to] one at a time in the order given, so the last ends on top. */
    fun move(from: PileId, positions: List<Int>, to: PileId): Table = moved(from, positions, to) { held, moved -> held + moved }

    /** Takes the cards at [positions] in [from] and slides them under [to] one at a time in the order given, so the last ends at the bottom. */
    fun moveUnder(from: PileId, positions: List<Int>, to: PileId): Table = moved(from, positions, to) { held, moved -> moved.reversed() + held }

    private fun moved(from: PileId, positions: List<Int>, to: PileId, joined: (held: List<Card>, moved: List<Card>) -> List<Card>): Table {
        require(from != to) { "$from cannot be moved onto itself" }
        require(positions.distinct().size == positions.size) { "$positions names a card of $from twice" }

        val source = pile(from)
        val target = pile(to)
        val moved = positions.map { source.cards[it] }

        return Table(piles + (from to source.without(positions)) + (to to target.copy(cards = joined(target.cards, moved))))
    }

    /** Turns the top [count] cards of [from] onto [to] one at a time, so the card that was on top ends lowest of them. */
    fun moveTop(from: PileId, count: Int, to: PileId): Table {
        val held = this[from].size
        require(count in 0..held) { "$from holds $held cards, so $count cannot be turned" }

        return move(from, (held - 1 downTo held - count).toList(), to)
    }

    fun swap(swap: CardMove.Swap): Table = with(swap) {
        val one = pile(from)
        val another = pile(with)
        fun Pile.holding(card: Card, at: Int) = copy(cards = cards.toMutableList().also { it[at] = card })

        Table(piles + (from to one.holding(another.cards[other], position)) + (with to another.holding(one.cards[position], other)))
    }

    fun moveAll(from: PileId, to: PileId): Table = move(from, this[from].indices.toList(), to)

    /** Turns [from] over and puts it under [to], so that its cards come up again in the order they were laid on it. */
    fun moveAllUnder(from: PileId, to: PileId): Table = moveUnder(from, this[from].indices.toList(), to)

    fun shuffle(id: PileId, random: Random): Table = Table(piles + (id to pile(id).copy(cards = this[id].shuffled(random))))

    /** Every card on the table squared up in [into], as before a game deals again. */
    fun gathered(into: PileId): Table = (ids - into).fold(this) { table, id -> table.moveAll(id, into) }

    /** Deals [each] cards off the top of [from] to every pile of [to], one at a time and in turn. */
    fun dealt(from: PileId, to: List<PileId>, each: Int): Table =
        (1..each).fold(this) { round, _ -> to.fold(round) { table, pile -> table.moveTop(from, 1, pile) } }

    /** Turns [id] over where it lies, so that it shows its cards to [faces] from now on. */
    fun turned(id: PileId, faces: Faces): Table = Table(piles + (id to pile(id).copy(faces = faces)))

    fun faces(id: PileId): Faces = pile(id).faces

    /** The piles as [seat] sees them, with so much staked on each. */
    fun viewFor(seat: Seat, stakes: Map<PileId, Int> = emptyMap()): List<PileView> = piles.map { (id, pile) ->
        val shown = pile.faces == Faces.UP || (pile.faces == Faces.OWNER && id.seat == seat)

        PileView(id, pile.label, pile.layout, if (shown) pile.cards else pile.cards.map { null }, pile.place, pile.gaps, chips(stakes[id] ?: 0))
    }

    private fun pile(id: PileId) = piles[id] ?: throw IllegalArgumentException("No pile $id on the table, only ${piles.keys}")
}
