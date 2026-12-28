package com.sqftware.gamenight.table

/** How many times as wide as high the place of a [PieceKind.WIDE_CARD] is on a table with nothing printed on it, whose cells are as wide for their height as a card. */
const val WIDE_PLACE = 2

/** There, so many cards side by side, each so [tall] and [broad] times as wide, in the middle of the cells [from] one across [to] another and [high] from the [top]. */
fun sideBySide(many: Int, tall: Int, from: Int, to: Int, top: Int, high: Int, broad: Int = 1): List<PilePlace.Cell> =
    List(many) { bare(from + (to - from - tall * broad * many) / 2 + tall * broad * it, top + (high - tall) / 2, tall * broad, tall) }

/** There, so many side by side, as large as fits in the cells [from] one across [to] another and [high] from the [top]. */
fun inOneRow(many: Int, from: Int, to: Int, top: Int, high: Int): List<PilePlace.Cell> = sideBySide(many, minOf(high, (to - from) / maxOf(many, 1)), from, to, top, high)

/**
 * There, a cell for each card of some groups, by how [many] are in each and how [broad] those are, over all of a table so many cells [across] and [down]: each group from a row of its
 * own on, and all as high as they can be, up to so many. At least so many cells lie [apart] one row from the next, as for a word at the foot of a card.
 */
fun inRows(many: List<Int>, across: Int, down: Int, most: Int = down, broad: List<Int> = many.map { 1 }, apart: Int = 0): List<PilePlace.Cell> {
    fun rows(tall: Int) = many.zip(broad).flatMap { (many, broad) -> List(many) { it }.chunked(across / (tall * broad)) { it.size to broad } }
    val tall = (minOf(most, across / broad.max()) downTo 1).first { rows(it).size * (it + apart) <= down }
    val rows = rows(tall)
    val high = down / rows.size

    return rows.flatMapIndexed { row, (many, broad) -> sideBySide(many, tall, 0, across, high * row, high, broad) }
}

/** What takes the place of a table so many cells [across] and [down]: these side by side, as large as they can be with so many cells [apart] one row from the next, to be picked from. */
fun List<PileView>.over(across: Int, down: Int, apart: Int = 0): List<PileView> = zip(inRows(listOf(size), across, down, apart = apart)) { pile, cell -> pile.copy(place = cell.over()) } + cover(across, down)

/** As large as the table it lies over, for what else does to be in the middle of that. */
fun cover(across: Int, down: Int): PileView = PileView(PileId("cover"), "", PileLayout.STACK, emptyList(), bare(0, 0, across, down).over())

fun PilePlace.Cell.over(): PilePlace.Cell = copy(shade = Shade.CHOICE)
