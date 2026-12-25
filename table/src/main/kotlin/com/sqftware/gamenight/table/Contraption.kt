package com.sqftware.gamenight.table

import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A machine of [PARTS] parts, of which so many are [built] yet, and which sets itself off one part after another once its crank is turned. Its [LoosePiece]s are
 * set in it by hand, and how each that is in place lies is in [lies]. Any other is beside the machine. [held] is the one in the hand of whoever has the
 * machine, wherever that is. Its crank has [turned] so many degrees, and its worst jerk was so much of a [jolt] to the board, in tenths of a millimeter a
 * second. What [is told][told] is counted, so that nothing told late counts, and so are the pieces that [fell][falls] as a hand let go of them. Until anything
 * else is done with it, [slip] is how the last of those did. Around it stand those [beside] it, by their pictures, which only a view tells.
 */
@Serializable
@SerialName("contraption")
data class Contraption(
    val built: Int = 0,
    val lies: Map<LoosePiece, Placement> = emptyMap(),
    val held: LoosePiece? = null,
    val turned: Int = 0,
    val jolt: Int = 0,
    val told: Int = 0,
    val falls: Int = 0,
    val slip: ChainReaction? = null,
    val beside: Map<Int, Standing> = emptyMap(),
) : Piece {
    val isBuilt: Boolean get() = built == PARTS

    /** It by itself, as whoever has it in hand tells of it: not how a piece fell, nor who stands around. */
    val alone: Contraption get() = copy(slip = null, beside = emptyMap())

    /** Whether every loose piece is in place and out of the hand, for the crank to be turned. */
    val isSet: Boolean get() = held == null && lies.keys == LoosePiece.entries.toSet()

    /** Whether the crank has gone all the way, where the gear lets go of what it pulled back. */
    val hasSnapped: Boolean get() = turned >= SNAPS

    /** It with its next part on, as the [report] of whoever builds it says, or null if that says anything else. One told late says nothing new, so it needs no count. */
    fun builtBy(report: Contraption): Contraption? = copy(built = built + 1).takeIf { !isBuilt && report == it.copy(told = report.told) }

    /**
     * It as the [report] of whoever sets it says it is now, or null where that cannot have come of it: one told before, or that has moved another piece than the
     * one in hand, or turned the crank back or before the machine was set.
     */
    fun after(report: Contraption): Contraption? = report.alone.copy(built = built, falls = falls).takeIf {
        report.told in told + 1..told + UNTOLD && report.jolt in jolt..WORST && report.turned in turned..SNAPS &&
            (report.turned == turned && report.jolt == jolt || isSet && report.isSet) &&
            movedBy(report).all { it == report.held || it == letGoBy(report) } && (report.held == null || report.held in report.lies) &&
            report.lies.values.all { lying -> lying.along in -FAR..FAR && lying.aside in -FAR..FAR }
    }

    /** The piece that a hand has let go of by the time of a [report]. A quick one may have picked it up and put it down before that was told. */
    fun letGoBy(report: Contraption): LoosePiece? = when {
        held != null -> held.takeIf { it != report.held }
        report.held == null -> movedBy(report).singleOrNull()
        else -> null
    }

    private fun movedBy(report: Contraption) = LoosePiece.entries.filter { report.lies[it] != lies[it] }

    /** It as someone who builds it, or sets it with some care, has it next, a part or a piece at a time and then a turn of the crank. */
    internal fun handled(random: Random): Contraption {
        val next = alone.copy(told = told + 1)
        val missing = LoosePiece.entries.firstOrNull { it !in lies }

        return when {
            !isBuilt -> next.copy(built = built + 1)
            held != null -> next.copy(held = null)
            missing != null -> next.copy(held = missing, lies = lies + (missing to missing.set.near(random)))
            else -> next.copy(turned = (turned + random.nextInt(60, 200)).coerceAtMost(SNAPS), jolt = maxOf(jolt, random.nextInt(CAREFUL)))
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

        /** How many reports may have gone missing before one that comes. Any further on would leave no numbers for whoever has it next. */
        private const val UNTOLD = 1_000

        private const val CAREFUL = 1_100
        private const val UNSURE = 150
    }
}

/** How a loose piece lies, by the two numbers that its place has for it, in [FINE] parts. */
@Serializable
data class Placement(val along: Int, val aside: Int = 0) {
    companion object {
        const val FINE = 1000
    }
}

/** Where a pawn stands on the board of a [Contraption], as far to the [right] and [near] as so many hundredths of a centimeter, turned so many degrees. */
@Serializable
data class Standing(val right: Int, val near: Int, val turn: Int = 0)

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

/** A part of a [Contraption] that is seen to move as it goes off, by its [number] among all of them, in the order that they first do. */
@Serializable
enum class MovingPart(val number: Int) { SIGN(6), BOOT(8), BUCKET(10), MARBLE(11), HAND(15), SECOND_MARBLE(18), BOARD(19), DIVER(20), POST(23), CAGE(24) }

/** What is heard of a [Contraption] as one thing in it hits another. */
@Serializable
enum class Clack {
    /** The stop sign springs into the boot. */
    SNAP,

    /** The boot kicks the bucket. */
    KICK,

    /** The bucket comes down on the top stair. */
    TIP,

    /** A marble comes down on a stair, or on what is as hard. */
    STEP,

    /** One bounces on the floor of the bathtub. */
    TUB,

    /** One comes down on the end of the diving board, which slaps down under it. */
    BOARD,

    /** The diver comes down in the washtub. */
    DIVE,

    /** The ring of the cage catches on a tooth of its post on the way down. */
    TOOTH,

    /** The cage lands on the board. */
    CAGE,

    /** A loose piece falls onto the board. */
    FALL,
}

/** That a [clack] is heard so many milliseconds after the crank snapped, so many percent as [loud] as at its hardest. */
@Serializable
data class Clacked(val clack: Clack, val at: Int, val loud: Int = 100)

/**
 * A [Contraption] as it goes off, from when its crank snapped: the [ways] of the parts that move, as they are seen from then on, [FRAMES] a second, and what is
 * [heard] of them, but for how a marble rolls, which goes by how it is seen to. It is settled before it starts, for every screen to show the same. What the
 * machine beside it was [told][Contraption.told] sets it apart from another just like it.
 */
@Serializable
@SerialName("chainReaction")
data class ChainReaction(val ways: Map<MovingPart, Way>, val heard: List<Clacked> = emptyList()) : Piece {
    val millis: Int get() = (ways.values.maxOfOrNull { it.from + it.frames } ?: 0) * 1000 / FRAMES

    /** How fast what rolls on something goes, so many frames after it was set off, in centimeters a second. */
    fun rolling(frame: Float): Float = ways.values.maxOf { it.rolling(frame - it.from) }

    companion object {
        const val FRAMES = 30
    }
}

/**
 * How a part moves over so many [frames], the first of which is number [from]: where the point is that it turns about, in hundredths of a centimeter to the
 * [right], [up] and [near] from the far left corner of the board, and how it is turned, in thousandths of a radian: [lean] to the left as its player sees it, and
 * then [tip] away from them. Each has a number a frame, or one where it stays the same. A marble [rolls] on something from the first of two frames to the last.
 */
@Serializable
data class Way(val from: Int, val frames: Int, val right: List<Int>, val up: List<Int>, val near: List<Int>, val tip: List<Int>, val lean: List<Int>, val rolls: List<Int> = emptyList()) {
    /** How fast it rolls on something so many frames after its first, in centimeters a second, or 0 while it does not. */
    fun rolling(frame: Float): Float {
        val (first, last) = rolls.ifEmpty { return 0f }
        if (frame < first + 1 || frame > last) return 0f
        val (right, up, near) = at(frame).zip(at(frame - 1)) { now, before -> now - before }

        return sqrt(right * right + up * up + near * near) * ChainReaction.FRAMES
    }

    /** Where it is so many frames after its first, in centimeters and radians, as a [ContraptionPlan] has a place. It waits in its first and stays in its last. */
    fun at(frame: Float): List<Float> {
        val within = frame.coerceIn(0f, frames - 1f)
        val (before, by) = within.toInt() to within % 1

        return listOf(right to 100, up to 100, near to 100, tip to 1000, lean to 1000).map { (numbers, fine) ->
            val now = numbers[before.coerceAtMost(numbers.lastIndex)]

            (now + (numbers[(before + 1).coerceAtMost(numbers.lastIndex)] - now) * by) / fine
        }
    }
}
