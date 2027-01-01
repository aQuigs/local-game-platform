package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.table.Gallows
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Quaternion
import com.sqftware.gamenight.table.Quilting
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Spun
import com.sqftware.gamenight.table.Tiling
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlinx.coroutines.delay

/** How a pile is drawn as one thing: how tall, in its widths, in how much of the height there is, and what it looks like, to the [TableUi] and the touches of those at it. One that [isAsWide] takes all the width, however little its height, and one [abreast] of others so much of it. One that [isList] scrolls, so beside another it has at least half the width, and all the height. In How to play it may be less tall, as [pictured]. */
internal class Whole(val aspect: Float, val share: Float = 1f, val isAsWide: Boolean = false, val abreast: Float = 0.6f, val isList: Boolean = false, val pictured: Float = aspect, val draw: @Composable (PileView, TableUi, Touches, Modifier) -> Unit)

internal val PileView.isWhole: Boolean get() = layout != PileLayout.ASIDE && place !is PilePlace.Cell && kind in setOf(PieceKind.PEG, PieceKind.PAPER, PieceKind.PAD, PieceKind.WORD_CARD, PieceKind.STRIP, PieceKind.LETTER_DIE, PieceKind.POND, PieceKind.TUBE, PieceKind.SPRING_TRAY, PieceKind.DESK, PieceKind.YARD, PieceKind.RING, PieceKind.MAZE, PieceKind.ALLEY, PieceKind.ICE_TRAY, PieceKind.MAT, PieceKind.MONKEYS, PieceKind.BLOCK_TOWER, PieceKind.LENSES, PieceKind.HOOPS, PieceKind.LANE, PieceKind.POOL_TABLE, PieceKind.POCKET_BOARD, PieceKind.TILING, PieceKind.QUILTING, PieceKind.TISSUE_HOOP, PieceKind.FINGER_SPOTS, PieceKind.FILINGS, PieceKind.FORM, PieceKind.TRAY, PieceKind.CONTRAPTION)

/** Whether what is in a pile of these moves many times a second, so that it is drawn by itself from the newest snapshot, in all the height there is. */
internal val PieceKind.isLive: Boolean get() = this in Live

private val Live = setOf(PieceKind.POND, PieceKind.TUBE, PieceKind.DESK, PieceKind.YARD, PieceKind.RING, PieceKind.MAZE, PieceKind.ALLEY, PieceKind.ICE_TRAY, PieceKind.MAT, PieceKind.LENSES, PieceKind.MONKEYS, PieceKind.BLOCK_TOWER, PieceKind.HOOPS, PieceKind.LANE, PieceKind.POOL_TABLE, PieceKind.POCKET_BOARD, PieceKind.TISSUE_HOOP, PieceKind.FINGER_SPOTS, PieceKind.FILINGS, PieceKind.CONTRAPTION)

/** How long what is in one takes to get to where it is now, which is as long as until it is somewhere else. */
internal const val GLIDE_MILLIS = Spun.TICK

/**
 * Has [tick] run for every so many [nanos] that have gone by whenever [next] comes, which says when that is, but only so many [times] at once, so that a toy
 * this screen moves by itself goes as fast as on any other however busy this one is. Each is due halfway between two frames, where there is one for each, or
 * a clock that is a little off would have none in one frame and two in the next.
 */
internal suspend fun everyTick(nanos: Long, times: LongRange, next: suspend () -> Long, tick: () -> Unit): Nothing {
    var upTo = next() - nanos / 2

    while (true) {
        val now = next()
        val due = ((now - upTo) / nanos).coerceIn(times)

        upTo = (upTo + due * nanos).coerceIn(now - nanos, now)
        repeat(due.toInt()) { tick() }
    }
}

/** This pile as the [newest] snapshot has it. */
internal fun PileView.latest(newest: State<Snapshot?>?): PileView = newest?.value?.view?.piles?.firstOrNull { it.id == id } ?: this

/** Those of a [kind] of which every seat may have one, each as it last is: one that is everyone's first, and then in turn from the one who is here, as the names over them are. */
internal fun TableUi.ofEach(kind: PieceKind): List<PileView> {
    val inTurn = (seats.firstOrNull { it.here }?.let(seats::inTurnFrom) ?: seats).map { it.seat }

    return view.piles.filter { it.kind == kind }.sortedBy { inTurn.indexOf(it.id.seat) }.map { it.latest(newest) }
}

/** To the right, away from whoever looks, and up, from wherever a board is measured. */
internal data class Aloft(val x: Float, val y: Float, val z: Float) {
    /** Counterclockwise as seen from above. */
    fun turned(angle: Float) = (cos(angle) to sin(angle)).let { (cos, sin) -> Aloft(x * cos - y * sin, x * sin + y * cos, z) }

    operator fun minus(other: Aloft) = Aloft(x - other.x, y - other.y, z - other.z)

    operator fun plus(other: Aloft) = Aloft(x + other.x, y + other.y, z + other.z)

    operator fun times(by: Float) = Aloft(x * by, y * by, z * by)

    infix fun dot(other: Aloft) = x * other.x + y * other.y + z * other.z

    val length get() = sqrt(this dot this)

    fun unit() = this * (1 / length)

    infix fun cross(other: Aloft) = Aloft(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x)
}

internal fun between(from: Aloft, to: Aloft, by: Float) = Aloft(lerp(from.x, to.x, by), lerp(from.y, to.y, by), lerp(from.z, to.z, by))

/** How something is turned, as a [Quaternion], for drawing it. */
internal data class Turn(val i: Float, val j: Float, val k: Float, val w: Float) {
    /** Where a point is once it is turned so. */
    fun of(at: Aloft): Aloft = Aloft(i, j, k).let { axis -> at + (axis cross ((axis cross at) + at * w)) * 2f }

    /** So far [by] of the shorter way to another. */
    fun toward(to: Turn, by: Float): Turn {
        val far = if (i * to.i + j * to.j + k * to.k + w * to.w < 0) -by else by
        val near = 1 - by
        val mixed = Turn(i * near + to.i * far, j * near + to.j * far, k * near + to.k * far, w * near + to.w * far)
        val long = mixed.run { sqrt(i * i + j * j + k * k + w * w) }

        return mixed.run { Turn(i / long, j / long, k / long, w / long) }
    }
}

internal val Quaternion.turn: Turn get() = Turn(x.toFloat(), y.toFloat(), z.toFloat(), w.toFloat())

/** How its host says it is turned, or as it was made if that makes no sense. */
internal val Spun.turn: Turn get() = (Quaternion.of(turned) ?: Quaternion.NONE).turn

/** A board seen from so many [degrees] down from level: where a point of it is [seen], and how near it is, the nearest the most. */
internal class Tilt(degrees: Int) {
    private val sin = sin(degrees * PI / 180).toFloat()
    val cos = cos(degrees * PI / 180).toFloat()

    fun seen(at: Aloft) = Offset(at.x, -at.z * cos - at.y * sin)

    fun nearness(at: Aloft) = at.z * sin - at.y * cos

    /** How a [way] on it shows on what is seen: to the right, up and toward the eye. */
    fun straightOn(way: Aloft) = seen(way).let { (x, down) -> Aloft(x, -down, nearness(way)) }

    /** Where a point [seen] lies on the level the board is measured up from, to the right and away. */
    fun onFloor(seen: Offset) = Offset(seen.x, -seen.y / sin)
}

/**
 * Looks from [eye] at [target] onto a picture so large, which sees [fov] degrees from top to bottom, with its sides upright, as a three.js camera with z up does,
 * and has what it looks at in its [middle]. Straight down, its top is [up] that way.
 */
internal class CourtCamera(val eye: Aloft, private val target: Aloft, fov: Float, val size: Size, val middle: Offset = size.center, up: Aloft = Aloft(0f, 0f, 1f)) {
    val forward = (target - eye).unit()
    val right = (forward cross up).unit()
    val upward = right cross forward
    val focal = size.height / 2 / tan(fov / 2 * PI.toFloat() / 180)

    /** How much it sees across, in radians. */
    val across = 2 * atan(size.width / 2 / focal)

    fun depth(at: Aloft) = (at - eye) dot forward

    /** Where a point is in an OpenGL picture, as a row for each of how far right, up, ahead and how near it is there, column by column. */
    val matrix: FloatArray get() {
        val (near, end) = (target - eye).length.let { 0.2f * it to 6 * it }
        fun row(way: Aloft, size: Float = 1f, more: Float = 0f) = floatArrayOf(way.x * size, way.y * size, way.z * size, more - (way dot eye) * size)
        // What it looks at is wherever its middle is
        val rows = listOf(
            row(right * (2 * focal / size.width) + forward * (2 * middle.x / size.width - 1)),
            row(upward * (2 * focal / size.height) + forward * (1 - 2 * middle.y / size.height)),
            row(forward, (end + near) / (end - near), -2 * end * near / (end - near)),
            row(forward),
        )

        return FloatArray(16) { rows[it % 4][it / 4] }
    }

    /** The way it looks at a point of the picture. */
    fun toward(seen: Offset) = (forward * focal + right * (seen.x - middle.x) + upward * (middle.y - seen.y)).unit()

    /** How large a unit is drawn there. */
    fun scale(at: Aloft) = focal / depth(at)

    fun see(at: Aloft) = see(at.x, at.y, at.z)

    /** As of so many points a frame that each would be one thing more to make and forget. */
    fun see(x: Float, y: Float, z: Float): Offset {
        val (ax, ay, az) = eye
        val scale = focal / ((x - ax) * forward.x + (y - ay) * forward.y + (z - az) * forward.z)

        return Offset(
            middle.x + scale * ((x - ax) * right.x + (y - ay) * right.y + (z - az) * right.z),
            middle.y - scale * ((x - ax) * upward.x + (y - ay) * upward.y + (z - az) * upward.z),
        )
    }

    /** Whether what faces [out] there is seen from its front. */
    fun faces(at: Aloft, out: Aloft) = (eye - at) dot out > 0

    /** Which way over the floor a finger goes that is seen to go so from [at], in radians clockwise from away. */
    fun along(way: Offset, at: Aloft): Float {
        val from = see(at)
        val east = see(at + Aloft(0.001f, 0f, 0f)) - from
        val north = see(at + Aloft(0f, 0.001f, 0f)) - from
        val over = east.x * north.y - east.y * north.x

        return atan2((way.x * north.y - way.y * north.x) / over, (east.x * way.y - east.y * way.x) / over)
    }

    /** Where on the floor a point of the picture is seen, or far off where that is above the horizon. */
    fun onFloor(seen: Offset): Offset {
        val ray = toward(seen)
        val far = if (ray.z < -0.001f) -eye.z / ray.z else 100f

        return Offset(eye.x + ray.x * far, eye.y + ray.y * far)
    }

    /** How a way shows on a picture of something round with its middle [at], seen straight on: to the right, up and toward the eye, as [Tilt.straightOn] has it. */
    fun straightOn(at: Aloft): (Aloft) -> Aloft {
        val toward = (eye - at).unit()
        val across = (Aloft(0f, 0f, 1f) cross toward).unit()
        val up = toward cross across

        return { way -> Aloft(way dot across, way dot up, way dot toward) }
    }

    /** How flat the level floor is seen there: what a circle on it is squashed to from top to bottom. */
    fun flatness(at: Aloft) = (eye.z / (at - eye).length).coerceIn(0.1f, 1f)
}

/** Which way a ball is turned: where two of its axes point, and the third square to both. */
internal class Orientation(val x: Aloft, val y: Aloft) {
    val z get() = x cross y
}

/** A soft round shadow [wide] across, drawn [at] its middle on a floor seen as [flat] as that. */
internal fun DrawScope.shadow(at: Offset, wide: Float, flat: Float, ink: Color) =
    scale(1f, flat, at) { drawCircle(Brush.radialGradient(listOf(ink, Color.Transparent), at, wide / 2), wide / 2, at) }

/** Draws in the units of a [picture] as wide as this, from its corner. */
internal fun DrawScope.inPicture(picture: Rect, draw: DrawScope.() -> Unit) = (size.width / picture.width).let { unit ->
    withTransform({
        scale(unit, unit, Offset.Zero)
        translate(-picture.left, -picture.top)
    }, draw)
}

/**
 * Does [action] where each finger comes down, however many are down already, in widths of what is touched from its corner. It is the first
 * [action] given, so it reads what changes from state.
 */
internal fun Modifier.onEachDown(action: (Offset) -> Unit) = pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent().changes.firstOrNull { it.changedToDown() }?.let { action(it.position / size.width.toFloat()) } }
}

/** The times and places, as [at] has them, of a finger from where it came [down] to where it was lifted, or null if it was taken away instead. */
internal suspend fun AwaitPointerEventScope.trailOf(down: PointerInputChange, at: (PointerInputChange) -> Offset): List<Pair<Long, Offset>>? {
    val trail = mutableListOf(down.uptimeMillis to at(down))
    val isLifted = drag(down.id) {
        it.consume()
        trail += it.uptimeMillis to at(it)
    }

    currentEvent.changes.firstOrNull { it.id == down.id }?.let { trail += it.uptimeMillis to at(it) }
    return trail.takeIf { isLifted }
}

/** How long the end of a flick is, in milliseconds, which is as fast as the whole of it. */
internal const val FLICK_END = 90

/** The least a flick is taken to last, in milliseconds, since a finger's last two places can come a moment apart. */
private const val SHORTEST_FLICK = 12L

/** How far a flick goes before [twisted] reads its twist, in thousandths of the screen's width, since a finger's shake turns a shorter one any way. */
private const val TWIST_FROM = 40

/** How fast a finger went over the end of a flick, from the times and places on its [trail], in what those are measured in each second. */
internal fun flicked(trail: List<Pair<Long, Offset>>): Offset {
    val end = endOf(trail)

    return (end.last().second - end.first().second) * (1000f / end.lasted)
}

/**
 * How fast the way a finger went turned over a flick, from the times and places on its [trail] on a screen [across] wide, in radians a second clockwise as seen:
 * from the way it went over the first half of its path to the way it went over the second. The flick is where the finger went at least three quarters of its
 * pace over the end, up to the last of that, since a finger at rest shakes, and one dragged slowly aside before it flicks has not twisted.
 */
internal fun twisted(trail: List<Pair<Long, Offset>>, across: Float): Float {
    val end = endOf(trail)
    val steps = end.zipWithNext { (_, from), (_, to) -> (to - from).getDistance() }
    val pace = steps.sum() / end.lasted
    val isSlow = { step: Int -> steps[step] < pace * 0.75f * (end[step + 1].first - end[step].first) }
    val lastFast = steps.indices.lastOrNull { steps[it] > 0 && !isSlow(it) } ?: return 0f
    val begins = (0 until lastFast).lastOrNull(isSlow)?.plus(1) ?: 0
    val (flick, ways) = end.subList(begins, lastFast + 2) to steps.subList(begins, lastFast + 1)
    val length = ways.sum()
    if (length < across * TWIST_FROM / 1000) return 0f

    var gone = 0f
    var step = 0
    while (gone + ways[step] < length / 2) gone += ways[step++]
    val middle = lerp(flick[step].second, flick[step + 1].second, (length / 2 - gone) / ways[step])
    val (first, second) = middle - flick.first().second to flick.last().second - middle

    return atan2(first.x * second.y - first.y * second.x, first.x * second.x + first.y * second.y) * 2000f / flick.lasted
}

/** The end of a flick on a [trail], its last [FLICK_END] milliseconds. */
private fun endOf(trail: List<Pair<Long, Offset>>): List<Pair<Long, Offset>> = trail.last().first.let { until -> trail.dropWhile { (time) -> until - time >= FLICK_END } }

/** How long these times and places took, in milliseconds, as no less than [SHORTEST_FLICK]. */
private val List<Pair<Long, Offset>>.lasted get() = maxOf(last().first - first().first, SHORTEST_FLICK)

/** What is on its way [to] where it is now from wherever it was, as [between] has it, in so many [millis]. */
@Composable
internal fun <T> gliding(to: T, millis: Int = GLIDE_MILLIS, easing: Easing = LinearEasing, between: (from: T, to: T, by: Float) -> T): () -> T {
    val way = remember { Animatable(1f) }
    val trip = remember { mutableListOf(to, to) }

    fun now() = between(trip[0], trip[1], way.value)

    LaunchedEffect(to) {
        trip[0] = now()
        trip[1] = to
        way.snapTo(0f)
        way.animateTo(1f, tween(millis, easing = easing))
    }

    return ::now
}

/** How often others are told how something is held that moves all the while, in milliseconds. */
internal const val REPORTS = 2 * GLIDE_MILLIS

/** How long a move let go is shown made until its host shows it, as one it refuses never is, in milliseconds. */
private const val AHEAD = 1000L

/** What a finger holds on a board, or let go, as [isLetGo] tells, which is forgotten once shown for [AHEAD]. */
@Composable
internal fun <T : Any> rememberHeld(isLetGo: (T) -> Boolean): MutableState<T?> {
    val held = remember { mutableStateOf<T?>(null) }
    // Read here only as it is let go, so that the board is not composed anew at every move of a finger
    val letGo by remember { derivedStateOf { held.value?.takeIf(isLetGo) } }

    LaunchedEffect(letGo) {
        if (letGo == null) return@LaunchedEffect
        delay(AHEAD)
        if (held.value === letGo) held.value = null
    }

    return held
}

/** The kinds of which there may be several piles, as one of each seat's own, all drawn as one. */
private val AsOne = setOf(PieceKind.PAD, PieceKind.MAZE, PieceKind.MAT, PieceKind.STRIP)

/**
 * How [all] the piles that are drawn whole share a place so wide and at most so high: side by side where it is much wider than high, with one that takes all the width under the rest of them, or else one over another.
 * A seat played [here] has its own maze drawn larger. Those [inLesson] are as tall as they are pictured.
 */
internal class Wholes(all: List<PileView>, private val width: Dp, high: Dp, here: Seat?, private val inLesson: Boolean = false) {
    // The first of them has the others with it
    private val piles = all.distinctBy { if (it.kind in AsOne) it.kind else it.id }
    private val areAbreast = piles.size > 1 && width > high * 1.4f
    private val room = (high - Gap * piles.size).coerceAtLeast(0.dp)

    private val mazes = all.filter { it.kind == PieceKind.MAZE }.let { mazes -> mazes(mazes.size, hasOwn = here != null && mazes.any { it.id.seat == here }) }

    private val strips = paperStrips(all.filter { it.kind == PieceKind.STRIP }, if (areAbreast) width / 2 else width, canScroll = !inLesson)

    // Pads have the height that the others leave
    private val underPads = if (areAbreast) 0.dp else piles.filter { it.kind != PieceKind.PAD }.tall()
    private val pads = pads(all.filter { it.kind == PieceKind.PAD }, isWide = width > (high - underPads) * 1.2f, areRead = strips.isList)

    private val PileView.whole: Whole get() = when (kind) {
        PieceKind.PEG -> PegBoard
        PieceKind.LETTER_DIE -> LetterTray
        PieceKind.POND -> PondBoard
        PieceKind.TUBE -> TubeBoard
        PieceKind.SPRING_TRAY -> SpringTrayBoard
        PieceKind.DESK -> DeskBoard
        PieceKind.YARD -> YardBoard
        PieceKind.RING -> RingBoard
        PieceKind.MAZE -> mazes
        PieceKind.ALLEY -> AlleyBoard
        PieceKind.ICE_TRAY -> IceTrayBoard
        PieceKind.MAT -> MatBoard
        PieceKind.LENSES -> LensesBoard
        PieceKind.MONKEYS -> MonkeysBoard
        PieceKind.BLOCK_TOWER -> BlockTowerBoard
        PieceKind.HOOPS -> HoopsBoard
        PieceKind.LANE -> LaneBoard
        PieceKind.POOL_TABLE -> PoolBoard
        PieceKind.POCKET_BOARD -> PocketedBoard
        PieceKind.CONTRAPTION -> ContraptionBoard
        PieceKind.TISSUE_HOOP -> TissueHoopBoard
        PieceKind.FINGER_SPOTS -> FingerSpotsBoard
        PieceKind.FILINGS -> FilingsBoard
        PieceKind.TILING -> tilingBoard(pieces.first() as Tiling)
        PieceKind.QUILTING -> quiltingBoard(pieces.first() as Quilting)
        PieceKind.FORM -> FormSheet
        PieceKind.PAD -> pads
        PieceKind.WORD_CARD -> WordCardWhole
        PieceKind.STRIP -> strips
        PieceKind.TRAY -> TrayBehind
        else -> if (pieces.any { it is Gallows }) GallowsSheet else WordSheet
    }

    private val PileView.tall: Dp get() = whole.run { min(width * if (inLesson) pictured else aspect, if (kind == PieceKind.PAD) room - underPads else room * share) }

    private fun List<PileView>.tall(): Dp = fold(0.dp) { sum, each -> sum + each.tall }

    /** The height of the one that the others are beside. */
    private val first: Dp get() = piles.first().whole.run { min(width * (if (strips.isList) minOf(abreast, 0.5f) else abreast) * aspect, room) }

    // Each one's share may be more than what the others leave, so all of them give way alike, but for a strip alone, which could not be read
    private val heights = if (areAbreast) listOf(if (strips.isList) room else first) else {
        val kept = piles.filter { it.kind == PieceKind.STRIP && !strips.isList }
        val part = minOf(1f, (room - kept.tall()) / (piles - kept).tall())

        piles.map { if (it in kept) it.tall else it.tall * part }
    }

    /** With a gap after each. */
    val height: Dp = heights.fold(0.dp) { sum, each -> sum + each + Gap }

    val size: DpSize get() = DpSize(if (areAbreast) width else piles.zip(heights).maxOf { (pile, high) -> pile.whole.run { if (isAsWide) width else high / aspect } }, height)

    @Composable
    fun Draw(ui: TableUi, touches: Touches, modifier: Modifier = Modifier) {
        @Composable
        fun Each(pile: PileView, modifier: Modifier) = pile.whole.draw(pile, ui, touches, modifier)

        if (areAbreast) {
            val (wide, others) = piles.drop(1).partition { it.whole.isAsWide }
            val beside = others.ifEmpty { wide }

            Row(modifier.width(width).height(heights.first()), Arrangement.spacedBy(Gap), Alignment.CenterVertically) {
                Each(piles.first(), Modifier.height(first).aspectRatio(1 / piles.first().whole.aspect))
                Column(Modifier.weight(1f), Arrangement.spacedBy(Gap)) {
                    Row(Modifier.weight(beside.maxOf { it.whole.aspect }), Arrangement.spacedBy(Gap)) { for (pile in beside) Each(pile, Modifier.fillMaxHeight().weight(1f)) }
                    if (others.isNotEmpty()) for (pile in wide) Each(pile, Modifier.fillMaxWidth().weight(pile.whole.aspect))
                }
            }
        } else {
            Column(modifier, Arrangement.spacedBy(Gap), Alignment.CenterHorizontally) {
                for ((pile, high) in piles.zip(heights)) Each(pile, if (pile.kind == PieceKind.STRIP && inLesson) Modifier.width(width).heightIn(min = high) else if (pile.whole.isAsWide) Modifier.size(width, high) else Modifier.height(high).aspectRatio(1 / pile.whole.aspect))
            }
        }
    }
}
