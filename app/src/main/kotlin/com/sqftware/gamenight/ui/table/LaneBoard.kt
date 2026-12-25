package com.sqftware.gamenight.ui.table

import android.graphics.RuntimeShader
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitDragOrCancellation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Move.Flick
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.spinBetween
import com.sqftware.gamenight.table.spunBetween
import com.sqftware.gamenight.ui.theme.DiscSet
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.tan

// All as in the page's lane.js, in meters to the right of the middle of a bed, along it from its near end, and up

/** How long the camera takes to swing to where it looks next, in milliseconds, once that is at least so far along the bed from where it looked. */
private const val SWING = 700
private const val JUMP = 0.5f

/** How far left of the middle of the picture the camera looks while the far end is seen from over it in a corner, how wide that corner is, and how far in from the edges, all in widths of the picture. */
private const val ASIDE = 0.133f
private const val OVER_WIDE = 0.267f
private const val MARGIN = 0.036f

/** How high the camera over the far end is, so high that it sees all of it nearly straight down. */
private const val HIGH = 60f

/** How fast a finger has to be going up, in thousandths of the picture's width a second, to push what it holds, rather than leave it where it is. */
private const val PUSHES = 500f

/** A disk of a scoreboard or a swatch, seen from close by, in radii of a disk from its middle and up from its underside, and how much wider than high that is. */
private val SwatchEye = Aloft(0f, -6.8f, 5.44f)
private const val SWATCH_DEGREES = 24f
private const val SWATCH_WIDE = 0.8f

/** How wide the scoreboard is for each side at the most, of two or of more. */
private val OF_TWO = 48.dp
private val OF_MORE = 36.dp

private val Rim = Color(0x99FFFFFF)

/** What the scoreboard's disks lie on, as the page has it, so that they are not taken for disks on the table. */
private val Plate = Color(0xFF1B1410)

internal val LaneBoard = Whole(aspect = 1.9f, isAsWide = true) { pile, ui, touches, modifier -> Slid(pile, ui, touches, modifier) }

/** A camera at [eye] that looks at [target] with so many [degrees] seen from top to bottom, and its middle so far [aside] to the left, in widths of the picture. */
internal data class LanePose(val eye: Aloft, val target: Aloft, val degrees: Float, val aside: Float) {
    fun camera(size: Size) = CourtCamera(eye, target, degrees, size, Offset(size.width * (0.5f - aside), size.height / 2))

    /** Whether the far end is seen from over it as well, in a corner, as it is until the camera is nearly there. */
    val isOverSeen get() = aside > ASIDE / 2
}

private fun Lane.Vantage.from(at: Float, aside: Float) = LanePose(Aloft(0f, at + back.toFloat(), up.toFloat()), Aloft(0f, at + toward.toFloat(), 0f), degrees.toFloat(), aside)

private fun between(from: LanePose, to: LanePose, by: Float) = LanePose(between(from.eye, to.eye, by), between(from.target, to.target, by), lerp(from.degrees, to.degrees, by), lerp(from.aside, to.aside, by))

private fun eased(from: Float, to: Float, at: Float) = ((at - from) / (to - from)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** How a bed is seen while everyone looks so far [along] it: from behind whoever aims, then after the disk that slides, and from the far end as that nears it. */
internal fun Lane.Bed.pose(along: Float): LanePose {
    val far = long.toFloat()
    val near = between(sight.aiming.from(0f, ASIDE), sight.after.from(along, ASIDE), eased(sight.follows.starts.toFloat(), sight.follows.ends.toFloat(), along))

    return between(near, sight.last.from(far, 0f), eased(far - sight.nears.starts.toFloat(), far - sight.nears.ends.toFloat(), along))
}

/** Where the far end is seen from over it, in the upper right corner of a picture so large, from [Lane.Over.from] short of it to the end of its gutter. */
private fun Lane.Bed.corner(size: Size): Rect {
    val wide = size.width * OVER_WIDE

    return Rect(Offset(size.width * (1 - MARGIN) - wide, size.width * MARGIN), Size(wide, wide * ((sight.over.back + gutter) / sight.over.wide).toFloat()))
}

private fun Lane.Bed.over(size: Size): CourtCamera {
    val middle = (long - sight.over.back / 2 + gutter / 2).toFloat()
    val degrees = 2 * atan(size.height / 2 / (size.width / sight.over.wide.toFloat() * HIGH)) * 180 / Math.PI.toFloat()

    return CourtCamera(Aloft(0f, middle, HIGH), Aloft(0f, middle, 0f), degrees, size, up = Aloft(0f, 1f, 0f))
}

/** The disk of a scoreboard or a swatch as wide in a picture of any height, of which a lower one crops what is above and below it. */
private fun Lane.Bed.swatch(size: Size): CourtCamera {
    val degrees = 2 * atan(tan(SWATCH_DEGREES / 2 * PI.toFloat() / 180) * size.height * SWATCH_WIDE / size.width) * 180 / PI.toFloat()

    return CourtCamera(SwatchEye * radius.toFloat(), Aloft(0f, 0f, tall.toFloat() / 2), degrees, size)
}

/** Whether the corner over the far end of a bed shows a disk there, or its shadow. */
private fun Lane.Bed.isOver(disk: Lane.Disk) = disk.y / FINE > long - sight.over.back - radius * 4

/** Where a disk lies, in meters, by its underside. */
private fun Lane.Disk.at() = Aloft(x / FINE, y / FINE, z / FINE)

private const val FINE = Lane.FINE.toFloat()

private fun Lane.Disk.placed(at: Offset) = copy(x = (at.x * FINE).roundToInt(), y = (at.y * FINE).roundToInt(), z = 0)

private fun between(from: Lane, to: Lane, by: Float): Lane {
    // One taken off or put back for the next round is there at once, as all are on another bed
    fun Lane.Disk.isFar(other: Lane.Disk) = hypot((x - other.x) / FINE, (y - other.y) / FINE) > JUMP
    if (from.bed != to.bed || from.disks.size != to.disks.size) return to

    return to.copy(
        disks = from.disks.zip(to.disks) { was, now ->
            if (was.isFar(now)) now else now.copy(x = lerp(was.x, now.x, by), y = lerp(was.y, now.y, by), z = lerp(was.z, now.z, by), turned = spunBetween(was, now, by), spin = spinBetween(was, now, by))
        },
    )
}

/** All the uniforms of the shader of lane.glsl: its camera, the [disks], their look, and which of them is [aimed]. Only the disks are drawn where it [isBare]. */
private fun RuntimeShader.show(camera: CourtCamera, disks: List<Lane.Disk>, discs: DiscSet, isBare: Boolean = false, aimed: Int? = null) {
    fun put(name: String, at: Aloft) = setFloatUniform(name, at.x, at.y, at.z)

    put("eye", camera.eye)
    put("forward", camera.forward)
    put("right", camera.right)
    put("upward", camera.upward)
    setFloatUniform("focal", camera.focal)
    setFloatUniform("middle", camera.middle.x, camera.middle.y)
    // Any that is not there lies far under all
    setFloatUniform("at", List(Lane.DISKS) { disks.getOrNull(it)?.run { at().let { (x, y, z) -> listOf(x, y, z, side.toFloat()) } } ?: listOf(0f, 0f, -99f, 0f) }.flatten().toFloatArray())
    setFloatUniform("turn", List(Lane.DISKS) { disks.getOrNull(it)?.turned?.let { (w, x, y, z) -> listOf(x, y, z, w).map { each -> each / 1000f } } ?: listOf(0f, 0f, 0f, 1f) }.flatten().toFloatArray())
    setFloatUniform("look", discs.ordinal.toFloat())
    setFloatUniform("isBare", if (isBare) 1f else 0f)
    disks.getOrNull(aimed ?: -1)?.at()?.let { (x, y, z) -> setFloatUniform("aimed", x, y, z, 1f) } ?: setFloatUniform("aimed", 0f, 0f, 0f, -1f)
}

/** All the main picture shows at a moment, and the corner over the far end. */
private data class LaneScene(val pose: LanePose, val disks: List<Lane.Disk>, val discs: DiscSet, val aimed: Int?)

/** The next disk of a seat here, put down [at] a place on the bed, or let go there on the lane as it was then, [letGoOn], and shown there until its host has it pushed. */
private data class HeldDisk(val at: Offset, val letGoOn: Lane? = null)

/**
 * The bed as the newest snapshot has it, seen from behind its near end while someone aims, then after the disk they push, and from its far end, which is seen
 * from over it in a corner until then. While a seat here may push, any finger drags its next disk along with it, up to the limit a push starts from, and
 * lets go of it going up to push it that way, as fast as the finger went and with its twist, or else leaves it where it is. One that reaches the limit going up
 * lets go of it there, as an arm does at its reach.
 */
@Composable
private fun Slid(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val lane = pile.pieces.firstOrNull() as? Lane ?: return
    val bed = lane.bed
    val (seat, push) = touches.live { it.shoot } ?: (null to null)
    var held by rememberHeld<HeldDisk> { it.letGoOn != null }
    val along = lane.along / FINE
    val looked = remember { floatArrayOf(along) }
    val isSwung = abs(along - looked[0]) >= JUMP
    looked[0] = along
    val pose = gliding(bed.pose(along), millis = if (isSwung) SWING else GLIDE_MILLIS, easing = if (isSwung) EaseOutCubic else LinearEasing, between = ::between)
    val now = gliding(lane, between = ::between)
    val discs = LocalTableColors.current.discs
    val said by rememberUpdatedState(lane)
    // One let go is not taken up again until its host has it pushed
    val canPush by rememberUpdatedState(lane.next != null && push != null)
    val scene = {
        val lying = now()
        val placed = held?.takeIf { (it.letGoOn == null && canPush) || it.letGoOn == said }
        LaneScene(pose(), lying.disks.mapIndexed { index, disk -> placed?.takeIf { index == lying.next }?.let { disk.placed(it.at) } ?: disk }, discs, lying.next)
    }
    val isSettled by settled(scene)
    // What a finger holds is drawn with less detail, or each move would wait on all of it
    var isDragged by remember { mutableStateOf(false) }
    val (main, over) = List(2) { rememberTracedPicture(bed.shader) }

    val start by rememberUpdatedState(lane.disks.getOrNull(lane.next ?: -1)?.let { Offset(it.x / FINE, it.y / FINE) })
    val onPush by rememberUpdatedState { at: Offset, toward: Float, fast: Float, twist: Float ->
        val made = push?.copy(
            toward = Move.Shoot.toward(toward.toDouble()), fast = fast.roundToInt().coerceAtMost(Flick.FASTEST), from = bed.across(at.x), behind = bed.behind(at.y),
            twist = Move.Shoot.twist(twist.toDouble()),
        )?.takeIf(push::covers)

        held = HeldDisk(at, letGoOn = lane.takeIf { made != null })
        made?.let { touches.onMove(checkNotNull(seat), it) }
    }

    Box(modifier) {
        Box(
            Modifier
                .matchParentSize()
                .testTag(pileTag(pile.id))
                .semantics { contentDescription = pile.label.shown() }
                .systemGestureExclusion()
                .pointerInput(bed) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val from = held.let { if (it?.letGoOn != null) null else it?.at ?: start }?.takeIf { canPush } ?: return@awaitEachGesture

                        down.consume()
                        val camera = pose().camera(size.toSize())
                        val seen = camera.see(Aloft(from.x, from.y, 0f))
                        val trail = mutableListOf(down.uptimeMillis to down.position)
                        var at = from
                        var isReached = false
                        isDragged = true
                        while (!isReached) {
                            val change = awaitDragOrCancellation(down.id) ?: break
                            change.consume()
                            trail += change.uptimeMillis to change.position

                            val point = camera.onFloor(seen + change.position - down.position)
                            isReached = point.y >= bed.limit
                            at = bed.holding(point)
                            held = HeldDisk(at)
                        }
                        isDragged = false
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (!isReached && up?.pressed != false) return@awaitEachGesture

                        if (!isReached) up?.let { trail += it.uptimeMillis to it.position }
                        val flick = flicked(trail) / size.width.toFloat() * 1000f
                        if (-flick.y >= PUSHES && -flick.y >= abs(flick.x)) onPush(at, camera.along(flick, Aloft(at.x, at.y, 0f)), flick.getDistance(), twisted(trail, size.width.toFloat()))
                    }
                }
                .drawBehind {
                    val seen = scene()
                    val isStill = isSettled && !isDragged
                    val whole = size
                    main.draw(this, seen, isStill) { show(seen.pose.camera(whole), seen.disks, seen.discs, aimed = seen.aimed) }
                    if (seen.pose.isOverSeen) {
                        val corner = bed.corner(size)
                        val far = seen.disks.filter(bed::isOver)
                        over.draw(this, far to seen.discs, isStill, corner) { show(bed.over(corner.size), far, seen.discs) }
                        drawRect(Rim, corner.topLeft, corner.size, style = Stroke(1.dp.toPx()))
                    }
                },
        )
        // Clear of the corner over the far end, however small the picture
        Scoreboard(bed, lane.scores, Modifier.fillMaxWidth(1 - MARGIN - OVER_WIDE).padding(8.dp).wrapContentWidth(Alignment.Start))
    }
}

/** What each side has scored, under one of its disks. */
@Composable
private fun Scoreboard(bed: Lane.Bed, scores: List<Int>, modifier: Modifier) {
    val style = MaterialTheme.typography.titleMedium

    Row(modifier.width((if (scores.size > 2) OF_MORE else OF_TWO) * scores.size)) {
        for ((side, score) in scores.withIndex()) {
            Column(Modifier.weight(1f)) {
                DiscSwatch(bed, side, Modifier.fillMaxWidth().aspectRatio(SWATCH_WIDE).background(Plate))
                Text("$score", Modifier.fillMaxWidth(), maxLines = 1, style = style, textAlign = TextAlign.Center, autoSize = TextAutoSize.StepBased(10.sp, style.fontSize))
            }
        }
    }
}

/** A disk of a [side] of a [bed], in the look of the table and by itself. */
@Composable
internal fun DiscSwatch(bed: Lane.Bed, side: Int, modifier: Modifier) {
    val picture = rememberTracedPicture(bed.shader)
    val discs = LocalTableColors.current.discs

    Box(
        modifier.drawBehind {
            val whole = size
            picture.draw(this, side to discs, isStill = true) { show(bed.swatch(whole), listOf(Lane.Disk(side, 0, 0)), discs, isBare = true) }
        },
    )
}

/** Where a finger at [point] holds a disk. */
private fun Lane.Bed.holding(point: Offset) = holding(Vector(point.x.toDouble(), point.y.toDouble())).let { (x, y) -> Offset(x.toFloat(), y.toFloat()) }

/** How far across from its left, and how far short of the limit, a push starts there, as [Lane.Bed.letGo] has it. */
private fun Lane.Bed.across(x: Float) = thousandths(x + (half - radius).toFloat(), 2 * (half - radius).toFloat())

private fun Lane.Bed.behind(y: Float) = thousandths(limit.toFloat() - y, (limit - start).toFloat())
