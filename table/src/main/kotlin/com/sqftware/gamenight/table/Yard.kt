package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A yard of molded plastic with a track for each of its [racers], whose it is by its place in the list, from its button at the near end up
 * into a bowl of [balls] at the far end, through a gate that swings shut behind whatever pushes through it, and a side yard beside each
 * track for the balls brought back. Each ball is always in the same place in its list.
 */
@Serializable
@SerialName("yard")
data class Yard(val racers: List<Racer>, val balls: List<Ball>) : Piece {
    /**
     * A figure that its button ratchets a [step] along its track a press, up to the bowl and back again and again, so many [presses] in all. At
     * either end its head flips over its body to face the other way, but only on a hard press: on any other it starts to, and falls back.
     */
    @Serializable
    data class Racer(val step: Int = 0, val isComingBack: Boolean = false, val presses: Int = 0) {
        fun pressed(isHard: Boolean): Racer {
            val moved = copy(step = (if (isComingBack) step - 1 else step + 1).coerceIn(0, STEPS), presses = presses + 1)
            val isAtEnd = moved.step == if (isComingBack) 0 else STEPS

            return if (isAtEnd && isHard) moved.copy(isComingBack = !isComingBack) else moved
        }
    }

    /** One of [dye], in the bowl until a racer fetches it on its [track], and then pushed ahead of that racer until it is [home] in that track's side yard, as the so manyth there. */
    @Serializable
    @SerialName("YardBall")
    data class Ball(val dye: Dye, val track: Int? = null, val home: Int? = null) {
        val isInBowl: Boolean get() = track == null

        val isPushed: Boolean get() = track != null && home == null
    }

    companion object {
        /** How many presses a racer takes to get from its start to the bowl. */
        const val STEPS = 24
    }
}
