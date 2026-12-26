package com.sqftware.gamenight.games.bananagrams

import com.sqftware.gamenight.table.LetterTile
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.words.WordList
import com.sqftware.gamenight.words.lines
import com.sqftware.gamenight.words.spelled
import kotlinx.serialization.Serializable

/** The words that one player has made, on a table without edges. */
@Serializable
data class Grid(val laid: Map<Square, LetterTile> = emptyMap(), val window: Window = Window()) {
    /** Across and then down, by the squares they lie on. */
    private val words get() = laid.lines().flatten().filter { it.size > 1 }

    /** Those that are not in the dictionary. */
    val wrong: List<List<Square>> get() = words.filter { laid.spelled(it) !in WordList }

    val right: List<List<Square>> get() = words.filter { laid.spelled(it) in WordList }

    /** Whether there is a way from each tile to every other. */
    val isJoined: Boolean get() = laid.isEmpty() || laid.keys.first().region(laid::containsKey).size == laid.size

    fun with(laid: Map<Square, LetterTile>) = Grid(laid, window.around(laid.keys))
}

/** As much of the table as its player sees: so many squares each way from the one at the upper [left]. */
@Serializable
data class Window(val left: Int = 0, val top: Int = 0, val across: Int = LEAST) {
    val squares: List<Square> get() = (0 until across).flatMap { down -> (0 until across).map { Square(left + it, top - down) } }

    /**
     * Moved only as far as leaves a free square on every side of what is [laid], and made larger only where it has to be or smaller
     * where it could be by far, since what lies there is best left where it is. At its largest, words may come up to its edges.
     */
    fun around(laid: Set<Square>): Window {
        if (laid.isEmpty()) return this

        val columns = laid.minOf { it.column }..laid.maxOf { it.column }
        val rows = laid.minOf { it.row }..laid.maxOf { it.row }
        val least = maxOf(columns.last - columns.first, rows.last - rows.first) + 3
        // By more than it has to, for the next tile not to do the same
        val wide = if (least in across - SPARE..across) across else (least + 1).coerceIn(LEAST, MOST)
        val free = if (least > MOST) 0 else 1

        return Window(left.coerceIn(columns.last + 1 + free - wide, columns.first - free), top.coerceIn(rows.last + free, rows.first + wide - 1 - free), wide)
    }

    private companion object {
        /** Enough for the first tiles, on squares that a finger can hit on a narrow phone. */
        const val LEAST = 12

        /** As many as can still be read on one, and sent to everyone at once. */
        const val MOST = 20

        const val SPARE = 4
    }
}
