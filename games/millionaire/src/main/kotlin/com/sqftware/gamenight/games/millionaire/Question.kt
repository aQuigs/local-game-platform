package com.sqftware.gamenight.games.millionaire

import com.sqftware.gamenight.table.stock
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** One to be asked: its [answers] as they are shown, which of them is [right], and a wrong one that 50:50 leaves beside that. */
@Serializable
data class Question(val ask: String, val answers: List<String>, val right: Int, val decoy: Int)

/** For the fastest finger: its [answers] as they are shown, and the letters of them in the [right] order. */
@Serializable
data class Ordering(val ask: String, val answers: List<String>, val right: String)

internal const val LETTERS = "ABCD"

/** One as it is written, with the right answer first or all of them in order. [level] is how hard it is, or 0 for one to put in order. */
internal class Written(val ask: String, val answers: List<String>, val level: Int = 0) {
    fun asked(random: Random): Question {
        val shown = answers.shuffled(random)

        return Question(ask, shown, shown.indexOf(answers.first()), shown.indexOf(answers.drop(1).random(random)))
    }

    fun ordering(random: Random): Ordering {
        val shown = answers.shuffled(random)

        return Ordering(ask, shown, answers.map { LETTERS[shown.indexOf(it)] }.joinToString(""))
    }

    companion object {
        val questions by lazy { read("questions.txt") { line -> Written(line[1], line.drop(2), line.first().toInt()) } }
        val orders by lazy { read("orders.txt") { line -> Written(line.first(), line.drop(1)) } }

        private fun read(file: String, written: (List<String>) -> Written) =
            stock("millionaire/$file").map { written(it.split('|')) }
    }
}
