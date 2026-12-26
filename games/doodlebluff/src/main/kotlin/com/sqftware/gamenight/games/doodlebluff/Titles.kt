package com.sqftware.gamenight.games.doodlebluff

import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.stock
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** What to draw, and other titles that a drawing of it could pass for, from the line that begins with [line]. */
@Serializable
data class Prompt(val line: String, val title: String, val others: List<String>)

/**
 * Titles written for this game, each line of a file those that one drawing could have. They are what a player can type and no more, lowercase
 * letters and single spaces, and as uneven as what players make up, so that nothing about a title tells where it is from.
 */
internal object Titles {
    val everyday: List<List<String>> by lazy { read("titles") }
    val adult: List<List<String>> by lazy { read("adult") }

    private fun read(name: String) = stock("doodlebluff/$name.txt").map { it.split(" | ") }

    /** So [many] prompts, none of them alike, of which half are adult where that [isAdult], from lines that were not [had] while there are any. */
    fun deal(many: Int, isAdult: Boolean, random: Random, had: List<String>): List<Prompt> {
        fun List<List<String>>.some(many: Int) = drawn(many, random, had) { it.first() }
        val bold = if (isAdult) adult.some(many / 2) else emptyList()

        return (bold + everyday.some(many - bold.size)).shuffled(random).map { alike ->
            alike.shuffled(random).let { Prompt(alike.first(), it.first(), it.drop(1)) }
        }
    }
}
