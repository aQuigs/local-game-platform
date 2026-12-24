package com.sqftware.gamenight.words

/**
 * Words that can be spelled with pieces of so many [letters] each, as cards are, where each goes into one word at most: the longest, then the
 * longest of the rest, and so on, with no more than [most] pieces in all. Each is told by its pieces, two or more, in the order that spells it.
 */
fun spelling(letters: List<String>, most: Int): List<List<Int>> = buildList {
    val longest = letters.sumOf { it.length }
    val words = WordList.madeOf(letters.flatMapTo(mutableSetOf()) { it.toList() }).filter { it.length <= longest }.sortedByDescending { it.length }

    while (true) {
        val used = flatten()

        add(words.firstNotNullOfOrNull { word -> letters.spelling(word) { _, piece -> piece !in used }?.takeIf { it.size in 2..most - used.size } } ?: break)
    }
}

/** Which of these letters spell [word], after those [so] far, if any do, each used once and only where it [canFollow] those before it. */
internal fun List<String>.spelling(word: String, so: List<Int> = emptyList(), canFollow: (so: List<Int>, piece: Int) -> Boolean): List<Int>? =
    if (word.isEmpty()) so else indices.firstNotNullOfOrNull { piece ->
        val isNext = this[piece].isNotEmpty() && word.startsWith(this[piece]) && piece !in so && canFollow(so, piece)

        if (isNext) spelling(word.removePrefix(this[piece]), so + piece, canFollow) else null
    }
