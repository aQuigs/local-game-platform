package com.sqftware.gamenight.games.mole

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.stock
import kotlin.random.Random

/** Something to ask about the Mole, with the answer that is right [of] each seat still in, should that be the Mole. */
data class Question(val words: String, val answers: List<String>, val of: Map<Seat, Int>, val about: String = "") {
    /** Whether the answer tells any of them from the others. */
    val isTelling get() = of.values.distinct().size > 1

    companion object {
        fun yesOrNo(words: String, left: List<Seat>, isSo: (Seat) -> Boolean) = Question(words, listOf("Yes", "No"), left.associateWith { if (isSo(it)) 0 else 1 })

        /** One that is answered with the seat that [another] gives for the Mole. */
        fun who(words: String, left: List<Seat>, another: (Seat) -> Seat = { it }): Question {
            val named = left.map(another).sortedBy { it.index }

            return Question(words, named.map { it.named }, left.associateWith { named.indexOf(another(it)) })
        }
    }
}

/** What those still in have [given] for answers, and who has [finished], from the first. The last question is who the Mole is. */
data class Quiz(val questions: List<Question>, val given: Map<Seat, List<Int>>, val finished: List<Seat> = emptyList()) {
    val isOver get() = finished.size == given.size

    /** The answers of [seat] so far, unless it has nothing left to answer. */
    fun answersOf(seat: Seat): List<Int>? = given[seat]?.takeIf { seat !in finished }

    fun answered(seat: Seat, answer: Int): Quiz {
        val answers = given.getValue(seat) + answer

        return copy(given = given + (seat to answers), finished = if (answers.size == questions.size) finished + seat else finished)
    }

    /** With a guess at whatever nobody answered in time. Unanswered, it would all be wrong, and whoever everyone saw run out of time and yet stay in would have to be the Mole. */
    fun guessed(random: Random): Quiz = copy(given = given.mapValues { (_, answers) -> answers + questions.drop(answers.size).map { random.nextInt(it.answers.size) } })

    /** [seats], from whoever knows the least about the [mole]. Of those who know as much, whoever was slower comes first. */
    fun fromTheLowest(seats: List<Seat>, mole: Seat): List<Seat> {
        fun score(seat: Seat) = given.getValue(seat).zip(questions).count { (answer, question) -> answer == question.of[mole] }

        return seats.sortedWith(compareBy(::score, { finished.asReversed().indexOf(it) }))
    }

    /** Whether more than half of the others named the [mole], which is the last thing that they answer. */
    fun isFound(mole: Seat): Boolean = (finished - mole).count { given.getValue(it).last() == questions.last().of[mole] } * 2 > given.size - 1
}

/** What everyone is asked about themselves, and how the quiz asks it of the Mole: a line of `profile.txt`. */
data class Trait(val ofYou: String, val ofTheMole: String, val answers: List<String>) {
    companion object {
        val all: List<Trait> by lazy { stock("mole/profile.txt").map { it.split('|') }.map { Trait(it[0], it[1], it.drop(2)) } }
    }
}
