package com.sqftware.gamenight.words

import com.sqftware.gamenight.table.resource

/** The words that count as English, which are Wordnik's, less its two-letter words that are not American. */
object WordList {
    // Searched as it is written, a word to a line and in order: as strings it would be many times as large
    private val lines: ByteArray by lazy { resource("words/words.txt").readBytes() }

    /** Whether [word], in letters of either case, is one of them. */
    operator fun contains(word: String): Boolean {
        val sought = word.lowercase()
        var low = 0
        var high = lines.size

        while (low < high) {
            val start = lineAt((low + high) / 2)
            val end = endOf(start)
            val found = String(lines, start, end - start, Charsets.US_ASCII)

            when {
                found == sought -> return true
                found < sought -> low = end + 1
                else -> high = start
            }
        }

        return false
    }

    /** Where each word starts, over which letters it has, a bit for each: read through in place of the words, which takes many times as long. */
    private val made: LongArray by lazy {
        var start = 0

        LongArray(lines.count { it == NEW_LINE }) {
            val end = endOf(start)
            val letters = (start until end).fold(0L) { bits, at -> bits or bitOf(lines[at].toInt()) }

            (start.toLong() shl LETTERS or letters).also { start = end + 1 }
        }
    }

    /** Every word of these [letters] alone, each as often as it takes, with all of them capitals. */
    fun madeOf(letters: Set<Char>): List<String> {
        val others = (('a'..'z') - letters.map { it.lowercaseChar() }.toSet()).fold(0L) { bits, letter -> bits or bitOf(letter.code) }

        return made.filter { it and others == 0L }.map { word ->
            val start = (word shr LETTERS).toInt()

            String(lines, start, endOf(start) - start, Charsets.US_ASCII).uppercase()
        }
    }

    private fun bitOf(letter: Int): Long = 1L shl letter - 'a'.code

    /** Where the line that [position] is in starts. */
    private fun lineAt(position: Int): Int = (position downTo 1).firstOrNull { lines[it - 1] == NEW_LINE } ?: 0

    private fun endOf(start: Int): Int = (start until lines.size).first { lines[it] == NEW_LINE }

    private const val NEW_LINE = '\n'.code.toByte()
    private const val LETTERS = 26
}
