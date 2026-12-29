package com.sqftware.gamenight.games.farkle

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.choices
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.sortedByKey

/** One of the dice that come in the box. */
internal fun orange(face: Int) = OddDie(DieShape.LARGE, Dye.ORANGE, "$face")

/** What dice are worth together, and what they are called. */
data class Haul(val points: Int, val name: String)

/** What the dice of one roll are worth, where three 1s are worth [threeOnes]. */
internal class Scoring(private val threeOnes: Int) {
    val worths: List<Worth> get() = listOf(worth("A 1", 1), worth("A 5", 5)) + Die.faces.map { worth("Three ${it}s", it, it, it) } + listOf(
        worth("Four of a kind", 2, 2, 2, 2),
        worth("Five of a kind", 2, 2, 2, 2, 2),
        worth("Six of a kind", 2, 2, 2, 2, 2, 2),
        worth("Straight", 1, 2, 3, 4, 5, 6),
        worth("Three pairs", 2, 2, 3, 3, 6, 6),
        worth("Four of a kind and a pair", 4, 4, 4, 4, 6, 6),
        worth("Two triplets", 2, 2, 2, 3, 3, 3),
    )

    /** What [dice] come to, or null if any of them scores nothing. */
    fun of(dice: List<Int>): Haul? {
        val counts = dice.groupingBy { it }.eachCount().sortedByKey()
        together(counts.values.sorted())?.let { return it }
        val alike = counts.map { (face, count) -> alike(face, count) ?: return null }

        return Haul(alike.sumOf { it.points }, alike.map { it.name }.listed())
    }

    /** All that may be kept of [dice], by their positions. */
    fun hauls(dice: List<Int>): Map<List<Int>, Haul> = dice.choices().mapNotNull { positions -> of(positions.map(dice::get))?.let { positions to it } }.toMap()

    /** The positions of all of [dice] that score, which can always be kept together. */
    fun scorers(dice: List<Int>): Set<Int> = hauls(dice).keys.maxByOrNull { it.size }.orEmpty().toSet()

    private fun worth(name: String, vararg faces: Int) = Worth(name, checkNotNull(of(faces.asList())).points.grouped, PieceKind.DIE, faces.map(::orange))

    /** For all six dice, by how many there are of each number. */
    private fun together(counts: List<Int>): Haul? = when (counts) {
        listOf(1, 1, 1, 1, 1, 1) -> Haul(1_500, "a straight")
        listOf(2, 2, 2) -> Haul(1_500, "three pairs")
        listOf(2, 4) -> Haul(1_500, "four of a kind and a pair")
        listOf(3, 3) -> Haul(2_500, "two triplets")
        else -> null
    }

    private fun alike(face: Int, count: Int): Haul? = points(face, count)?.let { Haul(it, if (count == 1) "a $face" else "${COUNTS[count]} ${face}s") }

    private fun points(face: Int, count: Int): Int? = when (count) {
        6 -> 3_000
        5 -> 2_000
        // Three 1s and one by itself may be worth more
        4 -> if (face == 1) maxOf(1_000, threeOnes + 100) else 1_000
        3 -> if (face == 1) threeOnes else face * 100
        else -> when (face) {
            1 -> 100 * count
            5 -> 50 * count
            else -> null
        }
    }
}

private val COUNTS = listOf("no", "one", "two", "three", "four", "five", "six")
