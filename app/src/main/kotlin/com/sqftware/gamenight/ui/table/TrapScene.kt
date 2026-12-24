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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

// Where every part of the trap is at one moment and from where it is looked at, all as in the page's trapscene.js: in centimeters to the right, away and up from the far left corner of the
// board, whose parts go by their numbers

private val plan = ContraptionPlan.drawn

/** How far the crank has gone, in degrees, when its lug meets the lever and begins to pull the stop sign back. */
private const val HEAVY = 500

private const val SIGN = 6
private const val BUCKET = 10
private const val MARBLE = 11
private const val HAND = 15
private const val SECOND = 18
private const val BOARD = 19
private const val DIVER = 20
private const val POST = 23
private const val CAGE = 24

/** How far the hand is under the plate that it knocks, how many frames it falls for, and how far, how quickly and how long the post shakes as the diver lands. */
private const val LIFTS = 0.4f
private const val FALLS = 8
private const val SHAKES = 0.012f
private const val QUICK = 0.5f
private const val FADES = 0.05f

/** How many degrees the camera sees from top to bottom, how much room is left over and under what is in sight, and how far up the middle of that is. */
private const val FOV = 32f
private const val ROOM = 1.35f
private const val MIDDLE = 0.43f
private val HALF = tan(FOV * PI / 360).toFloat()

private val MovingPart.number get() = when (this) {
    MovingPart.SIGN -> SIGN
    MovingPart.BOOT -> 8
    MovingPart.BUCKET -> BUCKET
    MovingPart.MARBLE -> MARBLE
    MovingPart.SECOND_MARBLE -> SECOND
    MovingPart.BOARD -> BOARD
    MovingPart.DIVER -> DIVER
    MovingPart.CAGE -> CAGE
}

/** Where a part is by the point it is told by, and how far it is tipped away and leans to the left there, in radians. */
internal data class Pose(val at: Aloft, val tip: Float = 0f, val lean: Float = 0f)

/** A place as a [ContraptionPlan] has it, to the right, up and near. */
internal val List<Float>.aloft get() = Aloft(this[0], -this[2], this[1])

internal val List<Float>.pose get() = Pose(aloft, getOrElse(3) { 0f }, getOrElse(4) { 0f })

internal val List<Float>.offset get() = Offset(this[0], getOrElse(1) { 0f })

/** By the two numbers that say how a piece lies, in whole ones. */
internal val Placement.offset get() = Offset(along.toFloat(), aside.toFloat()) / Placement.FINE.toFloat()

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
        val rest = plan.rests.getValue(MovingPart.SIGN).pose
        val ways = going?.ways.orEmpty()
        val sign = ways[MovingPart.SIGN]?.pose(frame)?.at ?: (rest.at - Aloft(0f, if (going == null) wind(stance.turned) * plan.turns.pulls else 0f, 0f))

        at = buildMap {
            for ((number, stands) in plan.stands) put(number, stands.pose)
            put(BOARD, plan.rests.getValue(MovingPart.BOARD).pose.let { it.copy(lean = it.lean - 0.15f * swayed(LoosePiece.DIVER)) })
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
            if (MovingPart.MARBLE in ways && getValue(MARBLE).at.x > 34.2f) put(HAND, getValue(HAND).let { it.copy(at = it.at + Aloft(0f, 0f, lifted(ways))) })
            if (MovingPart.CAGE in ways) ways[MovingPart.DIVER]?.let { put(POST, getValue(POST).copy(lean = shaken(frame - it.from - it.frames))) }
            put(SIGN, plan.turns.BAR.pose)
        }
        yaws = plan.yaws + mapOf(5 to -angle, SIGN to (rest.at.y - sign.y) / plan.turns.lever)
    }

    /** Where the marble in the bucket is, which keeps to its lowest side as that tips. */
    private fun inBucket(bucket: Pose) = Pose(bucket.at + Aloft(0f, 0.4f * sin(bucket.tip), 0.4f * cos(bucket.tip) - 0.4f * sin(bucket.tip.coerceIn(0f, 1.6f))))

    /** How high the first marble has knocked the hand, which lifts the second out of its dent, or falls short of that. */
    private fun lifted(ways: Map<MovingPart, Way>): Float {
        val knocked = ways.getValue(MovingPart.MARBLE).let { it.from + it.frames - 1f }
        val goes = ways[MovingPart.SECOND_MARBLE]
        val top = goes?.from?.toFloat() ?: (knocked + FALLS / 2)
        val high = if (goes != null) LIFTS else LIFTS / 2

        return high * (if (frame < top) (frame - knocked) / maxOf(top - knocked, 1f) else 1 - (frame - top) / FALLS).coerceIn(0f, 1f)
    }

    private fun shaken(since: Float) = if (since > 0) SHAKES * sin(QUICK * since) * exp(-FADES * since) else 0f

    /** What there is to see as it goes off, by the name of its view: what that has come to, and then what came of it. */
    fun shot(): String {
        val ways = checkNotNull(going).ways
        fun goes(part: MovingPart) = ways[part]?.goes(frame) == true
        fun isOver(part: MovingPart) = ways[part]?.isOver(frame) == true

        return when {
            // A piece that is shaken off before the stop sign is let go is all there is to see
            MovingPart.SIGN !in ways -> plan.loose.entries.firstOrNull { (_, one) -> one.part in ways }?.key?.name ?: "KICK"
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

        return Gaze(part + view.middle.aloft, atan2(x, z), atan2(y, hypot(x, z)), maxOf(view.wide / HALF / aspect, view.tall * ROOM / HALF) / 2)
    }
}

/** From where it is looked at: at what, from how far around and up, in radians, and how [far] off. */
internal data class Gaze(val look: Aloft, val yaw: Float, val pitch: Float, val far: Float) {
    fun toward(to: Gaze, by: Float) = Gaze(between(look, to.look, by), lerp(yaw, to.yaw, by), lerp(pitch, to.pitch, by), lerp(far, to.far, by))

    /** What sees so, onto a picture so [large]. */
    fun camera(large: Size) = CourtCamera(look + Aloft(sin(yaw) * cos(pitch), -cos(yaw) * cos(pitch), sin(pitch)) * far, look, FOV, large, Offset(large.width / 2, large.height * MIDDLE))
}
