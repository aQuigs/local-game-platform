package com.sqftware.gamenight.games.go

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.SquareBoard
import kotlin.random.Random

/** Whose stone is at each crossing that has one. */
internal typealias Stones = Map<Square, Seat>

internal fun Stones.group(from: Square): Set<Square> = from.region { this[it] == this[from] }

/** The empty crossings beside a [group] on [board]. */
internal fun Stones.liberties(group: Set<Square>, board: SquareBoard): Set<Square> = group.flatMap { it.beside }.filterTo(mutableSetOf()) { it in board && it !in this }

/** A number for this position that no other is at all likely to have. That of two positions together, with no crossing in both, is either xor the other. */
internal val Stones.stamp: Long get() = entries.fold(0L) { stamp, (square, seat) -> stamp xor Random((square.column * 64 + square.row) * 2 + seat.index).nextLong() }
