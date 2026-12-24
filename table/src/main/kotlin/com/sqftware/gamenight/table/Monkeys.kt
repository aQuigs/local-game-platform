package com.sqftware.gamenight.table

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The monkeys of a barrel of them, flat plastic figures whose two arms each end in a hook, seen from the front with the felt they lie on at an
 * angle: each lies where it fell, is of the chain that hangs arm in arm from the [hand] that has the first by a hook, or falls. It tells all of
 * how they move, so that any device goes on from it ([ticked]): where each is in thousandths of a millimeter and of a degree, so that none is
 * jolted, and how fast in whole ones a second. The barrel that stands behind them is held over the felt to pour them out, [tip]ped so far
 * counterclockwise on its way there and back. [catches] and [landings] count how often a hook has been heard to catch and a monkey to land. A
 * chain that lost a monkey, or has them all, [hangs] on for so many ticks more for all to see and is then put down: it [kept] so many, or none
 * where it was let go, and until that is cleared no finger picks up another. The hook at the end of the chain [isClear] once it has been over all
 * that lie around it, and only then catches one of them, as it comes up under an arm.
 */
@Serializable
@SerialName("monkeys")
data class Monkeys(val monkeys: List<Monkey>, val hand: Hand? = null, val tip: Int = 0, val catches: Int = 0, val landings: Int = 0, val hangs: Int = 0, val kept: Int? = null, val isClear: Boolean = false) : Piece {
    /**
     * One monkey: its middle is so far to the right and up from the near left corner of the felt, turned so far counterclockwise from how its
     * picture has it, and goes and turns so fast each second. One that lies is seen as much flatter as the felt is. One of the chain is the
     * [link] of that number from the hand down and hangs [by] the hook of that number. Its [lip] is only for an app before version 144.
     * One with a [floor], so far up the felt, still lies on it though a hook has it, or else falls to it.
     */
    @Serializable
    @SerialName("Monkey")
    data class Monkey(val x: Int, val y: Int, val turn: Int = 0, val link: Int = 0, val by: Int = 0, val lip: Int = 0, val floor: Int? = null, val dx: Int = 0, val dy: Int = 0, val spin: Int = 0) {
        val at: Vector get() = point(x, y)

        val isOfChain: Boolean get() = link > 0

        /** Whether it lies where it fell, with no hook on it. */
        val isLying: Boolean get() = !isOfChain && floor == null

        /** Where the inside of each of its hooks is seen. */
        val hooks: List<Vector> get() = HOOKS.map { seen(at, it, radians(turn), if (isLying) FLAT else 1.0) }
    }

    /** Where the hook that the chain hangs by is held, as a monkey's middle is told, and how fast it goes after the finger each second. */
    @Serializable
    @SerialName("MonkeysHand")
    data class Hand(val x: Int, val y: Int, val dx: Int = 0, val dy: Int = 0) {
        val at: Vector get() = point(x, y)
    }

    val hanging: Int get() = monkeys.count { it.isOfChain }

    val isWhole: Boolean get() = monkeys.size == ALL && monkeys.all { it.isOfChain && it.floor == null }

    val isAtRest: Boolean get() = hand == null && monkeys.all { it.isLying }

    /** Whether a finger still does anything with it, which none does once its chain hangs on or is put down: it goes on by itself from there. */
    val isOpen: Boolean get() = hangs == 0 && kept == null

    /**
     * Whether whoever holds what was [before] can have made this of it, in however many ticks: the same monkeys beside the same barrel, of which
     * no more have left where they lay than a finger picked up and hooks caught, and no more have come to lie than landed, with what is counted
     * never less. It ends as its holder's part does: with a chain that has only begun to hang on, or was let go for nothing, which takes one
     * that was in hand there or picked up since, so not once more where the next turn has all as it left them.
     * This keeps out what is stale or out of order, and trusts friends: one made by hand may claim all twelve.
     */
    fun follows(before: Monkeys): Boolean {
        val caught = catches - before.catches
        val pairs = before.monkeys.zip(monkeys)
        val taken = pairs.count { (was, now) -> was.isLying && now != was }
        val landed = pairs.count { (was, now) -> now.isLying && now != was }
        val isLetGo = kept == 0 && hand == null && (before.hand != null || taken > 0 || landings > before.landings)

        return before.isOpen && monkeys.size == before.monkeys.size && tip == before.tip && (hand == null) == (hanging == 0) &&
            (hangs == 0 || hangs == HANGS && hand != null) && (kept == null || isLetGo) &&
            caught >= 0 && taken <= caught + (if (before.hand == null) 1 else 0) && landed <= landings - before.landings
    }

    companion object {
        /** How many ticks there are to a second, how long each is, and how many of them a chain hangs on before it is put down. */
        const val SECOND = 20
        const val TICK = 1.0 / SECOND
        const val HANGS = 30

        /** In how many parts its holder's screen has a tick go, each from where the finger is by then, so that the chain is not seen to come late after it. */
        const val PARTS = 3

        // All in millimeters
        /** How much is in sight at the least, from the near left corner of the felt. */
        const val WIDE = 200
        const val HIGH = 280

        /** How far up the felt a monkey comes to lie at most, which is where one that hangs higher has its shadow. */
        const val BACK = 72.0

        /** How much flatter than from above the felt is seen, and all that lies on it. */
        const val FLAT = 0.72

        const val ALL = 12

        /** As many as there are of a millimeter, or of a degree, in where a piece tells its monkeys are: so many that a device which goes on from it does not jolt the chain. */
        const val FINE = 1000.0

        /** Of monkey.webp, whose hooks are 50 mm apart, which is how far under the last each monkey of a chain hangs in films of the toy: so many pixels to a millimeter, and its body's middle. */
        const val PER_MM = 5.16
        val MIDDLE = Vector(215.0, 125.0)

        /** The inside of the hook of its right arm, which opens downward, and of its left, upward, from its middle, to the right and up. */
        val HOOKS = listOf(Vector(345.0, 85.0), Vector(88.0, 108.0)).map { Vector(it.x - MIDDLE.x, MIDDLE.y - it.y) * (1 / PER_MM) }

        /** How far the chain reaches down with each monkey on it, which is from one of its hooks to the other. */
        val REACH = (HOOKS[0] - HOOKS[1]).length

        const val BARREL = 121.0

        /** How far the barrel is tipped to pour, counterclockwise, where its middle is then, over the felt, and where it is as it stands at the back. */
        const val TIPPED = 160_000
        val POURS = Vector(118.0, 208.0)
        val STANDS = Vector(152.0, 147.0)

        fun barrel(tip: Int): Vector = STANDS + (POURS - STANDS) * (tip / TIPPED.toDouble())

        /** Where a [part] of a monkey is seen, so far to the right and up from the point of its picture that is [at] a place, once it is turned by [radians] and seen so [flat]. */
        fun seen(at: Vector, part: Vector, radians: Double, flat: Double): Vector = part.spun(radians).let { at + Vector(it.x, it.y * flat) }

        /** How far up from the front edge of the felt has to be in sight for a chain of so many to hang over any monkey that lies, with as much room over the hand as one more would take. */
        fun room(hanging: Int): Double = BACK + (hanging + 1) * REACH

        /** Where what is told so finely is, how finely a length is told, and an angle either way, of which a degree has so many [parts]. */
        fun point(x: Int, y: Int): Vector = Vector(x / FINE, y / FINE)

        fun fine(length: Double): Int = (length * FINE).roundToInt()

        fun radians(told: Int, parts: Double = FINE): Double = told * PI / (180 * parts)

        fun degrees(radians: Double, parts: Double = FINE): Int = (radians * 180 / PI * parts).roundToInt()
    }
}
