package com.sqftware.gamenight.games.pressyourluck

import com.sqftware.gamenight.table.answerOf
import com.sqftware.gamenight.table.stock
import kotlinx.serialization.Serializable

/**
 * What is [asked], its [right] answer and two [wrong] ones to believe, each in all the ways that it may be put, the one to show first. They are in
 * capitals, as what a player types is, or that would tell which of them the app does not know.
 */
@Serializable
data class Question(val asked: String, val right: List<String>, val wrong: List<List<String>>) {
    /** Which of them [typed] is, if any, as it is shown. */
    fun known(typed: String): String? = answerOf(typed, listOf(right) + wrong)?.first()

    companion object {
        val all by lazy {
            stock("pressyourluck/questions.txt").map { line ->
                val parts = line.split('|')
                val answers = parts.drop(1).map { it.uppercase().split(';') }

                Question(parts.first(), answers.first(), answers.drop(1))
            }
        }
    }
}
