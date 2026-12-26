package com.sqftware.gamenight.games.shadowtheater

import com.sqftware.gamenight.table.stock
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** When the Stage Manager has something to say, which is never over a question. */
enum class Moment { LOOSE_ENDS, LEARN_YOUR_LINES, ON_CUE, QUICK_CHANGE, SCISSORS, CUT, SPARED, DOOR, EXIT }

/** What he says at each of them. */
internal val remarks: Map<Moment, List<String>> by lazy {
    stock("shadowtheater/remarks.txt").map { it.split('|') }.groupBy({ (moment) -> Moment.valueOf(moment) }) { (_, said) -> said }
}

/** One to be asked: its [answers] as they are shown, and which of them is [right]. */
@Serializable
data class Question(val ask: String, val answers: List<String>, val right: Int)

/** One as it is written, with the right answer first, for a [Dare] in the finale or, without one, for before an act. */
internal class Written(val dare: Dare?, val ask: String, private val answers: List<String>) {
    fun asked(random: Random): Question {
        val shown = answers.shuffled(random)

        return Question(ask, shown, shown.indexOf(answers.first()))
    }

    companion object {
        val questions by lazy {
            stock("shadowtheater/questions.txt").map { line ->
                val (level, ask) = line.split('|')

                Written(Dare.entries.getOrNull(level.toInt() - 1), ask, line.split('|').drop(2))
            }
        }
    }
}
