package com.sqftware.gamenight.table

import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The monkeys of a barrel of them, flat plastic figures whose two arms each end in a hook, seen from the front with the felt they lie on at an
 * angle: each lies where it fell, is of the chain that a [Move.Hold] carries, arm in arm from the [hand] that has the first by a hook, or falls.
 * The barrel that stands behind them is held over the felt to pour them out, [tip]ped so many tenths of a degree counterclockwise on its way
 * there and back. [catches] and [landings] count how often a hook has been heard to catch and a monkey to land.
 */
@Serializable
@SerialName("monkeys")
data class Monkeys(val monkeys: List<Monkey>, val hand: Hand? = null, val tip: Int = 0, val catches: Int = 0, val landings: Int = 0) : Piece {
    /**
     * One monkey: its middle is so far to the right and up from the near left corner of the felt, in tenths of a millimeter as seen, and it is
     * turned so many tenths of a degree counterclockwise from how its picture has it. One that lies is seen as much flatter as the felt is.
     */
    @Serializable
    @SerialName("Monkey")
    data class Monkey(val x: Int, val y: Int, val turn: Int = 0, val pose: Pose = Pose.LYING) {
        /** In millimeters. */
        val at: Vector get() = point(x, y)

        val isOfChain: Boolean get() = pose == Pose.HOOKED || pose == Pose.HANGING
    }

    /** How a monkey is: one that is hooked is of the chain, but still lies on the felt until it is lifted. */
    @Serializable
    @SerialName("MonkeyPose")
    enum class Pose { LYING, HOOKED, HANGING, FALLING }

    /** Where the hook that the chain hangs by is held, as a monkey's middle is told. */
    @Serializable
    @SerialName("MonkeysHand")
    data class Hand(val x: Int, val y: Int) {
        /** In millimeters. */
        val at: Vector get() = point(x, y)
    }

    companion object {
        // All in millimeters
        /** How much is in sight at the least, from the near left corner of the felt. */
        const val WIDE = 200
        const val HIGH = 280

        /** How far up the felt a monkey comes to lie at most, which is where one that hangs higher has its shadow. */
        const val BACK = 72.0

        /** How much flatter than from above the felt is seen, and all that lies on it. */
        const val FLAT = 0.72

        const val ALL = 12

        /** As many as there are of a millimeter where a monkey is. */
        const val FINE = 10.0

        /** Of monkey.webp, whose hooks are 50 mm apart, which is how far under the last each monkey of a chain hangs in films of the toy: so many pixels to a millimeter, and its body's middle. */
        const val PER_MM = 5.16
        val MIDDLE = Vector(215.0, 125.0)

        /** The inside of the hook of its right arm, which opens downward, and of its left, upward, from its middle, to the right and up. */
        val HOOKS = listOf(Vector(345.0, 85.0), Vector(88.0, 108.0)).map { Vector(it.x - MIDDLE.x, MIDDLE.y - it.y) * (1 / PER_MM) }

        /** How far the chain reaches down with each monkey on it, which is from one of its hooks to the other. */
        val REACH = (HOOKS[0] - HOOKS[1]).length

        /** How tall the barrel is. */
        const val BARREL = 121.0

        /** How far the barrel is tipped to pour, in tenths of a degree counterclockwise, where its middle is then, over the felt, and where it is as it stands at the back. */
        const val TIPPED = 1600
        val POURS = Vector(118.0, 208.0)
        val STANDS = Vector(152.0, 147.0)

        /** Where the middle of the barrel is on its way between the two, tipped so far. */
        fun barrel(tip: Int): Vector = STANDS + (POURS - STANDS) * (tip / TIPPED.toDouble())

        /** Where a [part] of a monkey is seen, so far from its middle in its picture, to the right and up, once it is turned by [radians] with its middle [at] a place. */
        fun seen(at: Vector, part: Vector, radians: Double, isFlat: Boolean): Vector = part.spun(radians).let { at + if (isFlat) Vector(it.x, it.y * FLAT) else it }

        /** How far up from the front edge of the felt has to be in sight for a chain of so many to hang over any monkey that lies, with as much room over the hand as one more would take. */
        fun room(hanging: Int): Double = BACK + (hanging + 1) * REACH

        /** Where what is told so finely is, and how finely a length is told. */
        fun point(x: Int, y: Int): Vector = Vector(x / FINE, y / FINE)

        fun fine(length: Double): Int = (length * FINE).roundToInt()

        /** Where the finger of a hold of them is, and that hold with its finger [at] a point. */
        fun finger(hold: Move.Hold): Vector = point(hold.x, hold.y)

        fun held(hold: Move.Hold, at: Vector): Move.Hold = hold.copy(x = fine(at.x), y = fine(at.y))
    }
}
