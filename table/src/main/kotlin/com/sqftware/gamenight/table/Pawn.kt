package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable

/** One of the pawns that a [seat] takes around a board, by its place among those it has. Its game keeps where each is by seat and then by that. */
@Serializable
data class Pawn(val seat: Seat, val index: Int)

/** All that have a spot here. */
val List<List<Int>>.pawns: List<Pawn> get() = flatMapIndexed { seat, theirs -> theirs.indices.map { Pawn(Seat(seat), it) } }

operator fun List<List<Int>>.get(pawn: Pawn): Int = this[pawn.seat.index][pawn.index]

/** With [pawn] on this [spot]. */
fun List<List<Int>>.with(pawn: Pawn, spot: Int): List<List<Int>> = with(pawn.seat, this[pawn.seat.index].mapIndexed { index, each -> if (index == pawn.index) spot else each })

/** Those that had left [start] and are back there [now]. */
fun List<List<Int>>.sentBack(now: List<List<Int>>, start: Int): List<Pawn> = pawns.filter { this[it] != start && now[it] == start }
