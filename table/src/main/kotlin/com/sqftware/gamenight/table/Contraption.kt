package com.sqftware.gamenight.table

import kotlin.random.Random
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A machine of [PARTS] parts, of which so many are [built] yet, and which sets itself off one part after another once its crank is turned. Its [LoosePiece]s are
 * set in it by hand, and how each that is in place lies is in [lies]. Any other is beside the machine. [held] is the one in the hand of whoever has the
 * machine, wherever that is. Where the crank [turns], it has [turned] so many degrees, and its worst jerk was so much of a [jolt] to the board, in tenths of a
 * millimeter a second. What [is told][told] is counted, so that nothing told late counts.
 */
@Serializable
@SerialName("contraption")
data class Contraption(
    val built: Int = 0,
    val lies: Map<LoosePiece, Placement> = emptyMap(),
    val held: LoosePiece? = null,
    val turns: Boolean = false,
    val turned: Int = 0,
    val jolt: Int = 0,
    val told: Int = 0,
) : Piece {
    val isBuilt: Boolean get() = built == PARTS

    /** Whether every loose piece is in place and out of the hand, for the crank to be turned. */
    val isSet: Boolean get() = held == null && lies.keys == LoosePiece.entries.toSet()

    /** Whether the crank has gone all the way, where the gear lets go of what it pulled back. */
    val hasSnapped: Boolean get() = turned >= SNAPS

    /**
     * It as the [report] of whoever has it says it is now, or null where that cannot have come of it: one told before, or that has moved another piece than the
     * one in hand, or turned the crank back or before the machine was set.
     */
    fun after(report: Contraption): Contraption? = report.copy(built = built, turns = turns).takeIf {
        val inHand = setOf(held, report.held)

        report.told > told && report.jolt in jolt..WORST && report.turned in turned..SNAPS &&
            (report.turned == turned && report.jolt == jolt || turns && isSet && report.isSet) &&
            (LoosePiece.entries - inHand).all { report.lies[it] == lies[it] } && (report.held == null || report.held in report.lies) &&
            report.lies.values.all { lying -> lying.along in -FAR..FAR && lying.aside in -FAR..FAR }
    }

    /** It as someone who sets it with some care has it next, a piece at a time and then a turn of the crank. */
    internal fun handled(random: Random): Contraption {
        val next = copy(told = told + 1)
        val missing = LoosePiece.entries.firstOrNull { it !in lies }

        return when {
            held != null -> next.copy(held = null)
            missing != null -> next.copy(held = missing, lies = lies + (missing to missing.set.near(random)))
            turns -> next.copy(turned = (turned + random.nextInt(60, 200)).coerceAtMost(SNAPS), jolt = maxOf(jolt, random.nextInt(CAREFUL)))
            else -> next
        }
    }

    private fun Placement.near(random: Random) = Placement(along + random.nextInt(-UNSURE, UNSURE + 1), aside + random.nextInt(-UNSURE, UNSURE + 1))

    companion object {
        const val PARTS = 24

        /** How far the crank turns until it snaps, in degrees. */
        const val SNAPS = 540

        /** The worst jolt there is. */
        const val WORST = 2_000

        /** How far off its place a piece in hand may be. */
        private const val FAR = 20_000

        private const val CAREFUL = 1_100
        private const val UNSURE = 150
    }
}

/** How a loose piece lies, by the two numbers that its place has for it, in thousandths. */
@Serializable
data class Placement(val along: Int, val aside: Int = 0)

/** What lies loose in a [Contraption], in the order that it goes off, and how each lies where it is [set] well. */
@Serializable
enum class LoosePiece(val set: Placement) {
    /** How far it swings forward on its rod, in radians, and how far along that it hangs to the right, in centimeters. */
    BOOT(Placement(-120)),

    /** How far it tips forward, in radians. It has a marble in it. */
    BUCKET(Placement(30)),

    /** How far down its slope and to the right of that it lies from its dent, in centimeters. */
    MARBLE(Placement(400)),

    /** How much of its foot is on the board, and how far that is toward the player, in centimeters. */
    DIVER(Placement(500)),

    /** How far to the right its ring hangs over the tip of its post, where it slips off at 1. */
    CAGE(Placement(500)),
}

/** A part of a [Contraption] that moves as it goes off, in the order that they first do. The hand is on the rod that knocks it up. */
@Serializable
enum class MovingPart { SIGN, BOOT, BUCKET, MARBLE, HAND, THING, SECOND_MARBLE, BOARD, DIVER, POST, CAGE }

/**
 * A [Contraption] as it goes off, from when its crank snapped: the [ways] of the parts that move, as they are seen from then on, [FRAMES] a second. It is settled
 * before it starts, for every screen to show the same. What the machine beside it was [told][Contraption.told] sets it apart from another just like it.
 */
@Serializable
@SerialName("chainReaction")
data class ChainReaction(val ways: Map<MovingPart, Way>) : Piece {
    val millis: Int get() = (ways.values.maxOfOrNull { it.from + it.frames } ?: 0) * 1000 / FRAMES

    companion object {
        const val FRAMES = 30
    }
}

/**
 * How a part moves over so many [frames], the first of which is number [from]: where the point is that it turns about, in hundredths of a centimeter to the
 * [right], [up] and [near] from the far left corner of the board, and how it is turned, in thousandths of a radian: [lean] to the left as its player sees it, and
 * then [tip] away from them. Each has a number a frame, or one where it stays the same.
 */
@Serializable
data class Way(val from: Int, val frames: Int, val right: List<Int>, val up: List<Int>, val near: List<Int>, val tip: List<Int>, val lean: List<Int>)
