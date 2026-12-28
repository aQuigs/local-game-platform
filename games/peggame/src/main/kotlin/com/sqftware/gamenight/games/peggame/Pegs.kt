package com.sqftware.gamenight.games.peggame

import kotlinx.serialization.Serializable

/** How many rows of holes there are, the first of one hole and each of one more than the one before. */
private const val ROWS = 5

/** A hole by its [row] from the top and its [place] in that from the left, both from 1. */
internal data class Hole(val row: Int, val place: Int) {
    /** As the outlines of its board call it. */
    val name: String get() = "$row$place"
    val title: String get() = "Row $row, hole $place"
}

internal val HOLES: List<Hole> = (1..ROWS).flatMap { row -> (1..row).map { Hole(row, it) } }

/** The number of a hole, by where it is. */
internal fun holeAt(row: Int, place: Int) = HOLES.indexOf(Hole(row, place))

/** A tee goes [from] one hole [over] the one beside it, whose tee comes off, [to] the one just past that, each by its number in [HOLES]. */
internal data class Jump(val from: Int, val over: Int, val to: Int) {
    /** The holes that have to be full for it, each a bit, and all that it changes. */
    val tees = (1 shl from) or (1 shl over)
    val holes = tees or (1 shl to)
}

/** Along each of the three sides, either way. */
private val WAYS = listOf(0 to 1, 1 to 0, 1 to 1).flatMap { (down, right) -> listOf(down to right, -down to -right) }

internal val JUMPS: List<Jump> = HOLES.flatMap { hole ->
    WAYS.map { (down, right) -> List(3) { holeAt(hole.row + down * it, hole.place + right * it) } }.filter { -1 !in it }.map { (from, over, to) -> Jump(from, over, to) }
}

/** One board: the number of the tee in each of its [holes]. All of them lie off it until its player has chosen the hole to leave empty. */
@Serializable
data class Pegs(val holes: List<Int?> = HOLES.map { null }) {
    val left: Int get() = holes.count { it != null }
    val isSet: Boolean get() = left > 0

    /** Whether no tee can jump any more. */
    val isOver: Boolean get() = isSet && jumps.isEmpty()

    internal val jumps: List<Jump> get() = jumps(full)

    /** The fewest tees that it can still come down to. */
    internal val prospect: Int get() = fewest(full)

    /** The holes with a tee, each a bit. */
    private val full: Int get() = holes.foldIndexed(0) { hole, all, tee -> if (tee == null) all else all or (1 shl hole) }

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

private fun jumps(full: Int) = JUMPS.filter { full and it.holes == it.tees }

/** What [fewest] has found so far, or 0. Only boards that come up are worked out, or the first game's last jump would wait for all of them. */
private val FEWEST = IntArray(1 shl HOLES.size)

/** The fewest tees that a board can come down to, by the holes that are [full], each a bit. */
private fun fewest(full: Int): Int = FEWEST[full].takeIf { it > 0 }
    ?: (jumps(full).minOfOrNull { fewest(full xor it.holes) } ?: full.countOneBits()).also { FEWEST[full] = it }
