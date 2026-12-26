package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable

/** An end of a [DominoLine], at [pile], where [tile] lies with its open half last. */
data class LineEnd(val pile: PileId, val tile: Domino) {
    /** What a tile needs to go there. */
    val number: Int get() = tile.second

    /** Those to be seen at the end, which for a double are both halves. */
    val dots: Int get() = if (tile.isDouble) tile.dots else number
}

/**
 * Dominoes end to end: the [first] played, and those to the [left] and [right] of it, each the nearest first and turned with its open half last.
 * Where it [spins], its first double is a spinner, which goes [up] and [down] too once there is a tile on both sides of it. Whatever was
 * played before that one, it is then the [first], for the line to have as much room on every side.
 */
@Serializable
data class DominoLine(
    val first: Domino? = null,
    val left: List<Domino> = emptyList(),
    val right: List<Domino> = emptyList(),
    val up: List<Domino> = emptyList(),
    val down: List<Domino> = emptyList(),
    val spins: Boolean = false,
) {
    val tiles: List<Domino> get() = listOfNotNull(first) + left + right + up + down

    private val arms get() = if (spins && first?.isDouble == true) directions.keys else sides

    /** Where a tile may go if it matches there. */
    val places: List<PileId> get() = when {
        first == null -> listOf(START)
        left.isEmpty() || right.isEmpty() -> sides
        else -> arms.toList()
    }

    /** None before the first tile. */
    val ends: List<LineEnd> get() = if (first == null) emptyList() else places.map { LineEnd(it, this[it].lastOrNull() ?: if (it == LEFT) first.turned else first) }

    /** The dots of all ends, where a tile that lies alone counts once, and one up or down from a spinner only when it has a tile. */
    val open: Int get() = if (tiles.size == 1) tiles.single().dots else ends.filter { it.pile in sides || this[it.pile].isNotEmpty() }.sumOf { it.dots }

    /** The [places] where [tile] matches. */
    fun placesFor(tile: Domino): List<PileId> = if (first == null) places else ends.filter { tile.from(it.number) != null }.map { it.pile }

    operator fun get(pile: PileId): List<Domino> = when (pile) {
        LEFT -> left
        RIGHT -> right
        UP -> up
        DOWN -> down
        else -> listOfNotNull(first)
    }

    /** With [tile] at an end that it matches, or as the first. */
    fun adding(tile: Domino, to: PileId): DominoLine {
        if (first == null) return copy(first = tile)

        val turned = checkNotNull(tile.from(ends.first { it.pile == to }.number)) { "$tile does not match at $to" }

        if (spins && turned.isDouble && !first.isDouble) {
            return if (to == LEFT) copy(first = turned, left = emptyList(), right = left.back() + first + right) else copy(first = turned, left = right.back() + first.turned + left, right = emptyList())
        }

        return when (to) {
            LEFT -> copy(left = left + turned)
            RIGHT -> copy(right = right + turned)
            UP -> copy(up = up + turned)
            else -> copy(down = down + turned)
        }
    }

    fun views(): List<PileView> = listOf(dominoPile(START, "", PileLayout.STACK, get(START))) +
        arms.map { dominoPile(it, "", PileLayout.CHAIN, get(it), PilePlace.Around(START, directions.getValue(it))) }

    companion object {
        val START = PileId("start")
        val LEFT = PileId("left")
        val RIGHT = PileId("right")
        val UP = PileId("up")
        val DOWN = PileId("down")

        private val directions = mapOf(LEFT to Direction.LEFT, RIGHT to Direction.RIGHT, UP to Direction.UP, DOWN to Direction.DOWN)
        private val sides = listOf(LEFT, RIGHT)

        /** As they lie from the other end. */
        private fun List<Domino>.back() = reversed().map { it.turned }

        /** Whether a guest's screen can show [move] at once: past the first, a tile is turned to match where it goes, which the table does not say. */
        fun showsAtOnce(move: Move): Boolean = move !is Move.Play || move.to == START
    }
}
