package com.sqftware.gamenight.games.familyfeud

import com.sqftware.gamenight.table.isAnswer
import com.sqftware.gamenight.table.stock
import kotlinx.serialization.Serializable

/** What so many [points] of 100 people said, and [others] of their words that mean the same. */
@Serializable
data class Answer(val points: Int, val name: String, val others: List<String>) {
    val words: List<String> get() = listOf(name) + others
}

/** What they were asked, with their answers from the top one on down. */
@Serializable
data class Survey(val ask: String, val answers: List<Answer>) {
    /** Which of the answers somebody means who [typed] this, if any. One that it is comes before one that it is nearly: walking is not talking. */
    fun find(typed: String): Int? {
        val said = typed.plain
        fun firstMeant(isMeant: (words: List<String>) -> Boolean) = answers.indices.firstOrNull { at -> isMeant(answers[at].words.map { it.plain }) }

        return firstMeant { words -> words.any { it.letters == said.letters } }
            ?: firstMeant { words -> words.any { it.isFormOf(said) } }
            ?: firstMeant { isAnswer(said, it) }
    }

    companion object {
        val all by lazy {
            stock("familyfeud/surveys.txt").joinToString("\n").trim().removePrefix("# ").split("\n# ").map(::read)
        }

        private fun read(written: String): Survey {
            val lines = written.lines()

            return Survey(lines.first(), lines.drop(1).map { line -> line.split('|').let { Answer(it[0].toInt(), it[1], it.drop(2)) } })
        }
    }
}

private val Small = setOf("A", "AN", "THE", "MY", "YOUR", "OUR", "HIS", "HER", "THEIR")
private val Signs = Regex("[^A-Z0-9]")

/** Of more than one, and of what someone does or is doing: CRIES, SCRATCHES, BITING and SITTING. */
private val Endings = listOf(
    Regex("(?<!S)S$") to "",
    Regex("(?<=[SXZO]|[CS]H)ES$") to "",
    Regex("IES$") to "Y",
    Regex("([AEIOUY].*)ING$") to "$1",
    Regex("([AEIOUY].*)ING$") to "$1E",
    Regex("([AEIOUY].*)([^AEIOU])\\2ING$") to "$1$2",
)

/** In capitals and without whose it is, which makes no difference to what it is. */
internal val String.plain: String get() = uppercase().split(' ').filterNot(Small::contains).joinToString(" ")

private val String.letters get() = replace(Signs, "")

/** Whether they are the same but for the [Endings] of their words, or of both as one word: SCRATCHES FURNITURE is, and so is BAND AID of BAND-AIDS. */
private fun String.isFormOf(other: String): Boolean {
    val (ours, theirs) = split(' ') to other.split(' ')

    return letters.sharesABase(other.letters) || ours.size == theirs.size && ours.zip(theirs).all { (one, another) -> one.letters.sharesABase(another.letters) }
}

private fun String.sharesABase(other: String) = bases.any(other.bases::contains)

/** The word, and each that it may be a form of. */
private val String.bases: List<String> get() = Endings.map { (ending, instead) -> replace(ending, instead) } + this
