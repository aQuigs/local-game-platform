package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.MovingPart
import com.sqftware.gamenight.table.Placement
import com.sqftware.gamenight.table.Way
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

// Where every part of the trap is at one moment and from where it is looked at, all as in the page's trapscene.js: in centimeters to the right, away and up from the far left corner of the
// board, whose parts go by their numbers

private val plan = ContraptionPlan.drawn
private const val HALF_TURN = PI.toFloat()

/** How far the crank has gone, in degrees, when its lug meets the lever and begins to pull the stop sign back. */
private const val HEAVY = 500

private const val SIGN = 6
private const val BUCKET = 10
private const val MARBLE = 11
private const val SECOND = 18
private const val BOARD = 19
private const val DIVER = 20
private const val CAGE = 24

/** How many degrees the camera sees from top to bottom, how much room is left over and under what is in sight, and how far up the middle of that is. */
private const val FOV = 32f
private const val ROOM = 1.35f
private const val MIDDLE = 0.43f
private val HALF = tan(FOV * PI / 360).toFloat()

/** Where a part is by the point it is told by, and how far it is tipped away and leans to the left there, in radians. */
internal data class Pose(val at: Aloft, val tip: Float = 0f, val lean: Float = 0f)

/** A place as a [ContraptionPlan] has it, to the right, up and near. */
internal val List<Float>.aloft get() = Aloft(this[0], -this[2], this[1])

internal val List<Float>.pose get() = Pose(aloft, getOrElse(3) { 0f }, getOrElse(4) { 0f })

internal val List<Float>.offset get() = Offset(this[0], getOrElse(1) { 0f })

/** By the two numbers that say how a piece lies, in whole ones. */
internal val Placement.offset get() = Offset(along.toFloat(), aside.toFloat()) / Placement.FINE.toFloat()

/** As an [angle] in radians, but at most half a turn either way. */
internal fun nearest(angle: Float) = (angle + HALF_TURN).mod(2 * HALF_TURN) - HALF_TURN

/** How far along the last of the crank's way, on which it pulls the stop sign back, it is. */
internal fun wind(turned: Float) = ((turned - HEAVY) / (Contraption.SNAPS - HEAVY)).coerceIn(0f, 1f)

private fun Way.pose(frame: Float) = at(frame - from).pose

/** Whether it has begun by a [frame], and whether it is over. */
private fun Way.goes(frame: Float) = from <= frame
private fun Way.isOver(frame: Float) = frame >= from + frames - 1

/** How far the crank has [turned], in degrees, and how each loose piece that is in place [lies]. */
internal data class Stance(val turned: Float, val lies: Map<LoosePiece, Offset>) {
    constructor(trap: Contraption) : this(trap.turned.toFloat(), trap.lies.mapValues { (_, lie) -> lie.offset })
}

internal fun between(from: Stance, to: Stance, by: Float) =
    Stance(lerp(from.turned, to.turned, by), to.lies.mapValues { (piece, now) -> from.lies[piece]?.let { androidx.compose.ui.geometry.lerp(it, now, by) } ?: now })

/**
 * The trap as it [stands][Stance], with each loose piece in place [swayed] a little, or so many [frame]s into how it is [going] off. A loose piece that is in no place is left out,
 * but for the bucket, which waits empty.
 */
internal class TrapScene(stance: Stance, private val going: ChainReaction? = null, private val frame: Float = 0f, swayed: (LoosePiece) -> Float = { 0f }) {
    /** Where each part is that moves, by its number. */
    val at: Map<Int, Pose>

    /** How far each that is turned level is, counterclockwise as seen from above. */
    val yaws: Map<Int, Float>

    init {
        val angle = stance.turned * PI.toFloat() / 180
        val ways = going?.ways.orEmpty()
        val pulled = ways[MovingPart.SIGN]?.let { plan.rests.getValue(MovingPart.SIGN).aloft.y - it.pose(frame).at.y } ?: (wind(stance.turned) * plan.turns.pulls)

        at = buildMap {
            for ((part, rest) in plan.rests) put(part.number, rest.pose)
            put(BOARD, getValue(BOARD).let { it.copy(lean = it.lean - 0.15f * swayed(LoosePiece.DIVER)) })
            put(4, Pose(plan.turns.CRANK.aloft, lean = -angle))
            put(3, Pose(plan.turns.GEAR.aloft, lean = -angle))
            put(5, plan.turns.FLAT.pose)

            for ((piece, one) in plan.loose) {
                val lie = stance.lies[piece] ?: one.first.offset.takeIf { piece == LoosePiece.BUCKET } ?: continue
                val sway = swayed(piece)
                val pose = if (piece == LoosePiece.DIVER) one.lying(lie.x, lie.y).pose.let { it.copy(lean = it.lean + sway) } else one.lying(lie.x + sway, lie.y).pose
                put(one.number, pose)
            }
            if (LoosePiece.BUCKET in stance.lies) put(MARBLE, inBucket(getValue(BUCKET)))

            for ((part, way) in ways) put(part.number, way.pose(frame))
            put(SIGN, plan.turns.BAR.pose)
        }
        yaws = plan.yaws + mapOf(5 to -angle, SIGN to pulled / plan.turns.lever)
    }

    /** Where the marble in the bucket is, which keeps to its lowest side as that tips. */
    private fun inBucket(bucket: Pose) = bucket.tip.coerceIn(0f, 1.6f).let { tipped -> Pose(bucket.at + Aloft(0f, 0.4f * sin(bucket.tip), 0.4f * cos(bucket.tip) - 0.4f * sin(tipped) + 0.2f * sin(2 * tipped))) }

    /** The loose piece that fell before the stop sign was let go, which is then all there is to see. */
    private val shakenOff = going?.ways?.takeIf { MovingPart.SIGN !in it }?.let { ways -> plan.loose.entries.firstOrNull { (_, one) -> one.part in ways } }

    /** How far that has gone by now, or the marble out of the bucket, for it to stay in sight. */
    private val strayed = going?.ways?.entries?.firstOrNull { (part) -> part.number == shakenOff?.value?.hand }?.let { (part, way) -> at.getValue(part.number).at - way.at(0f).aloft } ?: Aloft(0f, 0f, 0f)

    /** What there is to see as it goes off, by the name of its view: what that has come to, and then what came of it. */
    fun shot(): String {
        val ways = checkNotNull(going).ways
        fun goes(part: MovingPart) = ways[part]?.goes(frame) == true
        fun isOver(part: MovingPart) = ways[part]?.isOver(frame) == true

        return when {
            MovingPart.SIGN !in ways -> shakenOff?.key?.name ?: "KICK"
            isOver(MovingPart.CAGE) && at.getValue(CAGE).at.z < 9 -> "CAUGHT"
            goes(MovingPart.CAGE) || isOver(MovingPart.DIVER) -> "DROP"
            goes(MovingPart.DIVER) -> "THROWN"
            goes(MovingPart.SECOND_MARBLE) -> at.getValue(SECOND).at.z.let { if (it > 23) "TOWER" else if (it > 16.4f) "BATH" else "DIVE" }
            !goes(MovingPart.MARBLE) || at.getValue(BUCKET).tip <= 1.5f -> "KICK"
            // The gutter winds back as near as the last of the stairs, but only to the right of them
            else -> at.getValue(MARBLE).at.let { if (it.x > 34.2f) "FOOT" else if (it.y > -19 || it.x > 18) "GUTTER" else "STAIRS" }
        }
    }

    /** From where a [view] is looked at on a screen so many times as wide as high. */
    fun gaze(view: ContraptionPlan.View, aspect: Float): Gaze {
        val (x, y, z) = view.toward
        val part = view.follows?.let { at[it.number] }?.at ?: Aloft(0f, 0f, 0f)

        return Gaze(part + view.middle.aloft + strayed, atan2(x, z), atan2(y, hypot(x, z)), maxOf(view.wide / HALF / aspect, view.tall * ROOM / HALF) / 2)
    }
}

/** From where it is looked at: at what, from how far around and up, in radians, and how [far] off. */
internal data class Gaze(val look: Aloft, val yaw: Float, val pitch: Float, val far: Float) {
    fun toward(to: Gaze, by: Float) = Gaze(between(look, to.look, by), lerp(yaw, to.yaw, by), lerp(pitch, to.pitch, by), lerp(far, to.far, by))

    /** What sees so, onto a picture so [large]. */
    fun camera(large: Size) = CourtCamera(look + Aloft(sin(yaw) * cos(pitch), -cos(yaw) * cos(pitch), sin(pitch)) * far, look, FOV, large, Offset(large.width / 2, large.height * MIDDLE))
}

/** How far a finger turns what it looks at, in radians, how fast that goes on by itself at most and how soon that is over, how near and far it is looked at, and how low and high. */
private const val TURNS = 0.0085f
private const val SPINS = 5f
private const val SLOWS = 4f
private const val NEAR = 3.5f
private const val FAR = 0.45f
private const val LOW = 0.06f
private const val HIGH = 1.5f

/** How soon the eye is where it is wanted, and from how far turned from there it is well away. */
private const val GOES = 7f
private const val ASTRAY = 0.6f

/** From where a player looks at something solid: on the way to where that is wanted, and as far from that as their fingers have turned it, which goes on for a while as they let go. */
internal class Onlooker {
    private var gaze: Gaze? = null
    private var yaw = 0f
    private var pitch = 0f
    private var zoom = 1f
    private var spin = Offset.Zero

    /** From where it looks now, once it has been told [where to][goOn]. */
    val seen get() = gaze?.run { copy(yaw = yaw + this@Onlooker.yaw, pitch = pitch + this@Onlooker.pitch, far = far / zoom) }

    val isAstray get() = abs(yaw) + abs(pitch) > ASTRAY || zoom !in 0.8f..1.6f

    /** Goes on to where it is wanted for so many [seconds], and as it was turned if no finger [holds] it. Says whether it is there. */
    fun goOn(to: Gaze, seconds: Float, holds: Boolean): Boolean {
        val now = (gaze ?: to).toward(to, 1 - exp(-seconds * GOES)).also { gaze = it }

        if (!holds) {
            yaw += spin.x * seconds
            pitch += spin.y * seconds
            spin *= exp(-seconds * SLOWS)
        }
        pitch = pitch.coerceIn(LOW - now.pitch, HIGH - now.pitch)

        return spin.getDistance() < 0.01f && (now.look - to.look).length + abs(now.far - to.far) < 0.05f && abs(now.yaw - to.yaw) + abs(now.pitch - to.pitch) < 0.002f
    }

    /** Turns with fingers that moved [by] so much in so many [seconds]. */
    fun turn(by: Offset, seconds: Float) {
        val (aside, up) = by * TURNS

        yaw -= aside
        pitch += up
        spin = Offset((-aside / seconds).coerceIn(-SPINS, SPINS), (up / seconds).coerceIn(-SPINS, SPINS))
    }

    /** Has what it looks at look so many times as large. */
    fun zoom(by: Float) {
        zoom = (zoom * by).coerceIn(FAR, NEAR)
    }

    /** Turns no further by itself. */
    fun rest() {
        spin = Offset.Zero
    }

    /** Goes on from how it was turned to where it is wanted. */
    fun straighten() {
        gaze = seen?.run { copy(yaw = nearest(yaw)) }
        yaw = 0f
        pitch = 0f
        zoom = 1f
        spin = Offset.Zero
    }
}
