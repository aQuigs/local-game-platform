package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import kotlinx.serialization.Serializable

/** One thing that a seat may answer. */
@Serializable
sealed interface Option {
    /** One that [isPassing] lets what another did go on. */
    @Serializable
    data class Word(val says: String, val isPassing: Boolean = false) : Option

    /** One of the cards laid out for it, for which a button [says] what comes of that. */
    @Serializable
    data class OfCard(val copy: Copy, val says: String) : Option

    @Serializable
    data class OfPlayer(val seat: Seat) : Option
}

/** What a seat is asked, with the cards among its [options] laid out before it alone, and [laid] to look at besides. */
@Serializable
data class Ask(val says: String, val options: List<Option>, val laid: List<Copy> = emptyList())

/** What [by] chose. */
@Serializable
data class Answer(val by: Seat, val option: Option)

/**
 * What seats are asked at once, whoever answers first. Play [waits for][waitsFor] some of them, and where it is for none this is only there to be seen for a moment, and
 * then goes on by itself unless someone answers before. [silence] is what it comes to when time is up, where it has any, which is longer where there is [much to weigh][isLong].
 */
@Serializable
data class Question(val asks: Map<Seat, Ask>, val waitsFor: Set<Seat> = emptySet(), val silence: Answer? = null, val isLong: Boolean = false)

val OKAY = Option.Word("OK", isPassing = true)
val WAIT = Option.Word("Wait!", isPassing = true)

/** That [deed] has got as far as [question], having begun [from] a table and heard these [answers] since, null for what was seen without a word. */
@Serializable
data class Asked(val question: Question, val deed: Deed, val from: Table, val answers: List<Answer?>)
