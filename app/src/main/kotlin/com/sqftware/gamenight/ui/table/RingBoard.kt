package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Move.Flick
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.put
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

// All as in the page's ring.js, in meters east and north of the middle of the ring, and up

private const val RING = Ring.RING.toFloat()
private const val COURT = Ring.COURT.toFloat()

/** The border, as high as it stands over the court and as wide on top, and a line that is painted. */
private const val BORDER = 0.038f
private const val WIDE = 0.089f
private const val LINE = 0.012f

/** How near to a shooter a finger starts to flick it or slide it, in widths of the court as drawn, how far it goes before that is told, and how long the end of a flick is. */
private const val REACH = 0.12f
private const val SLOP = 0.02f
private const val LAST = 90

/** What part of the width a slow drag turns the aim by, of all the camera sees across, and how much more each width a second faster. */
private const val FINELY = 0.5f
private const val FASTER = 1f

/** How long the camera takes to swing around to where it looks next, in milliseconds, and to keep up with what rolls. */
private const val SWING = 500
private const val FOLLOW = 300

/** How many steps the camera may pull back by to keep what rolls in the picture, and how much of each edge of the picture that keeps clear of. */
private const val PULLS = 25
private const val EDGE = 0.06f

/** Nearer than this to the camera, in meters, nothing is drawn. */
private const val NEAR = 0.05f

/**
 * Where so much of the court is seen that a marble would be a speck, a target is drawn this large across, and a shooter as much larger as it
 * is, but neither more than so many times its size, which keeps those racked side by side apart.
 */
private val LEAST = 6.dp
private const val MOST = 3f

private val Sand = Color(0xFFD9C9A6)
private val Paint = Color(0xFF86C9E6)
private val Cream = Color(0xFFF1E7A8)
private val Wood = listOf(Color(0xFF8A3330), Color(0xFF6E2724), Color(0xFF5A1F1D))
private val Shade = Color(0x55203040)

/** How many ways the marbles that are no one's are seen turned, each a picture of its own, and how many looks the shooters have after those. */
private const val TURNS = 6
private const val SHOOTERS = 6

private val marbles = PictureSheet(R.drawable.ringmarbles, columns = TURNS + SHOOTERS)

internal val RingBoard = Whole(aspect = 2f, isAsWide = true) { pile, ui, touches, modifier -> Court(pile, ui, touches, modifier) }

/** How the camera looks: from so far back from where a shot starts and so high, at the court so far ahead of that, with so many degrees seen from top to bottom. */
internal data class Lens(val back: Float, val up: Float, val ahead: Float, val fov: Float)

internal val Aiming = Lens(back = 2.5f, up = 0.9f, ahead = 0.8f, fov = 12f)

// Farther ahead, to see the line a lag is shot toward
private val Lagging = Lens(back = 2.5f, up = 0.9f, ahead = 1f, fov = 14f)

// From behind the middle, the whole court and its border, whichever way it looks, on a picture as narrow as a phone's
private val Overall = Lens(back = 4.5f, up = 7.8f, ahead = 0f, fov = 60f)

/** How far up and back a camera has pulled to keep what a shot set rolling in sight, which it holds until the shot is seen, rather than swing back in as each stops. */
internal class Pulled(var by: Float = 0f)

/** Behind [at], looking along [toward], in radians clockwise from the north. */
internal data class Sight(val at: Offset, val toward: Float, val lens: Lens)

/**
 * What a seat has chosen of a shot it has yet to make: where it starts, [from] where on the line if it may choose, and which way. That is
 * only made whole as the shot is, so that a slow drag, which moves it less than one at a time, still adds up.
 */
private data class ShotAim(val at: Offset, val toward: Float, val from: Float?)

private fun Vector.offset() = Offset(x.toFloat(), y.toFloat())

private fun way(toward: Float) = Offset(sin(toward), cos(toward))

private fun toward(from: Offset, to: Offset) = (to - from).let { atan2(it.x, it.y) }

/** Where a shot starts [from] so far along the line once that is made whole, as it is when the shot is sent. */
private fun spot(from: Float) = Ring.onLine(from.roundToInt().mod(Move.Shoot.ALONG)).offset()

private const val SOUTH = Move.Shoot.ALONG / 2f

/** The marble that is no one's in the ring nearest [at], or else the middle. */
private fun Ring.nearest(at: Offset) = nearestTo(Vector(at.x.toDouble(), at.y.toDouble()))?.at?.offset() ?: Offset.Zero

/**
 * Where a camera on a picture so large looks while nobody here aims: along the lag at every shooter and the line ahead of each, or along a
 * shot until it is seen, as far back as has kept all it set rolling in sight, or behind the shooter of whose shot it is at what it would aim
 * at, or behind a shooter in the lag.
 */
internal fun Ring.look(seat: Seat?, size: Size, pulled: Pulled): Sight {
    val lens = if (shooting == null) Lagging else Aiming
    val shot = marbles.firstOrNull { it.shot != null && it.seat == seat }?.shot ?: marbles.firstNotNullOfOrNull { it.shot }
    val shooter = marbles.firstOrNull { it.seat != null && it.seat == (shooting ?: seat) } ?: marbles.firstOrNull { shooting == null && it.seat != null }
    val along = shot?.let { Sight(it.at.offset(), Move.Shoot.radians(it.toward).toFloat(), lens) }
    val rolling = marbles.filter { it.isRolling }.map { it.at.offset() }

    return when {
        along != null && shooting == null -> along.framing(marbles.filter { it.shot != null }.flatMap { listOf(it.at.offset(), Offset(it.at.x.toFloat(), RING)) }, size, pulled)
        along != null -> along.framing(rolling, size, pulled)
        shooter == null -> Sight(spot(SOUTH), 0f, lens)
        shooting == null -> Sight(shooter.at.offset(), 0f, lens)
        else -> shooter.at.offset().let { Sight(it, toward(it, nearest(it)), lens) }
    }
}

/** Where a seat starts to aim [shoot]: from the south of the line toward the middle, or else from where its shooter lies, at what is nearest or in the lag ahead. */
private fun Ring.aim(seat: Seat, shoot: Move.Shoot): ShotAim {
    val at = marbles.firstOrNull { it.seat == seat }?.at?.offset()

    return when {
        shoot.from != null || at == null -> ShotAim(spot(SOUTH), 0f, SOUTH)
        shooting == null -> ShotAim(at, 0f, null)
        else -> ShotAim(at, toward(at, nearest(at)), null)
    }
}

/** This, pulled as little farther up and back toward the middle as shows all of [points] clear of the edges of a picture so large, up to the whole court, and no less than it was. */
private fun Sight.framing(points: List<Offset>, size: Size, pulled: Pulled): Sight {
    if (size.minDimension <= 0f) return this
    val whole = Sight(Offset.Zero, toward, Overall)

    pulled.by = (0..PULLS).map { it.toFloat() / PULLS }.firstOrNull { by -> by >= pulled.by && CourtCamera(between(this, whole, by), size).run { points.all { shows(flat(it.x, it.y)) } } } ?: 1f
    return between(this, whole, pulled.by)
}

private fun between(from: Sight, to: Sight, by: Float): Sight {
    val turn = ((to.toward - from.toward) % (2 * PI.toFloat()) + 3 * PI.toFloat()) % (2 * PI.toFloat()) - PI.toFloat()
    val lens = from.lens.run { Lens(lerp(back, to.lens.back, by), lerp(up, to.lens.up, by), lerp(ahead, to.lens.ahead, by), lerp(fov, to.lens.fov, by)) }

    return Sight(from.at + (to.at - from.at) * by, from.toward + turn * by, lens)
}

private fun between(from: Ring, to: Ring, by: Float): Ring {
    // One picked up or put down is there at once
    if (from.marbles.map { it.seat } != to.marbles.map { it.seat }) return to

    return to.copy(marbles = from.marbles.zip(to.marbles) { was, now -> now.copy(x = lerp(was.x, now.x, by), y = lerp(was.y, now.y, by)) })
}

/** Looks from behind where a shot starts at the court, onto a picture so large. */
internal class CourtCamera(look: Sight, private val size: Size) {
    private val way = way(look.toward)
    val eye = Aloft(look.at.x - way.x * look.lens.back, look.at.y - way.y * look.lens.back, look.lens.up)
    private val forward = (Aloft(look.at.x + way.x * look.lens.ahead, look.at.y + way.y * look.lens.ahead, 0f) - eye).unit()
    private val right = Aloft(way.y, -way.x, 0f)
    private val upward = right cross forward
    private val focal = size.height / 2 / tan(look.lens.fov / 2 * PI.toFloat() / 180)

    /** How much of the court a camera sees across, in radians. */
    val across = 2 * atan(size.width / 2 / focal)

    fun depth(at: Aloft) = (at - eye) dot forward

    /** How large a meter is drawn there. */
    fun scale(at: Aloft) = focal / depth(at)

    fun see(at: Aloft) = (at - eye).let { Offset(size.width / 2 + focal * (it dot right) / depth(at), size.height / 2 - focal * (it dot upward) / depth(at)) }

    /** Of a flat shape, what is in front of the camera, as it is seen. */
    fun outline(points: List<Aloft>): Path? {
        val kept = points.indices.flatMap { index ->
            val (one, next) = points[index] to points[(index + 1) % points.size]
            val (near, nextNear) = depth(one) - NEAR to depth(next) - NEAR

            listOfNotNull(one.takeIf { near >= 0 }, if (near >= 0 != nextNear >= 0) one + (next - one) * (near / (near - nextNear)) else null)
        }
        if (kept.size < 3) return null

        return Path().apply {
            kept.map(::see).forEachIndexed { index, at -> if (index == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y) }
            close()
        }
    }

    /** Whether what faces [out] there is seen from its front. */
    fun faces(at: Aloft, out: Aloft) = (eye - at) dot out > 0

    /** Whether [at] is in the picture, clear of its edges. */
    fun shows(at: Aloft) = depth(at) > NEAR && see(at).let { (x, y) -> x in size.width * EDGE..size.width * (1 - EDGE) && y in size.height * EDGE..size.height * (1 - EDGE) }
}

private fun Aloft.unit() = this * (1 / sqrt(this dot this))

private fun flat(x: Float, y: Float) = Aloft(x, y, 0f)

/** Where on the picture a shooter is seen as its player aims, which is where it always is: under the middle, a share of the way down. */
internal val ShooterDown: Float = CourtCamera(Sight(Offset.Zero, 0f, Aiming), Size(1f, 1f)).see(Aloft(0f, 0f, Ring.SHOOTER.toFloat())).y

/**
 * The court as the seat here whose shot it is sees it, from behind its shooter along its aim, or as anyone else sees it: along a shot that is
 * rolling, or behind whoever shoots next. Dragging the court turns the aim about the shooter, dragging the shooter along the line on a shot
 * from there slides it around the ring, and a finger that leaves the shooter going up flicks it, as fast as the finger went that way.
 */
@Composable
private fun Court(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val ring = pile.pieces.firstOrNull() as? Ring ?: return
    val here = ui.seats.filter { it.here }.map { it.seat }
    val (seat, shoot) = here.firstNotNullOfOrNull { seat -> touches.offers[seat]?.run { shoot?.takeIf(::isLive) }?.let { seat to it } }
        ?: ((ring.shooting?.takeIf { it in here } ?: here.firstOrNull()) to null)

    var aim by remember(seat, shoot, ring.marbles.firstOrNull { it.seat == seat }) { mutableStateOf(shoot?.let { ring.aim(checkNotNull(seat), it) }) }
    var isFollowing by remember { mutableStateOf(false) }
    var drawn by remember { mutableStateOf(Size.Zero) }
    val isRolling = ring.marbles.any { it.isRolling }
    val pulled = remember(ring.marbles.any { it.shot != null }) { Pulled() }
    val look = aim?.let { Sight(it.at, it.toward, if (ring.shooting == null) Lagging else Aiming) } ?: ring.look(seat, drawn, pulled)
    // It swings around to where it looks next, but keeps up with a finger, and soon with what rolls
    val seen = gliding(look, millis = if (isFollowing) 0 else if (isRolling) FOLLOW else SWING, easing = EaseOutCubic, between = ::between)
    val aimed by rememberUpdatedState(aim)
    val now = gliding(ring, between = ::between)

    val onShoot by rememberUpdatedState { fast: Float ->
        val made = shoot?.let { offered ->
            aim?.let { offered.copy(toward = Move.Shoot.toward(it.toward.toDouble()), fast = fast.roundToInt().coerceAtMost(Flick.FASTEST), from = it.from?.roundToInt()?.mod(Move.Shoot.ALONG)) }?.takeIf(offered::covers)
        }

        made?.let { touches.onMove(checkNotNull(seat), it) }
    }
    val onTurn by rememberUpdatedState { by: Float -> aim = aim?.run { copy(toward = toward + by) } }
    val onSlide by rememberUpdatedState { aside: Float ->
        aim = aim?.let { was ->
            if (was.from == null) return@let was
            // Right along the line is counterclockwise where its player stands
            val from = (was.from - aside / (2 * PI.toFloat() * (RING + Ring.SHOOTER.toFloat())) * Move.Shoot.ALONG).mod(Move.Shoot.ALONG.toFloat())

            ShotAim(spot(from), toward(spot(from), Offset.Zero), from)
        }
    }
    val sheet = marbles.read(LocalResources.current)

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .onSizeChanged { drawn = it.toSize() }
            .semantics { contentDescription = pile.label.shown() }
            .systemGestureExclusion()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val at = aimed?.at ?: return@awaitEachGesture
                    val camera = CourtCamera(seen(), size.run { Size(width.toFloat(), height.toFloat()) })
                    val onShooter = (down.position - camera.see(Aloft(at.x, at.y, Ring.SHOOTER.toFloat()))).getDistance() < REACH * size.width
                    val trail = mutableListOf(down.uptimeMillis to down.position)
                    // Which way a finger on the shooter went, once it clearly went somewhere: sideways slides it, and only up flicks it
                    var going: Offset? = null

                    isFollowing = true
                    val isLifted = drag(down.id) { change ->
                        change.consume()
                        val moved = change.position - trail.last().second
                        trail += change.uptimeMillis to change.position

                        if (onShooter) {
                            going = going ?: (change.position - down.position).takeIf { it.getDistance() > SLOP * size.width }
                            if (going?.let { abs(it.x) > abs(it.y) } == true) onSlide(moved.x / camera.scale(Aloft(at.x, at.y, 0f)))
                        } else {
                            // Over the last moment rather than one step, which may come all at once
                            val from = trail.first { (time) -> change.uptimeMillis - time < LAST }.second
                            val fast = abs(change.position.x - from.x) / size.width * 1000 / LAST
                            onTurn(-moved.x / size.width * camera.across * (FINELY + FASTER * fast))
                        }
                    }
                    isFollowing = false
                    if (!isLifted || going?.let { -it.y >= abs(it.x) } != true) return@awaitEachGesture

                    currentEvent.changes.firstOrNull { it.id == down.id }?.let { trail += it.uptimeMillis to it.position }
                    val (until, end) = trail.last()
                    val (from, start) = trail.first { (time) -> until - time < LAST }
                    val fast = (start.y - end.y) / size.width * 1000 * 1000 / maxOf(until - from, 12)
                    if (fast >= Flick.SLOWEST) onShoot(fast)
                }
            }
            .graphicsLayer { clip = true }
            .drawBehind { CourtDrawing(this, CourtCamera(seen(), size), sheet, now(), aim?.let { checkNotNull(seat) to it }).draw() },
    )
}

/** The ring's line, as many points around it as make it look round. */
private val Rim = List(180) { way(it * 2 * PI.toFloat() / 180).let { (x, y) -> flat(x * RING, y * RING) } }

/** A marble where its middle is, how large it is, and which picture it has. */
private class LyingMarble(val at: Aloft, val radius: Float, val look: Int)

/** The court, with the shooter of a seat here that is [aimed] where that seat has it. */
private class CourtDrawing(private val scope: DrawScope, private val camera: CourtCamera, private val sheet: ImageBitmap, private val ring: Ring, private val aimed: Pair<Seat, ShotAim>?) {
    fun draw() {
        scope.drawRect(Sand)
        fill(listOf(flat(-COURT, -COURT), flat(COURT, -COURT), flat(COURT, COURT), flat(-COURT, COURT)), Paint)
        fill(Rim, Cream)
        for (y in listOf(-RING, RING)) fill(listOf(flat(-COURT, y - LINE / 2), flat(COURT, y - LINE / 2), flat(COURT, y + LINE / 2), flat(-COURT, y + LINE / 2)), Cream)

        val (before, after) = sides.partition { out -> !camera.faces(out * COURT, out) }
        before.forEach(::border)
        lying().sortedByDescending { camera.depth(it.at) }.forEach(::marble)
        after.forEach(::border)
    }

    /** Each one as it lies, with the shooter that is aimed where its seat has put it. */
    private fun lying(): List<LyingMarble> {
        val placed = ring.marbles.filterNot { aimed != null && it.seat == aimed.first }.map { lying(it.at.offset(), it.seat, it.number) }

        return placed + listOfNotNull(aimed?.let { (seat, aim) -> lying(aim.at, seat) })
    }

    private fun lying(at: Offset, seat: Seat?, number: Int = 0): LyingMarble {
        val radius = (if (seat == null) Ring.TARGET else Ring.SHOOTER).toFloat()

        return LyingMarble(Aloft(at.x, at.y, radius), radius, seat?.let { TURNS + it.index % SHOOTERS } ?: (number % TURNS))
    }

    private fun fill(points: List<Aloft>, ink: Color) = camera.outline(points)?.let { scope.drawPath(it, ink) }

    /** Along each side of the court: which way is out of it, and which way along it. */
    private val sides = listOf(Aloft(0f, 1f, 0f), Aloft(1f, 0f, 0f), Aloft(0f, -1f, 0f), Aloft(-1f, 0f, 0f))

    /** A length of the border along the side of the court that is [out] that way: its top, and the face that is seen of its sides. */
    private fun border(out: Aloft) {
        val along = Aloft(-out.y, out.x, 0f) * (COURT + WIDE)
        fun corner(far: Float, end: Float, up: Float) = out * far + along * end + Aloft(0f, 0f, up)
        fun face(far: Float, up: Float, otherFar: Float, otherUp: Float) = listOf(corner(far, -1f, up), corner(far, 1f, up), corner(otherFar, 1f, otherUp), corner(otherFar, -1f, otherUp))

        val (inner, outer) = COURT to COURT + WIDE
        if (camera.faces(out * outer, out)) fill(face(outer, 0f, outer, BORDER), Wood[2]) else fill(face(inner, 0f, inner, BORDER), Wood[1])
        fill(face(inner, BORDER, outer, BORDER), Wood[0])
    }

    private fun marble(marble: LyingMarble) {
        val (at, radius) = marble.at to marble.radius
        val scale = camera.scale(at)
        val size = radius * 2 * scale * (with(scope) { LEAST.toPx() } / (scale * Ring.TARGET.toFloat() * 2)).coerceIn(1f, MOST)
        // Lit from the left as the pictures are, and as flat as the court is seen from where the camera is
        val shadow = camera.see(at.copy(z = 0f)) + Offset(size * 0.3f, 0f)
        val squash = (camera.eye.z / sqrt((at - camera.eye) dot (at - camera.eye))).coerceIn(0.1f, 1f)

        scope.scale(1f, squash, shadow) { drawCircle(Brush.radialGradient(listOf(Shade, Color.Transparent), shadow, size * 0.62f), size * 0.62f, shadow) }
        scope.put(marbles, sheet, Rect(camera.see(at), size / 2), column = marble.look)
    }
}
