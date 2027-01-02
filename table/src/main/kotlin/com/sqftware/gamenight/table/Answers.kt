package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable

private val Marks = Regex("\\p{M}+")
private val Asking = Regex("^(WHAT|WHO|WHERE|WHEN)('S|S| IS| ARE| WAS| WERE) ")

/** Only before something else, as the A of "Vitamin A" says which it is, and that of "U.S.A." is a letter like any other. */
private val Articles = Regex("(?<![^ ])(A|AN|THE) +(?=[^ ])")
private val Others = Regex("[^A-Z0-9]")

/** A word in which a slip would make another, as of NORTH or IV, and any number. */
private val Exact = Regex(".{0,5}|[IVXLCDM]+|.*\\d.*")

/** How many letters there are in any other to each that may be wrong. */
private const val PER_SLIP = 5

/** One of those that players choose among, by its [writers], of whom the real one has none. */
@Serializable
data class Answer(val words: String, val writers: Set<Seat> = emptySet(), val isReal: Boolean = false) {
    // A saved game is checked against its state's text, and Doodle Bluff's games were saved while this was its Title
    override fun toString() = "Title(words=$words, writers=$writers, isReal=$isReal)"
}

/** What each wrote, where those that are much the same are one, shared by all who wrote it. */
fun Iterable<Pair<Seat, String>>.alike(): List<Answer> = fold(emptyList()) { made, (seat, words) ->
    val same = made.firstOrNull { isAnswer(words, listOf(it.words)) } ?: Answer(words)
    made - same + same.copy(writers = same.writers + seat)
}

/** Whether what a player [typed] is any of [answers], give or take an article, its spacing or a slip in a long word. */
fun isAnswer(typed: String, answers: List<String>): Boolean {
    val said = typed.plain()

    return said.letters.isNotEmpty() && answers.map { it.plain() }.any { meant ->
        val (ours, theirs) = said.words to meant.words

        said.isSame(meant) || ours.size == theirs.size && ours.zip(theirs).all { (word, right) -> word.isNearly(right) }
    }
}

/** Which of [answers], each in all the ways that it may be put, a player [typed]: the one that it is, before one that it is but a slip from. */
fun answerOf(typed: String, answers: List<List<String>>): List<String>? =
    answers.firstOrNull { ways -> ways.any { typed.plain().isSame(it.plain()) } } ?: answers.firstOrNull { isAnswer(typed, it) }

private fun String.isSame(meant: String) = letters == meant.letters || words.joinToString("") == meant.words.joinToString("")

private fun String.isNearly(right: String) = this == right || !Exact.matches(right) && slips(this, right) <= right.length / PER_SLIP

/** With each letter apart from its accents. */
internal expect fun String.decomposed(): String

/** With no accents on its letters. */
fun String.unaccented(): String = decomposed().replace(Marks, "")

/** As it is typed on keys for letters alone: in capitals with no accents, and with the word or the space that its signs stand for. */
fun String.keyed(): String = unaccented().uppercase().replace("&", " AND ").replace('-', ' ')

private fun String.plain() = keyed().replace('’', '\'').trim().replace(Asking, "")

private val String.letters get() = replace(Others, "")

private val String.words get() = replace(Articles, "").split(' ').map { it.letters }.filter { it.isNotEmpty() }

/** How many letters have to be put in, left out, changed or swapped with the next to make [one] the [other]. */
private fun slips(one: String, other: String): Int {
    val rows = Array(one.length + 1) { row -> IntArray(other.length + 1) { if (row == 0) it else if (it == 0) row else 0 } }

    for (row in 1..one.length) {
        for (column in 1..other.length) {
            val isSame = one[row - 1] == other[column - 1]
            val isSwapped = row > 1 && column > 1 && one[row - 1] == other[column - 2] && one[row - 2] == other[column - 1]

            rows[row][column] = minOf(rows[row - 1][column] + 1, rows[row][column - 1] + 1, rows[row - 1][column - 1] + if (isSame) 0 else 1)
            if (isSwapped) rows[row][column] = minOf(rows[row][column], rows[row - 2][column - 2] + 1)
        }
    }

    return rows[one.length][other.length]
}
