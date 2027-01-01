package com.sqftware.gamenight.words

import com.sqftware.gamenight.table.LetterDie
import com.sqftware.gamenight.table.Piece
import kotlin.math.abs

/** Letter dice in a square tray, row by row, where words go from one die to another that it touches, even at a corner, and never to the same one twice. */
class LetterGrid(dice: List<Piece?>) {
    private val letters = dice.map { (it as? LetterDie)?.letters.orEmpty() }

    val size: Int = dice.size

    fun spelled(path: List<Int>): String = path.joinToString("") { letters[it] }

    /** A way to spell [word], if there is any. */
    fun path(word: String): List<Int>? = letters.spelling(word) { so, die -> so.isEmpty() || touch(so.last(), die) }

    /** Every word they spell of at least so many letters, from the longest down. */
    fun words(least: Int): Sequence<String> =
        WordList.madeOf(letters.flatMapTo(mutableSetOf()) { it.toList() }).filter { it.length >= least }.sortedByDescending { it.length }.asSequence().filter { path(it) != null }

    /** Where [path] goes once [die] is touched: on to it, back to it, back from it if it was the last, or all anew. */
    fun touched(path: List<Int>, die: Int): List<Int> = when {
        path.lastOrNull() == die -> path.dropLast(1)
        die in path -> path.take(path.indexOf(die) + 1)
        path.isNotEmpty() && touch(path.last(), die) -> path + die
        else -> listOf(die)
    }

    fun touch(one: Int, other: Int) = abs(one % SIDE - other % SIDE) <= 1 && abs(one / SIDE - other / SIDE) <= 1

    companion object {
        const val SIDE = 4
    }
}
