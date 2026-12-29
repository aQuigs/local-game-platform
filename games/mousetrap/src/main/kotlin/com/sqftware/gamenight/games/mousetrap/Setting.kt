package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.sin
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.MovingPart
import com.sqftware.gamenight.table.Vector3
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign

/** How each loose piece lies, in centimeters and radians from where it sits square. */
internal data class Setting(
    /** How far the boot swings toward the bucket, or hangs back toward the stop sign behind it, and how far to the right along its rod it hangs. */
    val boot: Double,
    val bootAside: Double,
    /** How far the bucket tips toward the stairs. */
    val bucket: Double,
    /** How far down its slope, and to the right of it, the second marble lies from the dent in the thing-a-ma-jig that holds it. */
    val marble: Double,
    val marbleAside: Double,
    /** How much of the diver's foot is on the board, from 0 to 1, and how far it is toward the player from the middle of the board. */
    val diver: Double,
    val diverAside: Double,
    /** How far to the right the ring of the cage hangs over the tip of its post, where it slips off at 1. */
    val cage: Double,
) {
    /**
     * Once the board is knocked so hard, in centimeters a second, or only let be: what sits lightly shifts, and every piece that did not stay falls. A
     * hand that lets go of a piece finds out in the same way whether it stays.
     */
    fun knocked(hard: Double = 0.0): Pair<Setting, Set<LoosePiece>> {
        val tipped = creep(bucket, hard * 0.22, Bucket.HOLD, { it > 0.5 || it < Bucket.BACK }) { at, _ -> Bucket.TIPS * sin(at) }
        val rolled = creep(marble, hard * 0.22, Seat.DRAG, { it > Seat.rim(marbleAside) }) { _, _ -> 0.0 }
        val slid = creep(cage, hard * 0.55 * if (cage < 0) -1 else 1, Ring.GRIP, { abs(it) > 1 }) { at, _ -> Ring.SLIDES * at }

        val lying = tipped.at.coerceAtLeast(Bucket.BACK)
        val shifted = copy(
            boot = boot.coerceIn(Boot.BACK, min(Boot.HANGS - hard * 0.015, Boot.meets(lying) - 0.01)),
            bootAside = bootAside.coerceAtMost(Boot.ASIDE),
            bucket = lying,
            marble = rolled.at,
            cage = slid.at,
        )

        val fallen = setOfNotNull(
            LoosePiece.BUCKET.takeIf { tipped.at > 0 && tipped.hasSlipped },
            LoosePiece.MARBLE.takeIf { rolled.hasSlipped || abs(marbleAside) > Seat.WIDE },
            LoosePiece.DIVER.takeIf { diver !in 0.1 + hard * 0.012..0.93 - hard * 0.012 || abs(diverAside) > 1.25 - hard * 0.024 },
            LoosePiece.CAGE.takeIf { slid.hasSlipped },
            LoosePiece.BOOT.takeIf { bootAside < hard * 0.02 - Boot.ASIDE },
        )

        return shifted to fallen
    }

    /** How a part of the trap stands while it waits to go off. */
    fun pose(part: MovingPart): Pose = when (part) {
        MovingPart.SIGN -> Pose(at(10.6, 13.4, 41.7))
        MovingPart.BOOT -> Boot.pose(boot, bootAside)
        MovingPart.BUCKET -> Pose(Bucket.pivot, tip = bucket)
        MovingPart.MARBLE -> Pose(Bucket.marble(bucket))
        MovingPart.HAND -> Pose(rod)
        MovingPart.SECOND_MARBLE -> Seat.pose(marble, marbleAside)
        MovingPart.BOARD -> Pose(Board.pivot, lean = Board.TILT)
        MovingPart.DIVER -> Pose(Diver.standing(diver, diverAside), lean = Board.TILT)
        MovingPart.POST -> Pose(Ring.foot)
        MovingPart.CAGE -> Ring.pose(cage)
    }
}

/** Something that friction holds until it is pushed hard enough, once it has come to rest or has slipped off: where, how fast, and by what way. */
internal class Crept(val at: Double, val speed: Double, val hasSlipped: Boolean, val way: List<Double>)

/** How fast something goes a step later that is [pushed] along what it lies on, whose [grip] holds it until the push is stronger, and slows it once it slides. */
internal fun dragged(speed: Double, pushed: Double, grip: Double): Double {
    if (speed == 0.0 && abs(pushed) <= grip) return 0.0
    val next = speed + (pushed - sign(if (speed == 0.0) pushed else speed) * grip) * STEP

    return if (speed * next < 0) 0.0 else next
}

/**
 * Lets something creep from where it lies, at a [speed] it was knocked to, with a [push] at each place and time against the [grip] of what it lies on, all by
 * its own weight, until it lies still or is so far that it has [slipped][slips].
 */
internal fun creep(from: Double, speed: Double, grip: Double, slips: (Double) -> Boolean, push: (at: Double, time: Double) -> Double): Crept {
    var at = from
    var going = speed
    val way = mutableListOf(at)

    for (step in 0 until LONGEST) {
        val next = dragged(going, push(at, step * STEP), grip)
        if (going == 0.0 && next == 0.0 && step * STEP > SHAKEN) break

        going = next
        at += going * STEP
        way += at
        if (slips(at)) return Crept(at, going, true, way)
    }

    return Crept(at, going, false, way)
}

/** How many steps something may creep for, and how long it is watched for another push once it lies still, in seconds. */
private const val LONGEST = 2400
private const val SHAKEN = 0.4

internal object Boot {
    private val pivot = at(10.6, 18.0, 39.3)

    /** How far the boot can hang back until it leans on the stop sign, and forward by the friction of its rod. */
    const val BACK = -0.27
    const val HANGS = 0.37

    /** How far along its rod it can be, to where its left end slips off and to where the bell stops it on the right. */
    const val ASIDE = 1.1

    /** What it weighs, how far under its rod that is, how hard it is to turn, and how far down the stop sign meets it and its toe is. */
    const val HEAVY = 4.0
    const val MIDDLE = 3.4
    const val INERTIA = 72.0
    const val STRUCK = 4.1
    const val TOE = 5.1

    /** How far past its own rest the stop sign meets the back of a boot that hangs so far aside: by its top as it swings forward, by its heel as it hangs back. */
    fun back(boot: Double, aside: Double) = 1.5 + (if (boot > 0) 3.1 else 5.3) * boot + 0.33 * aside

    /** How far the boot has swung when its toe meets the rim of a bucket that tips so far. */
    fun meets(bucket: Double) = (2.05 + Bucket.RIM * sin(bucket)) / TOE

    /** Its rod goes a little away to the right, as the arm of the lamp post does. */
    fun pose(boot: Double, aside: Double) = Pose(pivot + Vector3(0.981, 0.195, 0.0) * aside, tip = -boot)
}

internal object Bucket {
    val pivot = at(10.6, 11.9, 34.5)

    /** How hard the bucket and the marble are to turn, how hard their weight over the pivot turns them, and how far they can tip before friction lets go. */
    const val INERTIA = 18.0
    const val TIPS = 600.0
    private const val HOLDS = 0.22
    val HOLD = TIPS * sin(HOLDS)

    /** How far it tips back until it rests on its posts, and forward until it lies on the stairs, and how far over its pivot its rim is. */
    const val BACK = -0.55
    const val DOWN = 1.6
    const val RIM = 2.3

    /** From where on its rim is down under the toe of the boot. */
    const val UNDER = 0.6

    /** Where the marble in it is, which keeps to its lowest side as it tips. */
    fun marble(bucket: Double) = bucket.coerceIn(0.0, DOWN).let { tipped -> pivot + Vector3(0.0, 0.4 * sin(bucket), 0.4 * cos(bucket) - 0.4 * sin(tipped) + 0.2 * sin(2 * tipped)) }
}

/** Where the second marble lies: in a dent at the top of the thing-a-ma-jig, a chute down to the hole over the bathtub. */
internal object Seat {
    val place = at(36.8, 25.1, 26.0)
    private val down = Vector3(0.242, 0.939, -0.212)
    private val right = Vector3(0.968, -0.25, 0.0)

    /** How hard the dent slows a marble that rolls in it, and how far aside one stays in it. */
    const val DRAG = 9.0
    const val WIDE = 0.85

    /** How steep the chute is, and how far down it its hole begins. */
    const val SLOPE = 0.2187
    const val HOLE = 5.1

    /** How far down the slope a marble that lies so far aside is out of the dent. */
    fun rim(aside: Double) = 0.9 - 0.3 * aside * aside

    fun pose(along: Double, aside: Double): Pose {
        val rim = rim(aside)
        val dent = 0.14 * (min(along, rim) * min(along, rim) + aside * aside) * (1 - (along - rim) / 0.8).coerceIn(0.0, 1.0)

        return Pose(place + down * along + right * aside + Vector3(0.0, 0.0, dent))
    }
}

/** The rod under the helping hand. */
internal val rod = at(36.3, 0.0, 27.3)

internal object Board {
    val pivot = at(36.0, 2.5, 12.1)

    /** How far the diving board leans to the diver's end as it waits, and to the other once it is struck; how hard it is to turn; and how far out it is struck. */
    const val TILT = 0.15
    const val STRUCK = -0.17
    const val INERTIA = 33.0
    const val REACH = 4.0
}

internal object Diver {
    const val HEAVY = 5.0
    const val INERTIA = 14.5

    /** How far over the soles the middle of the diver's weight is, about which they turn in the air, and how far the round foot reaches. */
    private const val MIDDLE = 2.7
    const val FOOT = 1.2

    fun standing(on: Double, aside: Double) = at(31.05 + (on - 0.5) * 2.4, 1.95 + (on - 0.5) * 0.363 + MIDDLE, 11.33 + aside)
}

/** The ring at the top of the cage, by which it hangs on the tip of its toothed post. */
internal object Ring {
    val foot = at(10.6, 0.0, 10.2)

    /** The friction that holds the ring, and how hard it slides for each part of its way to where it slips. */
    const val GRIP = 0.3 * GRAVITY
    const val SLIDES = 0.345 * GRAVITY

    /** How high the ring is over the foot of the cage, and the foot over the board as it hangs and once it is down. */
    const val TALL = 6.4
    const val HANGS = 16.2
    const val DOWN = 0.65

    /** How far apart the teeth of its post are. */
    const val TOOTH = 0.75

    /** The cage with its foot so [high] over the board, and its ring so far aside, as it rocks. */
    fun pose(aside: Double, high: Double = HANGS, rocks: Double = 0.0) =
        Pose(foot + Vector3(aside * 0.55, 0.0, high + TALL), lean = rocks - aside * 0.12 * ((high - 14) / (HANGS - 14)).coerceAtLeast(0.0))
}
