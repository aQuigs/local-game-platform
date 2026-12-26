package com.sqftware.gamenight.games.jeopardy

import com.sqftware.gamenight.table.stock
import kotlinx.serialization.Serializable

/** A statement about something, and all that it may be called, the one to show first. */
@Serializable
data class Clue(val text: String, val answers: List<String>)

/** What its [clues] have in common, which go from the easiest to the hardest. */
@Serializable
data class Category(val title: String, val clues: List<Clue>) {
    companion object {
        /** How many clues there are in each. */
        const val DEEP = 5

        val all by lazy { stock("jeopardy/clues.txt").chunked(1 + DEEP) { lines -> Category(lines.first().removePrefix("# "), lines.drop(1).map { it.split('|').clue() }) } }

        /** Each with one clue, harder than any of those. */
        val lasts by lazy { stock("jeopardy/finals.txt").map { line -> line.split('|').let { Category(it.first(), listOf(it.drop(1).clue())) } } }

        private fun List<String>.clue() = Clue(first(), drop(1))
    }
}
