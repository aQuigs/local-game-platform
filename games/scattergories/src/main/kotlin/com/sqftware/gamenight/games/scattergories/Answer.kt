package com.sqftware.gamenight.games.scattergories

private val ARTICLES = setOf("A", "AN", "THE")

/** What was written on a line, in capital letters and spaces, as the rules take it. */
internal class Answer(text: String) {
    /** An article at the start is not the first word, unless it is the only one. */
    private val words = text.split(' ').filter { it.isNotEmpty() }.run { if (size > 1 && first() in ARTICLES) drop(1) else this }
    private val told = (words - ARTICLES).ifEmpty { words }
    private val plain = told.joinToString("")

    fun starts(letter: Char) = words.firstOrNull()?.startsWith(letter) == true

    fun wordsWith(letter: Char) = told.count { it.startsWith(letter) }

    /** Whether they are the same but for articles, spaces and one being more than one of the other. What is only nearly the same is for the players to settle. */
    fun isLike(other: Answer) = plain == other.plain || plain in other.plurals || other.plain in plurals

    private val plurals by lazy {
        when {
            plain.isEmpty() -> emptyList()
            plain.last() in "SXZ" || plain.endsWith("CH") || plain.endsWith("SH") -> listOf("${plain}ES")
            plain.endsWith("Y") -> listOf("${plain}S", "${plain.dropLast(1)}IES")
            plain.endsWith("O") -> listOf("${plain}S", "${plain}ES")
            else -> listOf("${plain}S")
        }
    }
}
