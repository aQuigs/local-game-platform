package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A yard of molded plastic with a track for each of its [racers], whose it is by its place in the list, from its button at the near end up
 * into a bowl of [balls] at the far end, through a gate that swings shut behind whatever pushes through it, and a side yard beside each
 * track for the balls brought back, walled off from it but at its near end. Each ball is always in the same place in its list.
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
        /** How far up the yard its middle is. */
        val y: Double get() = START + step * LENGTH / STEPS

        /** How far up the yard it reaches, from its back to its front. */
        val span: ClosedFloatingPointRange<Double> get() = if (isComingBack) y - NOSE..y + TAIL else y - TAIL..y + NOSE

        fun pressed(isHard: Boolean): Racer {
            val moved = copy(step = (if (isComingBack) step - 1 else step + 1).coerceIn(0, STEPS), presses = presses + 1)
            val isAtEnd = moved.step == if (isComingBack) 0 else STEPS

            return if (isAtEnd && isHard) moved.copy(isComingBack = !isComingBack) else moved
        }
    }

    /** One of [dye] whose middle is [x], [y] and [z] millimeters across, up and above the yard as the rest of it is measured, until it [isHome] in a side yard. */
    @Serializable
    @SerialName("YardBall")
    data class Ball(val dye: Dye, val x: Int, val y: Int, val z: Int, val isHome: Boolean = false)

    // In centimeters across the yard from its middle and up it from the near edge of its buttons
    companion object {
        /** How many presses a racer takes to get from its start to the bowl. */
        const val STEPS = 24

        /** How far each track is from the middle, how far up a racer starts, how much further it goes to turn in the bowl, and where the gates are. */
        const val TRACK = 3.8
        private const val START = 10.0
        private const val LENGTH = 28.7
        const val GATE = 29.6

        /** Where the wall between each track and its side yard ends nearest the buttons, past which a ball pushed down the track rolls out into the side yard. */
        const val WALL = 17.3

        /** How near the middle of its track a ball goes through the gate. */
        const val LANE = 1.0

        /** How far a racer reaches ahead to its nose and back to its tail, and half how wide it is. */
        const val NOSE = 3.6
        const val TAIL = 2.5
        const val HALF = 1.4

        /** How far a ball reaches from its middle. */
        const val BALL = 1.85
    }
}
