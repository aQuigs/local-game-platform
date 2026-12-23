package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The fingers of one hand, but for the thumb. */
enum class Finger { INDEX, MIDDLE, RING, PINKY }

/**
 * A vinyl sheet of dots, [ACROSS] to a row from the first seat's left and [ROWS] rows away from its end, each of the [colors] down a column of its
 * own, with whose finger is [held] on each, and a spinner beside it whose arrow has come to rest so many [degrees] clockwise from straight up, on the
 * [call]. A dot is numbered across each row in turn, from the first seat's end. It lies between its players, for the one whose [turn] it is, or it
 * [isApart], shown to each seat on a device of its own to play on, for all those [landing] at once until they have.
 */
@Serializable
@SerialName("mat")
data class Mat(val held: List<Fingertip?>, val turn: Seat?, val call: Call, val degrees: Int, val landing: Set<Seat>? = null) : Piece {
    val isApart: Boolean get() = landing != null

    /** The fingers called that have yet to land. */
    val called: List<Fingertip> get() = (landing ?: setOfNotNull(turn)).map { Fingertip(it, call.finger) }

    /** Whether [seat] still plays on it. */
    fun isPlayedBy(seat: Seat): Boolean = (called + held).any { it?.seat == seat }

    @Serializable
    data class Fingertip(val seat: Seat, val finger: Finger)

    /** A [finger] of whoever is called, to put on a dot of [dye]. */
    @Serializable
    data class Call(val finger: Finger, val dye: Dye)

    companion object {
        const val ACROSS = 4
        const val ROWS = 6
        const val DOTS = ACROSS * ROWS

        val colors = listOf(Dye.RED, Dye.BLUE, Dye.YELLOW, Dye.GREEN)

        fun colorOf(dot: Int): Dye = colors[dot % ACROSS]
    }
}
