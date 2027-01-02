package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A sheet to fill in, under a [title], with what each of its [lines] asks for and what is written there. All of it is to begin with [start], where it says so.
 * Whose it is writes on it with [Move.Fill], and sees that at once.
 */
@Serializable
@SerialName("form")
data class Form(val lines: List<FormLine>, val start: String = "", val title: String = "") : Piece {
    /** Whether it has been gone over, after which nobody writes on it. */
    val isMarked: Boolean get() = lines.any { it.mark.isNotEmpty() }
}

/** What a line [asks] for, and the [text] on it, with a [mark] once that has been gone over, and a line through it if it [isCrossed]. */
@Serializable
data class FormLine(val asks: String, val text: String = "", val mark: String = "", val isCrossed: Boolean = false)

/**
 * What a screen has of a [Form] that its player writes on: the line they are [at], and all they have [written] on this screen, which its host may yet have to hear of
 * and so is never taken from what that shows. The page's `draft.js` has the same.
 */
data class Draft(val at: Int = 0, val written: Map<Int, String> = emptyMap()) {
    /** As it was written last, or once it is marked, as its host had it by then. */
    fun text(form: Form, line: Int = at): String = written[line]?.takeUnless { form.isMarked } ?: form.lines[line].text

    /** Once [key] has been: a letter, a space, [Offer.BACK] for the last of them to go, or [NEXT]. */
    fun typed(key: Char, form: Form, most: Int): Draft {
        val text = text(form)

        return when {
            key == NEXT -> copy(at = next(form))
            key == Offer.BACK -> write(at, text.dropLast(1))
            else -> write(at, text.typed(key, most))
        }
    }

    /** Once a device's own keyboard has a [line] read [text], or all that fits of that. It may be a line just left, whose last word some keyboards commit only then. */
    fun retyped(line: Int, text: String, most: Int): Draft = write(line, text.keyed().fold("") { read, key -> read.typed(key, most) })

    private fun write(line: Int, text: String) = copy(written = written + (line to text))

    /** The next line with nothing on it, or once there is none, the next. */
    private fun next(form: Form): Int {
        val others = (1..form.lines.size).map { (at + it) % form.lines.size }

        return others.firstOrNull { text(form, it).isBlank() && it != at } ?: others.first()
    }

    /** What the host has yet to show of it, as after a line that was down. */
    fun unsent(form: Form): Map<Int, String> = written.filter { (line, text) -> form.lines[line].text != text }

    companion object {
        /** The key that goes on to the next line. */
        const val NEXT = '\n'
    }
}

/** With [key] after the rest, where there is room for it among the [most] letters: one that it [takes], or a space after one. */
internal fun String.typed(key: Char, most: Int, spaced: Boolean = true, takes: (Char) -> Boolean = { it in Move.Write.LETTERS }): String =
    if (length < most && (takes(key) || key == ' ' && spaced && (lastOrNull() ?: ' ') != ' ')) this + key else this
