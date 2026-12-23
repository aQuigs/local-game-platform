package com.sqftware.gamenight.table

/** An end of a [DominoLine], at [pile], where [tile] lies with its open half last. */
data class LineEnd(val pile: PileId, val tile: Domino) {
    /** What a tile needs to go there. */
    val number: Int get() = tile.second

    /** Those to be seen at the end, which for a double are both halves. */
    val dots: Int get() = if (tile.isDouble) tile.dots else number
}

/** Dominoes end to end: the [first] played, and those to the [left] and [right] of it, each the nearest first and turned with its open half last. */
data class DominoLine(val first: Domino? = null, val left: List<Domino> = emptyList(), val right: List<Domino> = emptyList()) {
    val tiles: List<Domino> get() = listOfNotNull(first) + left + right

    /** Where a tile may go if it matches there. */
    val places: List<PileId> get() = if (first == null) listOf(START) else listOf(LEFT, RIGHT)

    /** None before the first tile. */
    val ends: List<LineEnd> get() = if (first == null) emptyList() else listOf(LineEnd(LEFT, left.lastOrNull() ?: Domino(first.second, first.first)), LineEnd(RIGHT, right.lastOrNull() ?: first))

    /** The dots of both ends, where a tile that lies alone counts once. */
    val open: Int get() = if (tiles.size == 1) tiles.single().dots else ends.sumOf { it.dots }

    /** The [places] where [tile] matches. */
    fun placesFor(tile: Domino): List<PileId> = if (first == null) places else ends.filter { tile.from(it.number) != null }.map { it.pile }

    operator fun get(pile: PileId): List<Domino> = when (pile) {
        LEFT -> left
        RIGHT -> right
        else -> listOfNotNull(first)
    }

    /** With [tile] at an end that it matches, or as the first. */
    fun adding(tile: Domino, to: PileId): DominoLine {
        fun turned() = checkNotNull(tile.from(ends.first { it.pile == to }.number)) { "$tile does not match at $to" }

        return when (to) {
            LEFT -> copy(left = left + turned())
            RIGHT -> copy(right = right + turned())
            else -> copy(first = tile)
        }
    }

    fun views(): List<PileView> = listOf(
        dominoPile(START, "", PileLayout.STACK, get(START)),
        dominoPile(LEFT, "", PileLayout.CHAIN, left, PilePlace.Around(START, Direction.LEFT)),
        dominoPile(RIGHT, "", PileLayout.CHAIN, right, PilePlace.Around(START, Direction.RIGHT)),
    )

    companion object {
        val START = PileId("start")
        val LEFT = PileId("left")
        val RIGHT = PileId("right")

        /** Whether a guest's screen can show [move] at once: past the first, a tile is turned to match where it goes, which the table does not say. */
        fun showsAtOnce(move: Move): Boolean = move !is Move.Play || move.to == START
    }
}
