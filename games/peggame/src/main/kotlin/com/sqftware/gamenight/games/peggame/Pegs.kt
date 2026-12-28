package com.sqftware.gamenight.games.peggame

import kotlinx.serialization.Serializable

/** How many rows of holes there are, the first of one hole and each of one more than the one before. */
private const val ROWS = 5

/** A hole by its [row] from the top and its [place] in that from the left, both from 0. */
internal data class Hole(val row: Int, val place: Int)

internal val HOLES: List<Hole> = List(ROWS) { row -> List(row + 1) { Hole(row, it) } }.flatten()

/** How many tees come with a board. */
internal val TEES = HOLES.size - 1

/** A tee goes [from] one hole [over] the one beside it, whose tee comes off, [to] the one just past that, each by its number in [HOLES]. */
internal data class Jump(val from: Int, val over: Int, val to: Int)

/** Along each of the three sides, either way. */
private val WAYS = listOf(0 to 1, 1 to 0, 1 to 1).flatMap { (down, right) -> listOf(down to right, -down to -right) }

internal val JUMPS: List<Jump> = HOLES.flatMap { hole ->
    WAYS.map { (down, right) -> List(3) { HOLES.indexOf(Hole(hole.row + down * it, hole.place + right * it)) } }.filter { -1 !in it }.map { (from, over, to) -> Jump(from, over, to) }
}

/** One board: the number of the tee in each of its [holes]. All of them lie off it until its player has chosen the hole to leave empty. */
@Serializable
data class Pegs(val holes: List<Int?> = HOLES.map { null }) {
    val left: Int get() = holes.count { it != null }
    val isSet: Boolean get() = left > 0

    /** Whether no tee can jump any more. */
    val isOver: Boolean get() = isSet && jumps.isEmpty()

    internal val jumps: List<Jump> get() = JUMPS.filter { (from, over, to) -> holes[from] != null && holes[over] != null && holes[to] == null }

    /** The fewest tees that it can still come down to. */
    internal val prospect: Int get() = FEWEST[holes.foldIndexed(0) { hole, all, tee -> if (tee == null) all else all or (1 shl hole) }]

    /** With every tee in, from the top, but for one hole. */
    internal fun setBut(empty: Int) = Pegs(HOLES.indices.map { hole -> if (hole == empty) null else if (hole < empty) hole else hole - 1 })

    internal fun after(jump: Jump) = Pegs(
        holes.mapIndexed { hole, tee ->
            when (hole) {
                jump.from, jump.over -> null
                jump.to -> holes[jump.from]
                else -> tee
            }
        },
    )
}

/** The fewest tees that each board can come down to, by the holes that are full, each a bit. */
private val FEWEST: IntArray by lazy {
    IntArray(1 shl HOLES.size).also { fewest ->
        // Each jump leaves one tee fewer, so what it leads to is known by then
        for (full in fewest.indices.sortedBy(Int::countOneBits)) {
            fun isFull(hole: Int) = full and (1 shl hole) != 0
            val next = JUMPS.filter { (from, over, to) -> isFull(from) && isFull(over) && !isFull(to) }.map { (from, over, to) -> full xor (1 shl from) xor (1 shl over) xor (1 shl to) }

            fewest[full] = next.minOfOrNull { fewest[it] } ?: full.countOneBits()
        }
    }
}
