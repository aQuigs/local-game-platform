package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Clack
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.MovingPart
import com.sqftware.gamenight.table.Vector3
import java.lang.StrictMath.exp
import java.lang.StrictMath.sin
import java.util.EnumSet
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Where a launch comes to a stop, if the cage is not to come down. */
internal enum class Stall {
    /** A piece fell as the crank was turned, before the stop sign was let go. */
    EARLY,

    /** The boot did not tip the bucket. */
    KICK,

    /** The marble stopped on the stairs or fell off them, or did so in the gutter. */
    STAIRS,
    GUTTER,

    /** The helping hand did not nudge the second marble out of its dent. */
    HAND,

    /** The diver missed the washtub. */
    DIVE,

    /** The dive did not shake the cage off its post. */
    CAGE,
}

/** What came of a turn of the crank: where it [stalled], or null if the cage came down, how what is still in place lies then and what is [down], and how it went. */
internal class Launch(val stalled: Stall?, val after: Setting, val down: Set<LoosePiece>, val reaction: ChainReaction)

/** Turns the crank on a trap that is [set] so, with a [jolt] of the board at its worst, in centimeters a second, and films it on a [reel]. There is no luck in it. */
internal fun launch(set: Setting, jolt: Double, reel: Reel = Reel()): Launch {
    val (shifted, fallen) = set.knocked(jolt)

    return Chain(shifted, fallen, jolt, reel).launched()
}

/** How a [piece] falls that a hand lets go of as it lies too lightly. */
internal fun Setting.slipping(piece: LoosePiece): ChainReaction = Chain(this, setOf(piece), jolt = 0.0, Reel(isReal = true)).launched().reaction

/** A jolt harder than this knocks the legs of the stairs out of their holes, which has them slump, by so much for each centimeter a second and at most. */
private const val STEADY = 8.0
private const val SLUMPS = 0.05
private const val SLUMPED = 0.15

/** How far the gear pulls the stop sign back, how fast its rubber band has it swing, what it weighs, and how much of its speed the boot leaves it. */
private const val PULLED = 2.04
private const val BAND = 34.0
private const val SIGN = 8.0
private const val LEFT = 0.51

/** How much of a kick a boot loses for each centimeter it hangs aside, squared, as the sign strikes it off its middle. */
private const val ASKEW = 0.5

/** How well plastic bounces off plastic, as the sign off the boot and the boot off the bucket. */
private const val STRIKES = 1.4
private const val KICKS = 1.3

/** How far under the plate the hand waits, and how much of the speed of the rod it knocks into the marble, through the plate. */
private const val UNDER = 0.4
private const val NUDGES = 0.145

/** How much of what a marble brings to the diving board goes on into the diver. */
private const val STRUCK = 1.15
private const val SPRINGS = 1.36

/** The middle of the washtub, how high its rim is, and how far from its middle a diver falls in and still strikes the rim. */
private val tub = at(22.6, 6.0, 10.7)
private const val INSIDE = 2.9
private const val OUTSIDE = 4.6

/** How far a dive shakes the tip of the cage's post for each unit of what the diver brings, how fast it shakes, and how fast that dies down. */
private const val SHAKES = 0.0004
private const val QUICK = 56.0
private const val FADES = 5.0

/** How far the post leans, in radians, as its tip goes as far as the ring has to. That is twice as far as it would, to be seen at all. */
private const val SEEN = 0.05

/**
 * How much of its speed the ring of the cage keeps past a tooth of the post: about so much, and by so much more or less as it swings and one only brushes it
 * or the next catches it. Each is heard louder than the last, as on film, from so much of the loudest on.
 */
private const val KEEPS = 0.45
private const val BRUSHES = 0.35
private const val HIGH = 0.25

/** One launch as it goes through the trap, each part set off by the one before, unless the [jolt] had pieces [fallen] first. */
private class Chain(private var set: Setting, private val fallen: Set<LoosePiece>, private val jolt: Double, private val reel: Reel) {
    private val down = EnumSet.noneOf(LoosePiece::class.java)

    /** The step that the launch has come to. */
    private var now = 0

    fun launched() = Launch(stall(), set, down, reel.develop())

    private fun stall(): Stall? {
        if (fallen.isNotEmpty()) {
            reel.comes(Moment.TIP, 0)
            for (piece in fallen) {
                now = 0
                fall(piece)
            }
            return Stall.EARLY
        }

        val tips = kick() ?: return Stall.KICK
        val roll = roll(tips)
        if (roll.stall != null) return roll.stall
        val nudged = nudge(roll.speed) ?: return Stall.HAND
        val hits = drain(nudged)
        val shaken = dive(hits) ?: return Stall.DIVE
        val landed = now
        val hasSlipped = shake(shaken)
        if (hasSlipped) drop()
        sway(landed, shaken)

        return if (hasSlipped) null else Stall.CAGE
    }

    /** The stop sign springs past its rest into the boot, which swings into the bucket. How fast that tips onto the stairs, or null if it does not. */
    private fun kick(): Double? {
        reel.comes(Moment.KICK, 0)
        var sign = -PULLED
        var signs = 0.0
        while (signs >= 0 && sign < Boot.back(set.boot, set.bootAside)) {
            signs -= BAND * BAND * sign * STEP
            sign += signs * STEP
            reel.show(MovingPart.SIGN, now++, sign(sign))
        }

        val struck = signs > 0
        var boot = set.boot
        var bucket = set.bucket
        var tips = 0.0
        var swings = 0.0
        if (struck) {
            reel.hear(Clack.SNAP, now)
            val foot = Boot.INERTIA / (Boot.STRUCK * Boot.STRUCK)
            swings = STRIKES * SIGN / (SIGN + foot) * signs * (1 - ASKEW * set.bootAside * set.bootAside) / Boot.STRUCK
            signs *= LEFT
        }

        // Both as if all their weight were where they meet
        val toe = Boot.INERTIA / (Boot.TOE * Boot.TOE)
        val rim = Bucket.INERTIA / (Bucket.RIM * Bucket.RIM)
        val from = now
        var tipped: Int? = null

        while (now - from < SWINGS) {
            val isKicking = tipped == null
            // Until it is struck, its rod holds it as it was set
            if (struck) {
                swings -= (Boot.HEAVY * GRAVITY * Boot.MIDDLE / Boot.INERTIA * sin(boot) + (if (isKicking) 0.4 else 3.0) * swings) * STEP
                boot += swings * STEP
            }

            if (isKicking) {
                tips = dragged(tips, Bucket.TIPS * sin(bucket), Bucket.HOLD * if (bucket < 0.4) 1.0 else 0.3)
                bucket += tips * STEP
                if (bucket < Bucket.BACK) {
                    bucket = Bucket.BACK
                    tips = max(tips, 0.0)
                }

                if (boot > Boot.meets(bucket) && bucket < Bucket.UNDER) {
                    val apart = swings * Boot.TOE - tips * Bucket.RIM
                    if (apart > 0) {
                        if (apart > KNOCKS) reel.hear(Clack.KICK, now, apart / KICKED)
                        val push = KICKS * apart * toe * rim / (toe + rim)
                        swings -= push / toe / Boot.TOE
                        tips += push / rim / Bucket.RIM
                    }
                    boot = Boot.meets(bucket)
                }
                if (bucket >= Bucket.DOWN) tipped = now
            }

            // The sign comes to rest, and never goes through the boot
            signs -= (BAND * BAND * sign + (if (struck) 50 else 20) * signs) * STEP
            sign += signs * STEP
            if (struck && sign > Boot.back(boot, set.bootAside)) {
                sign = Boot.back(boot, set.bootAside)
                signs = min(signs, 0.0)
            }

            reel.show(MovingPart.SIGN, now, sign(sign))
            reel.show(MovingPart.BOOT, now, Boot.pose(boot, set.bootAside))
            if (isKicking) {
                reel.show(MovingPart.BUCKET, now, Pose(Bucket.pivot, tip = bucket))
                reel.show(MovingPart.MARBLE, now, Pose(Bucket.marble(bucket)))
            }
            now++
        }

        set = set.copy(boot = boot.coerceIn(Boot.BACK, Boot.HANGS), bucket = bucket)
        if (tipped == null) {
            // All there is to see of it is over
            reel.comes(Moment.REST, from, 0.12)
            return null
        }
        down += LoosePiece.BUCKET
        now = tipped + 1
        reel.hear(Clack.TIP, now)
        reel.comes(Moment.TIP, now, 0.05)
        reel.comes(Moment.STAIRS, now, 0.28)

        return tips
    }

    /** The marble rolls to the mouth of the bucket, which [tips] so fast. How fast it comes out. */
    private fun pour(tips: Double): Double {
        val lying = Bucket.marble(Bucket.DOWN)
        var speed = 0.3 * tips
        var along = 0.0

        while (along < IN_BUCKET) {
            speed += ROLLS * GRAVITY * 0.178 * STEP
            along += speed * STEP
            reel.show(MovingPart.MARBLE, now++, Pose(lying + (mouth - lying) * (along / IN_BUCKET).coerceAtMost(1.0)))
        }

        return speed
    }

    private class Roll(val stall: Stall?, val speed: Double)

    /** The marble rolls out of a bucket that [tips] so fast, down the stairs and the gutter, to the foot of the rod. */
    private fun roll(tips: Double): Roll {
        val under = stairs(((jolt - STEADY) * SLUMPS).coerceIn(0.0, SLUMPED)) + Gutter + ground
        val speed = pour(tips)
        var marble = Marble(mouth, Vector3(0.0, speed, -0.18 * speed), Vector3(-speed / RADIUS, 0.0, 0.0))
        val from = now
        var was = marble.at
        var isInGutter = false
        while (now - from < ROLLING) {
            val before = marble
            marble = marble.heardRolling(under)
            isInGutter = isInGutter || marble.at.y > STAIRS_END
            if (marble.at.x > GUTTER_ENDS && before.at.x <= GUTTER_ENDS) reel.comes(Moment.FOOT, now)
            reel.show(MovingPart.MARBLE, now++, Pose(marble.at), rolls = marble.pushed(before) > TOUCHED)

            val off = marble.at - rod
            if (off.x * off.x + off.y * off.y < (RADIUS + ROD) * (RADIUS + ROD) && marble.at.z < 4) {
                settle(marble)
                return Roll(null, marble.going.length)
            }
            if (marble.at.z < RADIUS + 0.05) break
            if ((now - from) % LOOKS == 0) {
                if ((marble.at - was).length < 0.25) break
                was = marble.at
            }
        }

        // Fallen off, it rolls on over the board
        if (marble.at.z < 2 * RADIUS) free(MovingPart.MARBLE, marble)

        return Roll(if (isInGutter) Stall.GUTTER else Stall.STAIRS, 0.0)
    }

    /** The marble that has [struck] the rod bounces back a little, and comes to rest between it and the end of the gutter. */
    private fun settle(struck: Marble) {
        val back = struck.going.copy(z = 0.0) * -REBOUNDS
        val lasts = 2 * back.length / ROLLS_BACK
        for (step in 0..(lasts / STEP).toInt()) {
            val time = step * STEP
            reel.show(MovingPart.MARBLE, now + step, Pose(struck.at + back * (time * (1 - time / lasts))))
        }
    }

    /** The marble knocks the hand up under the plate, which nudges the second marble. How fast that leaves its dent, or null if it does not. */
    private fun nudge(speed: Double): Double? {
        val rises = 0.96 * speed
        val left = rises * rises - 2 * GRAVITY * UNDER
        lift(rises)
        if (left <= 0) return null
        reel.hear(Clack.STEP, now, speed / HARD)
        reel.comes(Moment.HAND, now, -0.05)
        now += (UNDER / rises / STEP).toInt()
        reel.comes(Moment.ROLL, now, 0.06)

        val crept = creep(set.marble, NUDGES * sqrt(left), Seat.DRAG, { it > Seat.rim(set.marbleAside) }) { _, _ -> 0.0 }
        for (along in crept.way) reel.show(MovingPart.SECOND_MARBLE, now++, Seat.pose(along, set.marbleAside))
        set = set.copy(marble = crept.at)

        return crept.speed.takeIf { crept.hasSlipped }
    }

    /** The hand goes up as fast as it [rises], at most to the plate, and falls back. */
    private fun lift(rises: Double) {
        var up = 0.0
        var speed = rises
        var step = now

        while (up >= 0) {
            reel.show(MovingPart.HAND, step++, Pose(rod + Vector3(0.0, 0.0, up)))
            speed -= GRAVITY * STEP
            up += speed * STEP
            if (up > UNDER) {
                up = UNDER
                speed = 0.0
            }
        }
    }

    /** The second marble rolls down the chute, falls into the bathtub and out of its drain, onto the end of the board. How fast it hits that. */
    private fun drain(speed: Double): Double {
        down += LoosePiece.MARBLE
        var along = set.marble
        var going = speed
        while (along < Seat.HOLE) {
            going += ROLLS * GRAVITY * Seat.SLOPE * STEP
            along += going * STEP
            reel.show(MovingPart.SECOND_MARBLE, now++, Seat.pose(along, set.marbleAside), rolls = true)
        }

        reel.comes(Moment.HOLE, now)
        var at = Seat.pose(along, set.marbleAside).at.let { it.copy(x = it.x - 0.72 * set.marbleAside) }
        var fast = Vector3(0.242, 0.939, -0.212) * going
        val drain = at(40.0, 15.6, 12.9)
        for (step in 0 until (4 / STEP).toInt()) {
            fast += Vector3(0.0, 0.0, -GRAVITY * STEP)
            at += fast * STEP

            // Off the far side of the hole, the sloping floor and near end of the tub, and its round sides
            if (at.z > 21.5 && at.y > -19.35) {
                at = at.copy(y = -19.35)
                fast = fast.copy(y = -0.3 * fast.y)
            }
            val floor = drain.z + TUB_SLOPE * (drain.y - at.y) + RADIUS
            if (at.z < floor) {
                at = at.copy(z = floor)
                if (fast.z < -14) reel.hear(Clack.TUB, now, -fast.z / DROPS)
                fast = Vector3(fast.x, fast.y + ROLLS * GRAVITY * TUB_SLOPE * STEP, if (fast.z < -14) -0.3 * fast.z else 0.0)
            }
            val end = -18.8 - 0.45 * (at.z - floor)
            if (at.z < 19.5 && at.y < end) {
                at = at.copy(y = end)
                fast = fast.copy(y = 0.3 * abs(fast.y))
            }
            if (at.z < 20.3) fast += Vector3((-240 * (at.x - drain.x) - 4 * fast.x) * STEP, 0.0, 0.0)

            reel.show(MovingPart.SECOND_MARBLE, now++, Pose(at))
            if (at.y > drain.y - 0.15 && at.z < floor + 0.3) break
        }

        reel.comes(Moment.FALL, now)
        var falling = 0.0
        while (at.z > END + RADIUS) {
            falling += GRAVITY * STEP
            at = Vector3(at.x, drain.y, at.z - falling * STEP)
            reel.show(MovingPart.SECOND_MARBLE, now++, Pose(at))
        }
        reel.hear(Clack.BOARD, now)
        free(MovingPart.SECOND_MARBLE, Marble(at, Vector3(55.0, -25.0, 90.0)))

        return falling
    }

    /** The board turns under the marble and throws the diver, by as much of their foot as is on it. What they bring to the washtub, or null if they miss it. */
    private fun dive(hits: Double): Double? {
        down += LoosePiece.DIVER
        reel.comes(Moment.FLIP, now)
        val off = (1 - set.diver) * Diver.FOOT
        val arm = 4.95 - 1.2 * set.diver
        val lifted = 1 / (1 / Diver.HEAVY + (off * off + 0.25 * set.diverAside * set.diverAside) / Diver.INERTIA)
        val turns = STRUCK * MARBLE * hits * Board.REACH / (Board.INERTIA + lifted * arm * arm + MARBLE * Board.REACH * Board.REACH)
        for (step in 0..((Board.TILT - Board.STRUCK) / turns / STEP).toInt() + 1) {
            reel.show(MovingPart.BOARD, now + step, Pose(Board.pivot, lean = (Board.TILT - turns * step * STEP).coerceAtLeast(Board.STRUCK)))
        }

        val push = SPRINGS * lifted * turns * arm
        val fast = push / Diver.HEAVY
        val spins = push * off / Diver.INERTIA
        val rolls = push * set.diverAside / Diver.INERTIA / 2
        var at = Diver.standing(set.diver, set.diverAside)
        var going = Vector3(-0.149 * fast, 0.0111 * fast - 0.03 * fast * set.diverAside, 0.989 * fast)
        var lean = Board.TILT
        var tip = 0.0

        while (at.z > LYING) {
            going += Vector3(0.0, 0.0, -GRAVITY * STEP)
            at += going * STEP
            lean += spins * STEP
            tip -= rolls * STEP
            reel.show(MovingPart.DIVER, now++, Pose(at, tip, lean))

            val aside = (at - tub).copy(z = 0.0)
            if (going.z < 0 && at.z < tub.z + 2.9 && aside.length < OUTSIDE) {
                reel.hear(Clack.DIVE, now)
                if (aside.length < INSIDE) {
                    plunge(at, tip, lean)
                    return Diver.HEAVY * sqrt(going.x * going.x + going.z * going.z) * (1 - 0.7 * (aside dot aside) / (3.4 * 3.4))
                }
                going = aside * (20 / aside.length) + Vector3(0.0, 0.0, 40.0)
                break
            }
        }

        reel.comes(Moment.REST, now)
        sprawl(at, going, tip, lean)

        return null
    }

    /** The diver goes in headfirst, and stays so. */
    private fun plunge(from: Vector3, tip: Double, lean: Double) {
        val middle = tub.copy(z = 0.0)
        val aside = (from - tub).copy(z = 0.0)
        val to = middle + aside * min(1.0, 1.3 / aside.length) + Vector3(0.0, 0.0, 4.25)
        val upsideDown = (((lean - PI) / (2 * PI)).roundToInt() * 2 + 1) * PI

        for (step in 1..(0.15 / STEP).toInt()) {
            val sinks = (step * STEP / 0.09).coerceAtMost(1.0)
            val turns = (step * STEP / 0.03).coerceAtMost(1.0)
            val at = from + (to - from).copy(z = 0.0) * turns + Vector3(0.0, 0.0, (to.z - from.z) * sinks)
            reel.show(MovingPart.DIVER, now + step - 1, Pose(at, tip * (1 - turns), lean + (upsideDown - lean) * turns))
        }
    }

    /** A diver who missed falls flat on the board. */
    private fun sprawl(from: Vector3, speed: Vector3, tip: Double, lean: Double) {
        var at = from
        var going = speed
        var turned = lean
        val flat = ((lean / PI - 0.5).roundToInt() + 0.5) * PI

        for (step in 0 until (1.2 / STEP).toInt()) {
            going += Vector3(0.0, 0.0, -GRAVITY * STEP)
            at += going * STEP
            if (at.z < LYING) {
                if (going.z < -20) reel.hear(Clack.FALL, now)
                at = at.copy(z = LYING)
                going = Vector3(going.x * 0.99, going.y * 0.99, 0.0)
            }
            turned += (flat - turned) * 0.01
            reel.show(MovingPart.DIVER, now++, Pose(at, tip * exp(-0.01 * step), turned))
        }
    }

    /** What the diver [brings] shakes the post, and the ring of the cage creeps on its tip. Whether it slips off. */
    private fun shake(brings: Double): Boolean {
        val far = SHAKES * brings
        reel.comes(Moment.LAND, now)

        // The blow sets the post going at once, so the ring lags behind it
        val crept = creep(set.cage, -far * QUICK, Ring.GRIP, { abs(it) > 1 }) { at, time -> Ring.SLIDES * at + far * QUICK * QUICK * sin(QUICK * time) * exp(-FADES * time) }
        for (aside in crept.way) reel.show(MovingPart.CAGE, now++, Ring.pose(aside))
        set = set.copy(cage = crept.at)
        if (!crept.hasSlipped) reel.comes(Moment.REST, now - crept.way.size, 0.3)

        return crept.hasSlipped
    }

    /** The post goes to and fro from when the diver [landed] until all is over, by what they [brought][brings]. */
    private fun sway(landed: Int, brings: Double) {
        for (step in landed until now) {
            val time = (step - landed) * STEP
            reel.show(MovingPart.POST, step, Pose(Ring.foot, lean = -SEEN * SHAKES * brings * sin(QUICK * time) * exp(-FADES * time)))
        }
    }

    /** The cage rattles down its post, from tooth to tooth, to the board or to where it [jams]. */
    private fun drop(jams: Double = 0.0) {
        down += LoosePiece.CAGE
        reel.comes(Moment.DROP, now)
        val far = Ring.HANGS - Ring.DOWN
        var left = far
        var falling = 0.0
        var tooth = far - Ring.TOOTH

        while (left > jams) {
            falling += GRAVITY * STEP
            left -= falling * STEP
            val fallen = 1 - left.coerceAtLeast(jams) / far
            if (left < tooth) {
                val keeps = KEEPS + BRUSHES * sin(2.4 * (far - tooth) / Ring.TOOTH)
                reel.hear(Clack.TOOTH, now, falling * (1 - keeps) / CAUGHT * (HIGH + (1 - HIGH) * fallen))
                falling *= keeps
                tooth -= Ring.TOOTH
            }
            val rocks = 0.1 * sin(left * 2 * PI / (2 * Ring.TOOTH)) * min(1.0, 8 * min(fallen, 1 - fallen))
            reel.show(MovingPart.CAGE, now++, Ring.pose(set.cage * (1 - 8 * fallen).coerceAtLeast(0.0), Ring.DOWN + left.coerceAtLeast(jams), rocks))
        }
        if (jams == 0.0) reel.hear(Clack.CAGE, now)
        reel.comes(Moment.REST, now, 0.05)
    }

    /** A piece that a jolt knocks off before its time does nothing for the trap. */
    private fun fall(piece: LoosePiece) {
        down += piece

        when (piece) {
            LoosePiece.BOOT -> {
                var at = Boot.pose(set.boot, set.bootAside).at
                // Along its rod, and off the end of that
                var going = Vector3(-44.0, -9.0, 0.0)
                var tip = -set.boot
                while (at.z > LYING) {
                    if (at.x < 8.4) going = Vector3(going.x * 0.99, going.y * 0.99, going.z - GRAVITY * STEP)
                    if (going.z < 0) tip -= (PI / 2 + tip) * 0.03
                    at += going * STEP
                    reel.show(MovingPart.BOOT, now++, Pose(at, tip))
                }
                reel.hear(Clack.FALL, now)
                repeat((LIES / STEP).toInt()) { reel.show(MovingPart.BOOT, now++, Pose(at, tip)) }
            }

            LoosePiece.BUCKET -> {
                val seconds = 0.25
                for (step in 0..(seconds / STEP).toInt()) {
                    val tips = set.bucket + (Bucket.DOWN - set.bucket) * (step * STEP / seconds).let { it * it }
                    reel.show(MovingPart.BUCKET, now, Pose(Bucket.pivot, tip = tips))
                    reel.show(MovingPart.MARBLE, now++, Pose(Bucket.marble(tips)))
                }
                reel.hear(Clack.TIP, now)
                val speed = pour(tips = 0.0)
                free(MovingPart.MARBLE, Marble(mouth, Vector3(-45.0, speed + 45, 20.0)))
            }

            LoosePiece.MARBLE -> free(MovingPart.SECOND_MARBLE, Marble(Seat.pose(set.marble, set.marbleAside).at, Vector3(if (set.marbleAside < 0) -25.0 else 25.0, 0.0, 60.0)))

            LoosePiece.DIVER -> {
                val from = Diver.standing(set.diver, set.diverAside)
                // Beyond the diving board or before it, where there is room to lie clear of all else, in as long as it is in the air
                val lands = if (set.diverAside < -0.6) -6.0 else -16.5
                sprawl(from, Vector3(0.0, (lands - from.y) / 0.24, 90.0), 0.0, Board.TILT)
            }

            LoosePiece.CAGE -> drop(jams = 6 * Ring.TOOTH)
        }
    }

    /** What is off the trap for good rolls away over the board. */
    private fun free(part: MovingPart, marble: Marble) {
        var rolling = marble
        for (step in now until now + (ROLLS_ON / STEP).toInt()) {
            reel.show(part, step, Pose(rolling.at))
            rolling = rolling.heardRolling(ground, step, soft = 0.5)
        }
    }

    /** It a step later, heard where it knocks into something, but not as it only rolls on over it. */
    private fun Marble.heardRolling(on: List<Surface>, step: Int = now, soft: Double = 1.0): Marble = rolled(on).also { then ->
        val knock = then.pushed(this)
        if (knock > KNOCKS) reel.hear(Clack.STEP, step, soft * min(knock / HARD, 1.0))
    }

    /** How much whatever it touched changed its speed in the step since it was as [before]. */
    private fun Marble.pushed(before: Marble) = (going - before.going + Vector3(0.0, 0.0, GRAVITY * STEP)).length

    private fun sign(ahead: Double) = set.pose(MovingPart.SIGN).let { it.copy(at = it.at + Vector3(0.0, ahead, 0.0)) }

    private companion object {
        /** Where the last stair ends, and the gutter begins. */
        const val STAIRS_END = -19.0

        /** How far to the right it is at the foot of the rod. */
        const val GUTTER_ENDS = 34.2

        /** How much of its speed, in centimeters a second, a marble loses at once to be heard knocking, and as it is heard loudest. */
        const val KNOCKS = 8.0
        const val HARD = 60.0

        /** Less than this is no push, but numbers being rounded. */
        const val TOUCHED = 1e-6

        /** How fast the second marble drops into the bathtub, and the boot comes at the bucket, to be heard loudest. */
        const val DROPS = 90.0
        const val KICKED = 60.0

        /** How much of its speed the cage loses to the tooth that is heard loudest. */
        const val CAUGHT = 40.0

        /** How long the boot swings, a marble may roll, and it takes to see that one has stopped, in steps; and how far it rolls inside the bucket. */
        const val SWINGS = 1800
        const val ROLLING = 10_800
        const val LOOKS = 840
        const val IN_BUCKET = 1.75

        /** How much of its speed a marble bounces off the rod with, and how soon the gutter has it roll back there, in centimeters a second each second. */
        const val REBOUNDS = 0.15
        const val ROLLS_BACK = 60.0

        /** How high the end of the diving board is that is struck. */
        const val END = 3.2

        /** How long a marble that is off the trap is seen to roll on, in seconds, by when it lies still. */
        const val ROLLS_ON = 1.6

        /** How long the boot is seen to lie where it fell, in seconds. */
        const val LIES = 0.7

        /** Where the marble leaves the bucket. */
        val mouth = at(10.6, 11.19, 32.35)

        /** How thick the rod under the helping hand is, and how steep the floor of the bathtub. */
        const val ROD = 0.26
        const val TUB_SLOPE = 0.1

        /** How high the middle of a diver, or the pin of a boot, that lies on the board is. */
        const val LYING = 1.25
    }
}
