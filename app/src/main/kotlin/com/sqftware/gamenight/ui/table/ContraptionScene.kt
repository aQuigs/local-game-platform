package com.sqftware.gamenight.ui.table

import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toRect
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
import com.sqftware.gamenight.table.ContraptionPlan.Look
import com.sqftware.gamenight.table.ContraptionPlan.Plane
import com.sqftware.gamenight.table.LoosePiece
import com.sqftware.gamenight.table.MovingPart
import com.sqftware.gamenight.table.Placement
import com.sqftware.gamenight.ui.pieces.TrapSprites
import com.sqftware.gamenight.ui.pieces.outline
import java.lang.ref.WeakReference
import kotlin.math.PI
import kotlin.math.IEEErem
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// With ContraptionBoard.kt, all as in the page's contraption.js, in centimeters to the right, up and near from the far left corner of the board, and in pixels of its pictures

/** What is in sight is this many times as high as it is wide, and so many units across, in which its tray, its lines and its arrow are measured. */
internal const val SIGHT_ASPECT = 1.2f
private const val UNITS = 900f

/** How far the tray is from the edges, how far around what waits in it that goes, and how round its corners are. */
private const val MARGIN = 16f
private const val PADDING = 18f
private const val ROUND = 26f
private val TrayFill = Color(0xCC081810)
private val TrayRim = Color.White.copy(alpha = 0.7f)

/** How fast what is in sight goes to where it is wanted, and how near that, in pixels of its picture, it is there. */
private const val FOLLOWS = 8f
private const val THERE = 0.5f

private const val TURN = 2 * PI.toFloat()

/** How far the crank has gone, in degrees, when its lug meets the lever and begins to pull the stop sign back. */
private const val PULLS_FROM = 510

/** How far the marble in the bucket is from what that tips about. */
private const val IN_BUCKET = 0.4f

/** So high, the second marble is still up in the bathtub, and nearer than that, the first is still in its bucket. */
private const val TUB = 22f
private const val STAIRS = 33.3f

/** How far from its axle the arrow around the crank is. */
private const val ARROW = 5.6f

internal const val CRANK = "CRANK"

private val plan = ContraptionPlan.drawn

/** Where a part is: to the right, up and near, how far it is tipped and how far it leans. */
private typealias Pose = List<Float>

private const val TIP = 3
private const val LEAN = 4

private val List<Float>.offset get() = Offset(this[0], this[1])

private fun Look.way(by: List<Float>) = right.offset * by[0] + up.offset * by[1] + near.offset * by[2]

private fun Look.seen(at: List<Float>) = this.at.offset + way(at)

/** By the two numbers that say how a piece lies, in whole ones. */
internal val Placement.offset get() = Offset(along.toFloat(), aside.toFloat()) / Placement.FINE.toFloat()

/** How far the crank has [turned], in degrees, and how each loose piece that is in place [lies]. */
internal data class Stance(val turned: Float, val lies: Map<LoosePiece, Offset>) {
    constructor(trap: Contraption) : this(trap.turned.toFloat(), trap.lies.mapValues { (_, lie) -> lie.offset })
}

internal fun between(from: Stance, to: Stance, by: Float) =
    Stance(lerp(from.turned, to.turned, by), to.lies.mapValues { (piece, now) -> from.lies[piece]?.let { lerp(it, now, by) } ?: now })

/** The trap at one moment: as it [stands][Stance], or so many [frame]s into how it is [going] off, with these [mice] under its cage. */
internal class TrapScene(stance: Stance, private val going: ChainReaction?, private val frame: Float, mice: List<Int>) {
    /** Where each part that moves is, by its name. One that is in no place is left out. */
    private val poses: Map<String, Pose> = buildMap {
        val angle = stance.turned * TURN / 360
        val pulled = if (going != null) 0f else ((stance.turned - PULLS_FROM) / (Contraption.SNAPS - PULLS_FROM)).coerceIn(0f, 1f) * plan.turns.pulls

        fun put(part: MovingPart, pose: Pose) = put(part.name, pose)
        fun spun(axle: List<Float>, lean: Float) = axle + listOf(0f, lean)

        for ((part, rest) in plan.rests) put(part, rest)
        val sign = plan.rests.getValue(MovingPart.SIGN)
        put(MovingPart.SIGN, sign.mapIndexed { which, each -> if (which == 2) each + pulled else each })

        for ((piece, one) in plan.loose) {
            val lie = stance.lies[piece] ?: one.waits?.let { Offset(it, 0f) } ?: continue
            put(one.part, one.lying(lie.x, lie.y))
        }
        // The marble keeps to the lowest side of its bucket as that tips
        val (right, up, near, tip) = getValue(MovingPart.BUCKET.name)
        put(MovingPart.MARBLE, listOf(right, up + IN_BUCKET * cos(tip) - IN_BUCKET * sin(tip.coerceIn(0f, 1.6f)), near - IN_BUCKET * sin(tip), 0f, 0f))

        for ((part, way) in going?.ways.orEmpty()) put(part, way.at(frame - way.from))

        with(plan.turns) {
            val (x, y, z) = CRANK
            // Where something so far from the middle of a gear is, by how far it has gone around: from the top of the red one, and from the near side of the yellow one, where they mesh
            fun onGear(far: Float, around: Float) = GEAR.let { (x, y, z) -> listOf(x + far * sin(around), y + far * cos(around), z, 0f, 0f) }
            fun onFlat(far: Float, around: Float, lean: Float = 0f) = FLAT.let { (x, y, z) -> listOf(x - far * sin(around), y, z + far * cos(around), 0f, lean) }

            put("CRANK", spun(CRANK, -angle))
            put("HANDLE", listOf(x + arm * sin(angle), y + arm * cos(angle), z, 0f, 0f))
            put("GEAR", spun(GEAR, -angle))
            put("FLAT", spun(FLAT, -angle))
            put("LUG", onFlat(lug, angle - behind, behind - angle))
            repeat(pegs) { peg ->
                put("GEAR_PEG_$peg", onGear(reach, angle + peg * TURN / pegs))
                put("FLAT_PEG_$peg", onFlat(reach, angle + (peg + 0.5f) * TURN / pegs))
            }
            put("BAR", spun(BAR, (this@buildMap.getValue(MovingPart.SIGN.name)[2] - sign[2]) / lever))
        }
        get(MovingPart.CAGE.name)?.let { put("CAGE_FRONT", it) }
        mice.zip(plan.under).forEachIndexed { at, (mouse, under) -> put("MOUSE_$mouse", under + listOf(0f, at.toFloat())) }
    }

    private fun hasMoved(part: MovingPart) = going?.ways?.get(part)?.let { it.from <= frame } == true

    private fun of(part: MovingPart): Pose = poses.getValue(part.name)

    /** What there is to see as it goes off, by the name of its framing: what that has come to. */
    val stage: String get() = when {
        hasMoved(MovingPart.CAGE) -> "DROP"
        hasMoved(MovingPart.SECOND_MARBLE) && of(MovingPart.SECOND_MARBLE)[1] > TUB -> "TOWER"
        hasMoved(MovingPart.SECOND_MARBLE) || hasMoved(MovingPart.DIVER) -> "DIVE"
        hasMoved(MovingPart.MARBLE) && of(MovingPart.MARBLE)[2] < STAIRS -> "RUN"
        else -> "KICK"
    }

    /** What is in sight in the framing called that, no farther than its picture goes. */
    fun sight(called: String): TrapSight {
        val framing = plan.framings.getValue(called)
        val look = plan.looks.getValue(framing.look)
        val across = framing.wide * look.fine
        val half = Offset(across, across * SIGHT_ASPECT) / 2f
        val about = look.seen(if (called == "RUN") of(MovingPart.MARBLE) else framing.middle)

        return TrapSight(framing.look, Offset(about.x.coerceIn(half.x, look.size[0] - half.x), about.y.coerceIn(half.y, look.size[1] - half.y)), across)
    }

    /** The parts that are seen in a [look], from the farthest to the nearest, each with what stands in front of it. */
    fun seenIn(look: Look): List<Triple<String, Pose, ContraptionPlan.Hide?>> = look.sprites.mapNotNull { (part, sprite) ->
        poses[part]?.let { pose -> Triple(part, pose, sprite.hides.firstOrNull { hide -> hide.axis.let { it == null || pose[it.ordinal] > hide.over } }) }
    }.sortedByDescending { (_, pose, hide) -> look.away.indices.sumOf { (look.away[it] * pose[it]).toDouble() } + (hide?.back ?: 0f) }
}

/** What is in sight of a [look], in the pixels of its picture: so much [across], around its [middle]. */
internal data class TrapSight(val look: String, val middle: Offset, val across: Float) {
    val box get() = Size(across, across * SIGHT_ASPECT).let { Rect(middle - it.center, it) }

    /** On its way to a [goal] in the same look for so many [seconds]. */
    fun toward(goal: TrapSight, seconds: Float): TrapSight =
        (1 - exp(-seconds * FOLLOWS)).let { by -> goal.copy(middle = lerp(middle, goal.middle, by), across = lerp(across, goal.across, by)) }

    fun isAt(goal: TrapSight) = look == goal.look && (middle - goal.middle).getDistance() < THERE && abs(across - goal.across) < THERE

    /** Where a finger is in the picture, that is at [finger] on a board so [wide]. */
    fun pointed(finger: Offset, wide: Float) = box.topLeft + finger * (across / wide)

    /** The tray that a loose [piece] waits in, and where the point is that it is held by there. */
    fun tray(piece: LoosePiece): Pair<Rect, Offset> {
        val unit = across / UNITS
        val (key) = plan.looks.getValue(look).sprites.getValue(plan.loose.getValue(piece).part.name).nearest(0f)
        val within = PADDING * unit
        val size = Size(key.cut[2] + 2 * within, key.cut[3] + 2 * within)
        val box = Rect(this.box.bottomRight - Offset(MARGIN, MARGIN) * unit - Offset(size.width, size.height), size)

        return box to box.topLeft + Offset(within, within) + key.hold.offset
    }

    /** Which way a finger drags a loose [piece] for one of either of its numbers. */
    fun ways(piece: LoosePiece): Pair<Offset, Offset> = plan.loose.getValue(piece).drags.let { (first, second) -> plan.looks.getValue(look).run { way(first) to way(second) } }

    /** Where a loose [piece] is held that both its numbers are none of. */
    fun start(piece: LoosePiece) = plan.looks.getValue(look).seen(plan.loose.getValue(piece).at)

    /** How far a point of the picture is from the axle of the crank, to the right and up. */
    fun fromAxle(at: Offset): Offset = plan.looks.getValue(look).run { solved(right.offset, up.offset, at - seen(plan.turns.CRANK)) }
}

/** How far each of two ways goes [to] there. */
internal fun solved(one: Offset, two: Offset, to: Offset): Offset {
    val over = one.x * two.y - two.x * one.y

    return Offset(to.x * two.y - to.y * two.x, one.x * to.y - one.y * to.x) / over
}

/** The picture of a part that is turned the least from this [angle], and how much further than in that it is. */
private fun ContraptionPlan.Sprite.nearest(angle: Float) = keys.map { it to (angle - it.angle).IEEErem(every) }.minBy { (_, off) -> abs(off) }

/** The turn of a flat shape in its [plane], as a picture of this look has it. */
private fun Look.turned(plane: Plane, angle: Float): Matrix {
    // Each plane by the way that the first of its two goes toward the second as it turns
    val (one, two) = when (plane) {
        Plane.LEAN -> right.offset to up.offset
        Plane.TIP -> up.offset to -near.offset
        Plane.TURN -> near.offset to right.offset
        Plane.NONE -> return Matrix()
    }
    val (toOne, toTwo) = one * cos(angle) + two * sin(angle) to two * cos(angle) - one * sin(angle)
    // Where a step to the right of the picture and one down it come to
    val (right, down) = listOf(Offset(1f, 0f), Offset(0f, 1f)).map { step -> solved(one, two, step).let { toOne * it.x + toTwo * it.y } }

    return Matrix().apply {
        values[Matrix.ScaleX] = right.x
        values[Matrix.SkewY] = right.y
        values[Matrix.SkewX] = down.x
        values[Matrix.ScaleY] = down.y
    }
}

/** The pictures of the trap from each side, less what moves, and the shapes of what stands in front of that. */
internal class TrapPictures private constructor(val sprites: ImageBitmap, val masks: ImageBitmap, val looks: Map<String, ImageBitmap>) {
    companion object {
        private val files = mapOf(
            "side" to R.drawable.mousetrapside,
            "run" to R.drawable.mousetraprun,
            "tower" to R.drawable.mousetraptower,
            "front" to R.drawable.mousetrapfront,
            "crank" to R.drawable.mousetrapcrank,
        )
        private val reading = Mutex()

        /** Over 40 MB, so every trap in sight shows the same, and they are let go with the last of those. */
        private var last = WeakReference<TrapPictures>(null)

        val shown: TrapPictures? get() = last.get()

        /** Off the main thread, since they take longer than a frame. */
        suspend fun read(resources: Resources): TrapPictures = withContext(Dispatchers.IO) {
            fun CoroutineScope.reading(@DrawableRes id: Int) = async { ImageBitmap.imageResource(resources, id) }

            reading.withLock {
                shown ?: coroutineScope {
                    val masks = reading(R.drawable.mousetrapmasks)
                    val looks = files.mapValues { (_, id) -> reading(id) }

                    TrapPictures(TrapSprites.read(resources), masks.await(), looks.mapValues { (_, look) -> look.await() })
                }.also { last = WeakReference(it) }
            }
        }
    }
}

/** Draws what is in [sight] of a [scene], with a [loose] piece that is in no place in its tray or [afloat] in the hand, and which way the crank goes if that [isAsked]. */
internal fun DrawScope.trap(scene: TrapScene, sight: TrapSight, pictures: TrapPictures, loose: LoosePiece?, afloat: Offset?, isAsked: Boolean) {
    val look = plan.looks.getValue(sight.look)
    val unit = sight.across / UNITS

    clipRect { inPicture(sight.box) {
        drawImage(pictures.looks.getValue(sight.look))
        for ((part, pose, hide) in scene.seenIn(look)) put(look, pictures, part, look.seen(pose), if (look.sprites.getValue(part).plane == Plane.TIP) pose[TIP] else pose[LEAN], hide)

        if (loose != null) {
            val (box, waits) = sight.tray(loose)

            drawRoundRect(TrayFill, box.topLeft, box.size, CornerRadius(ROUND * unit))
            drawRoundRect(TrayRim, box.topLeft, box.size, CornerRadius(ROUND * unit), Stroke(3 * unit))
            for (part in if (loose == LoosePiece.CAGE) listOf("CAGE", "CAGE_FRONT") else listOf(plan.loose.getValue(loose).part.name)) put(look, pictures, part, afloat ?: waits)
        }
        if (isAsked) arrow(look, unit)
    } }
}

/** Lays one part over the picture, held [at] there, less what stands in front of it. */
private fun DrawScope.put(look: Look, pictures: TrapPictures, part: String, at: Offset, angle: Float = 0f, hide: ContraptionPlan.Hide? = null) {
    val sprite = look.sprites.getValue(part)
    val (key, off) = sprite.nearest(angle)
    val (x, y, wide, high) = key.cut
    val (across, down) = key.hold

    fun lay() = withTransform({
        translate(at.x, at.y)
        transform(look.turned(sprite.plane, off.toFloat()))
        translate(-across, -down)
    }) { drawImage(pictures.sprites, IntOffset(x, y), IntSize(wide, high)) }

    if (hide == null || hide.cut.isEmpty()) return lay()

    // Only as much as the part may take up of what lies behind goes through a layer, which costs as much as it is large
    val (left, top, breadth, height) = hide.cut
    val corner = IntOffset(hide.at[0], hide.at[1])
    val behind = IntRect(corner, IntSize(breadth, height)).toRect().intersect(Rect(at, (wide + high).toFloat()))
    if (behind.width <= 0 || behind.height <= 0) return lay()

    clipRect(behind.left, behind.top, behind.right, behind.bottom, ClipOp.Difference) { lay() }
    clipRect(behind.left, behind.top, behind.right, behind.bottom) {
        drawContext.canvas.saveLayer(behind, Paint())
        lay()
        drawImage(pictures.masks, IntOffset(left, top), IntSize(breadth, height), corner, blendMode = BlendMode.DstOut)
        drawContext.canvas.restore()
    }
}

/** Which way the crank goes. */
private fun DrawScope.arrow(look: Look, unit: Float) {
    val (x, y, z) = plan.turns.CRANK
    val way = List(24) { (0.35f + it * 0.06f).let { angle -> look.seen(listOf(x + ARROW * sin(angle), y + ARROW * cos(angle), z)) } }
    val end = way.last()
    val on = (end - way[way.lastIndex - 2]).let { it * (44 * unit / it.getDistance()) }
    val aside = Offset(-on.y, on.x) * 0.7f

    drawPoints(way, PointMode.Polygon, Color.White, 14 * unit, StrokeCap.Round)
    drawPath(outline(listOf(end + on, end + aside, end - aside)), Color.White)
}
