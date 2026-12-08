package com.sqftware.gamenight.ui

import androidx.compose.runtime.staticCompositionLocalOf
import com.sqftware.gamenight.platform.KeyValueStore

private const val CENSORED = "censored"

private val Censored = mapOf("Shithead" to "Poophead", "BS" to "Liar")
private val Uncensored = Regex(Censored.keys.joinToString("|", "\\b(", ")\\b"))

/** How this phone's player likes a game's own words to read, whoever hosts it. Only what the phone shows changes, never what it keeps or sends. */
data class Wording(val censored: Boolean = false) {
    fun of(words: String) = if (censored) words.replace(Uncensored) { Censored.getValue(it.value) } else words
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
