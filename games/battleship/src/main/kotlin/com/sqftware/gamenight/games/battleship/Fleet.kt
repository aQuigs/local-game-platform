package com.sqftware.gamenight.games.battleship

import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import kotlin.math.min
import kotlin.random.Random
import kotlinx.serialization.Serializable

internal const val SIZE = 10

internal val grid = SquareBoard(SIZE)

/** A square as the set names it: by a letter down from A at the top, then a number across. */
internal val Square.called: String get() = "${'A' + row}${column + 1}"

/** The five ships of a fleet, the longest first, as the chart lists them. */
enum class Ship(val size: Int) {
    CARRIER(5),
    BATTLESHIP(4),
    CRUISER(3),
    SUBMARINE(3),
    DESTROYER(2),
    ;

    val word: String = name.lowercase()
}

/** Where a ship lies, from its [first] square, the one at its left or top, along a row or [isDown] a column. */
@Serializable
data class Lying(val first: Square, val isDown: Boolean = false) {
    fun squares(ship: Ship): List<Square> = List(ship.size) { if (isDown) first.toward(0, 1, it) else first.toward(1, 0, it) }

    /** As near as [ship] can be along its row or column without going over the edge. */
    fun fitted(ship: Ship): Lying = if (isDown) copy(first = Square(first.column, min(first.row, SIZE - ship.size))) else copy(first = Square(min(first.column, SIZE - ship.size), first.row))
}

/** The ships of a seat that are down, by where each lies. */
typealias Fleet = Map<Ship, Lying>

/** What ship each square holds. */
internal val Fleet.squares: Map<Square, Ship> get() = entries.flatMap { (ship, lying) -> lying.squares(ship).map { it to ship } }.toMap()

/** Whether [ship] may lie somewhere with the rest of this fleet: on the grid, and over none of it, nor beside it, corners too, unless ships [canTouch]. */
internal fun Fleet.allowing(ship: Ship, canTouch: Boolean): (Lying) -> Boolean {
    val taken = (this - ship).squares.keys

    return { there ->
        val covered = there.squares(ship)

        covered.all { it in grid } && (if (canTouch) covered else covered.flatMap { it.around + it }).none { it in taken }
    }
}

/** Everywhere [ship] may lie, row by row. */
internal fun Fleet.everywhere(ship: Ship, canTouch: Boolean): List<Lying> = grid.squares.flatMap { listOf(Lying(it), Lying(it, isDown = true)) }.filter(allowing(ship, canTouch))

/** A whole fleet laid out at random, laid again in the rare case that the last ships find no room. */
internal fun laid(random: Random, canTouch: Boolean): Fleet = generateSequence {
    Ship.entries.fold<Ship, Fleet?>(emptyMap()) { fleet, ship -> fleet?.everywhere(ship, canTouch)?.randomOrNull(random)?.let { fleet + (ship to it) } }
}.firstNotNullOf { it }
