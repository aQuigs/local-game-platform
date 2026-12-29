package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.sin
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Round spots to keep a finger on, each a seat's own on a screen of its own, on whatever lies under them in their pile. A finger that goes down on its spot is put
 * there by a [Move.Touch], and one that is lifted or slides off has let go. If they wander, they do so once they have been held for so many [seconds], each screen
 * moving them by itself, ever faster and smaller. [phase] is where they set off to.
 */
@Serializable
@SerialName("fingerSpots")
data class FingerSpots(val spots: List<FingerSpot>, val seconds: Int? = null, val phase: Int = 0) : Piece {
    /** Where the spot numbered [index] is and how large, in thousandths of how wide the board is that it lies on, once they have been held for so many [millis], as in the page's spots.js. */
    fun at(index: Int, millis: Long): Round {
        val gone = ((millis - STILL) / 1000.0).coerceAtLeast(0.0)
        // How far along its way it is, which it goes ever faster until it is as fast as it gets
        val way = phase + index * 2.4 + if (gone <= FASTEST_AFTER) gone * (0.5 + 0.02 * gone) else 52 + 2.1 * (gone - FASTEST_AFTER)
        val far = (gone / FAR_AFTER).coerceAtMost(1.0)

        return Round(MIDDLE + sin(way * 1.1) * 330 * far, spots[index].y + sin(way * 1.7) * 130 * far, LARGE - 45 * (gone / FASTEST_AFTER).coerceAtMost(1.0))
    }

    /** A circle around [x] to the right and [y] down. */
    data class Round(val x: Double, val y: Double, val radius: Double)

    companion object {
        /** How much further than its edge a finger may roll before it is off its spot. */
        const val SLACK: Double = 45.0

        /** How wide what they lie on is, and how high with the room under that. */
        const val WIDE: Double = 1000.0
        const val HIGH: Double = 1250.0

        private const val MIDDLE = WIDE / 2
        private const val LARGE = 130.0

        /** How many milliseconds they stay where they are, how many seconds after that they are as far off as they go, and as fast and small. */
        private const val STILL = 4_000
        private const val FAR_AFTER = 12.0
        private const val FASTEST_AFTER = 40.0
    }
}

/** One of the [FingerSpots], which is [seat]'s to keep a finger on, so far down in the middle at first, in a color of its own unless it is printed on what it lies on. */
@Serializable
data class FingerSpot(val seat: Seat, val isDown: Boolean = false, val dye: Dye? = null, val y: Int = 500)

/** A dartboard with darts [stuck] in it, and perhaps one that [flies] at its middle. */
@Serializable
@SerialName("dartboard")
data class Dartboard(val stuck: List<Dart> = emptyList(), val flies: Flight? = null) : Piece {
    /** One that is stuck [x] to the right and [y] down, in thousandths of the board's width, and leans so many degrees clockwise. */
    @Serializable
    data class Dart(val x: Int, val y: Int, val turn: Int)

    /** That of a dart which takes so many [millis] from below the board, [from] so far across it. */
    @Serializable
    data class Flight(val millis: Int, val from: Int)
}
