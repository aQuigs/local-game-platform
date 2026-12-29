package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable

/** The most of a [Lesson.told] that a guest's screen shows, for one to be read at a glance. */
const val LONGEST_PARAGRAPH = 1_000

/** The most sentences on the back of a card, and the most letters in each, for all of them to fit. */
const val MOST_NOTES = 3
const val LONGEST_NOTE = 70

/** A part of How to play: what it [says], under a [title] where that makes it clearer, and what [shows] it. */
@Serializable
data class Lesson(val says: String, val title: String = "", val shows: Illustration? = null) {
    /** All of it in words, for an app that shows no pictures here. */
    val told: String get() = listOfNotNull(title.ifEmpty { null }?.let { "$it:" }, says, shows?.described).joinToString(" ")
}

/** What there is to say with nothing to show for it, a paragraph at a time, but for those that are null. */
fun paragraphs(vararg said: String?): List<Lesson> = said.filterNotNull().map { Lesson(it) }

/** A few [scenes] that show a rule, with an arrow from each to the next where they come [inOrder], and [described] in full for whoever cannot see them. */
@Serializable
data class Illustration(val scenes: List<Scene>, val described: String, val inOrder: Boolean = false)

/** Scenes that physics plays out, which takes a while, so not before they are to be seen: the words around them are read wherever the guide is offered. */
fun later(scenes: () -> List<Scene>): List<Scene> = object : AbstractList<Scene>() {
    private val all by lazy(scenes)

    override val size get() = all.size

    override fun get(index: Int) = all[index]
}

/** These scenes where their own captions describe them in full, after what [first] says of them all. */
fun List<Scene>.captioned(first: String = "", inOrder: Boolean = false) =
    Illustration(this, (listOf(first) + map { it.caption }).filter { it.isNotEmpty() }.joinToString(" "), inOrder)

/**
 * A small [table] as the table screen draws one, with an arrow to the table that comes of it [next], if any: its board, if any pile has a place
 * on one, or only the part of that to look at closely, or its toy, and the others beside it. What is played can go to those it [goes] to, and
 * [takes] what is at others. What is drawn on its sketches is in [drawings], by their numbers. Its [caption] is marked for whether the rules allow what it shows, where [isAllowed] says. A game has its own rules
 * work all of this out, so that no scene can be wrong.
 */
@Serializable
data class Scene(val table: TableView, val caption: String = "", val next: TableView? = null, val goes: Set<PileId> = emptySet(), val takes: Set<PileId> = emptySet(), val isAllowed: Boolean? = null, val drawings: Map<Int, Drawing> = emptyMap())

/** These [pieces] for a [Scene]: side by side, or each on the one before in a [PileLayout.FAN]. With none, it is where some would lie. */
fun laid(pieces: List<Piece?>, layout: PileLayout = PileLayout.ROW, kind: PieceKind = PieceKind.CARD, deck: Deck = Deck.PLAYING) =
    TableView(listOf(PileView(PileId("laid"), "Laid", layout, pieces, kind = kind)), deck = deck)

/** What each of these [pieces] is [worth], which are read out by their [names][name]. */
fun <P : Piece> worths(pieces: List<P>, kind: PieceKind, name: (P) -> String, worth: (P) -> Int): Illustration {
    val worths = pieces.associateWith { points(worth(it)) }

    return Illustration(worths.map { (piece, points) -> Scene(laid(listOf(piece), kind = kind), points) }, worths.entries.joinToString(" ") { (piece, points) -> "A ${name(piece)} is worth $points." })
}

/** So many points in words. */
fun points(count: Int): String = if (count == 1) "1 point" else "$count points"

/** These dominoes for a [Scene]: end to end, with any double across the line. */
fun endToEnd(tiles: List<Domino>): TableView {
    val starts = tiles.runningFold(0) { at, tile -> at + if (tile.isDouble) 1 else 2 }

    return TableView(
        tiles.zip(starts) { tile, start ->
            val place = PilePlace.Cell(start, 0, Shade.BARE, columns = if (tile.isDouble) 1 else 2, turn = if (tile.isDouble) 0 else 270)

            PileView(PileId("$tile"), "", PileLayout.STACK, listOf(tile), place, kind = PieceKind.DOMINO)
        },
    )
}

/** Only these [places], as a board of their own. */
fun TableView.part(places: Set<PileId>): TableView = copy(piles = piles.filter { it.id in places }, board = null).run {
    val cells = piles.map { it.place as PilePlace.Cell }

    part(cells.minOf { it.column }..cells.maxOf { it.column }, cells.minOf { it.row }..cells.maxOf { it.row })
}

/** The part of a board with these [columns] and [rows]: of a printed one as a close look at it, and of any other as a board of its own. */
fun TableView.part(columns: IntRange, rows: IntRange): TableView {
    val cells = piles.mapNotNull { pile -> (pile.place as? PilePlace.Cell)?.takeIf { it.column in columns && it.row in rows }?.let { pile to it } }

    return if (board != null) {
        val (left, top) = maxOf(columns.first, 0) to maxOf(rows.first, 0)

        TableView(cells.map { it.first }, deck = deck, board = board, turned = turned, closely = bare(left, top, minOf(columns.last + 1, board.columns) - left, minOf(rows.last + 1, board.rows) - top))
    } else {
        TableView(cells.map { (pile, cell) -> pile.copy(place = cell.copy(column = cell.column - columns.first, row = cell.row - rows.first)) }, deck = deck)
    }
}
