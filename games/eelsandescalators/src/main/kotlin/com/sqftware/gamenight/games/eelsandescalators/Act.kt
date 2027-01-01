package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.Seat
import kotlinx.serialization.Serializable

/** What a player does, or answers where they are asked. */
@Serializable
sealed interface Act {
    @Serializable
    data object Rolls : Act
    @Serializable
    data object EndsTurn : Act

    /** Puts the pawn of [seat] on [space]. */
    @Serializable
    data class Goes(val seat: Seat, val space: Int) : Act

    /** Plays [copy], [on] someone where it is played on anyone. */
    @Serializable
    data class Plays(val copy: Copy, val on: Seat? = null) : Act

    /** Uses their character, [on] someone where that is done to anyone. */
    @Serializable
    data class Uses(val on: Seat? = null) : Act

    /** Lays [ride] with an end on [square]: the one that it is entered at, and then the other. */
    @Serializable
    data class Lays(val ride: Ride, val square: Int) : Act

    @Serializable
    data class Picks(val ride: Ride) : Act
    @Serializable
    data class PicksSeat(val seat: Seat) : Act
    @Serializable
    data class DrawsFrom(val pack: Pack) : Act
    @Serializable
    data class Discards(val copy: Copy) : Act

    /** Any other answer. */
    @Serializable
    data class Says(val word: String) : Act
}

internal val OKAY = Act.Says("OK")
internal val STAY = Act.Says("Stay")
internal val NO = Act.Says("Not now")
internal val WAIT = Act.Says("Wait!")
internal val BACK = Act.Says("Back")
internal val DONE = Act.Says("Done")
internal val BACKWARD = Act.Says("Backward")
internal val FORWARD = Act.Says("Forward")
internal val TWO_MORE_EELS = Act.Says("Two more Eels")
internal val TWO_EEL_CARDS = Act.Says("Draw two Eel cards")

@Serializable
data class Answer(val by: Seat, val act: Act)

/** What a seat is asked, with all that it may answer, the mildest first. */
@Serializable
data class Ask(val says: String, val acts: List<Act>) {
    /** What comes of saying nothing. */
    val silence: Act get() = acts.first()
}

/**
 * What seats are asked at once, whoever answers first. Play [waits for][waitsFor] some of them, and where it is for none, this is only a moment in which what happened
 * is seen, which then passes by itself unless someone answers before. Where it [hurries], whoever takes too long answers by their [silence][Ask.silence], and has longer where
 * there is [much to weigh][isLong]. One that is for a seat [alone] has a time of its own, even where the next is asked the same.
 */
@Serializable
data class Question(val asks: Map<Seat, Ask> = emptyMap(), val waitsFor: Set<Seat> = asks.keys, val hurries: Boolean = false, val isLong: Boolean = false, val alone: Seat? = null)

/** That what [act] sets off has got as far as [question], having begun [from] a table and heard these [answers] since, null for what was only to be seen. */
@Serializable
data class Asked(val question: Question, val act: Answer, val from: EelsState, val answers: List<Answer?>)
