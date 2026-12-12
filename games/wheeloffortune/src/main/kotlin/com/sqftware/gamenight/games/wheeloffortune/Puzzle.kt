package com.sqftware.gamenight.games.wheeloffortune

/** What a puzzle is, in capitals, and its [category], which is all that is told of it. */
data class Puzzle(val category: String, val text: String) {
    /** The puzzle board, row after row, with a space wherever nothing goes. */
    val board: String by lazy { checkNotNull(laidOut(text)) { "$text does not fit on the board" } }

    companion object {
        val all by lazy { read("puzzles.txt") }

        /** Short ones, with few of the letters that are given away in the bonus round. */
        val bonuses by lazy { read("bonus.txt") }

        private fun read(file: String) = checkNotNull(Puzzle::class.java.getResourceAsStream("/wheeloffortune/$file")) { "$file is not in the app" }.bufferedReader().readLines().map { line ->
            val (category, text) = line.split('|')

            Puzzle(category, text)
        }
    }
}

/** How many letters go across the board, and where in each of its rows there is room for one: it has no corners. */
internal const val ACROSS = 14
internal val ROWS = listOf(1..12, 0..13, 0..13, 1..12)

/** The rows that so many lines take up, from one on. */
private val TAKEN = listOf(1..1, 1..2, 0..2, 0..3)

/** [text] on as few lines as it fits on, with the longest of them in the middle and the others starting under it, or null if it doesn't. */
internal fun laidOut(text: String): String? = TAKEN.firstNotNullOfOrNull { rows ->
    val fitting = broken(text.split(' '), rows.count()).filter { lines -> lines.zip(rows).all { (line, row) -> line.length <= ROWS[row].count() } }

    fitting.minByOrNull { lines -> lines.maxOf { it.length } }?.let { lines ->
        val left = (ACROSS - lines.maxOf { it.length }) / 2

        ROWS.withIndex().joinToString("") { (row, room) -> (" ".repeat(maxOf(left, room.first)) + lines.getOrNull(row - rows.first).orEmpty()).padEnd(ACROSS) }
    }
}

/** Every way to break [words] into so many [lines]. */
private fun broken(words: List<String>, lines: Int): List<List<String>> =
    if (lines == 1) listOf(listOf(words.joinToString(" "))) else (1..words.size - lines + 1).flatMap { first -> broken(words.drop(first), lines - 1).map { listOf(words.take(first).joinToString(" ")) + it } }
