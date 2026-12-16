package com.sqftware.gamenight.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.sqftware.gamenight.platform.KeyValueStore
import com.sqftware.gamenight.table.Seat
import java.text.Normalizer

private const val CENSORED = "censored"

private val Censored = mapOf("Shithead" to "Poophead", "BS" to "Liar")
private val Uncensored = Regex(Censored.keys.joinToString("|", "\\b(", ")\\b"))

private val Named = Regex("""\{(\d+)\}""")
private val Accents = Regex("\\p{Mn}+")

/**
 * How this phone's player likes a game's own words to read, whoever hosts it, with the [names] of those at the table for the seats
 * they speak of. Only what the phone shows changes, never what it keeps or sends.
 */
data class Wording(val censored: Boolean = false, private val names: List<String> = emptyList()) {
    fun of(words: String): String {
        val said = if (censored) words.replace(Uncensored) { Censored.getValue(it.value) } else words

        return said.replace(Named) { it.groupValues[1].toIntOrNull()?.let(names::getOrNull).orEmpty() }
    }

    /**
     * What [seat]'s player writes in what they take: the first letter of their name, or where another's starts with it the first two, or else the
     * first and the seat's number, which is all there is of a name with no letter A to Z. The page's table.js has the same.
     */
    fun initial(seat: Seat): String {
        fun letters(name: String) = Normalizer.normalize(name, Normalizer.Form.NFD).replace(Accents, "").uppercase().filter { it in 'A'..'Z' }
        val own = letters(names.getOrElse(seat.index) { "" })
        val others = names.filterIndexed { index, _ -> index != seat.index }.map(::letters)
        fun isOwn(start: String) = others.none { it.startsWith(start) }

        return when {
            own.isEmpty() -> "${seat.index + 1}"
            isOwn(own.take(1)) -> own.take(1)
            own.length > 1 && isOwn(own.take(2)) -> own.take(2)
            else -> "${own.first()}${seat.index + 1}"
        }
    }
}

val LocalWording = staticCompositionLocalOf { Wording() }

/** The wording kept in [store]. */
class SavedWording(private val store: KeyValueStore) {
    var current: Wording
        get() = Wording(censored = store[CENSORED].toBoolean())
        set(chosen) {
            store[CENSORED] = chosen.censored.toString()
        }
}
