package com.sqftware.gamenight.table

import kotlin.math.abs
import kotlinx.serialization.Serializable

/** A hole of a board of hexagons, by how far it is from the center: so many holes to the right along its row, and so many down the row slanting to the right. */
@Serializable
data class Hex(val right: Int, val down: Int) {
    val pile: PileId get() = PileId("$right,$down")

    /** With these, the sum of all three is 0, and they say alike how far it is in three directions. */
    val left: Int get() = -right - down

    /** How many holes it is from the center. */
    val distance: Int get() = maxOf(abs(right), abs(down), abs(left))

    /** How many columns it is right of the center, on a board two columns for each hole across. */
    val across: Int get() = 2 * right + down

    val beside: List<Hex> get() = ways.map { this + it }

    /** This and all that can be reached from it, by way of others [beside] each other that are [inIt]. */
    fun region(inIt: (Hex) -> Boolean): Set<Hex> = reached { it.beside.filter(inIt) }

    operator fun plus(other: Hex) = Hex(right + other.right, down + other.down)

    operator fun minus(other: Hex) = Hex(right - other.right, down - other.down)

    /** Where it is once the board is turned so many sixths of a turn around its center. */
    fun turned(by: Int): Hex = (0 until by).fold(this) { hex, _ -> Hex(-hex.left, -hex.right) }

    /** Every hole that [way] from this one, on past the edge of any board. */
    fun line(way: Hex): Sequence<Hex> = generateSequence(this + way) { it + way }

    // A saved game is checked against its state's text, and Chinese Checkers' games were saved while this was its Hole
    override fun toString() = "Hole(right=$right, down=$down)"

    companion object {
        /** The six ways to the holes beside one. */
        val ways = listOf(Hex(1, 0), Hex(-1, 0), Hex(0, 1), Hex(0, -1), Hex(1, -1), Hex(-1, 1))
    }
}
