package com.sqftware.gamenight.ui.table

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Hoops
import com.sqftware.gamenight.table.Hoops.BallState
import com.sqftware.gamenight.table.Hoops.Companion.BALL
import com.sqftware.gamenight.table.Hoops.Companion.BLADE
import com.sqftware.gamenight.table.Hoops.Companion.BLADE_REST
import com.sqftware.gamenight.table.Hoops.Companion.CAGE_FROM
import com.sqftware.gamenight.table.Hoops.Companion.CUP_IN
import com.sqftware.gamenight.table.Hoops.Companion.END_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.HALF_LONG
import com.sqftware.gamenight.table.Hoops.Companion.HALF_WIDE
import com.sqftware.gamenight.table.Hoops.Companion.HINGE
import com.sqftware.gamenight.table.Hoops.Companion.NET_DOWN
import com.sqftware.gamenight.table.Hoops.Companion.NET_FOOT
import com.sqftware.gamenight.table.Hoops.Companion.PEDESTAL_END
import com.sqftware.gamenight.table.Hoops.Companion.PEDESTAL_HALF
import com.sqftware.gamenight.table.Hoops.Companion.PIVOT_HIGH
import com.sqftware.gamenight.table.Hoops.Companion.PRESSED
import com.sqftware.gamenight.table.Hoops.Companion.RIM
import com.sqftware.gamenight.table.Hoops.Companion.RIM_TUBE
import com.sqftware.gamenight.table.Hoops.Companion.RIM_Y
import com.sqftware.gamenight.table.Hoops.Companion.RIM_Z
import com.sqftware.gamenight.table.Hoops.Companion.SPIN
import com.sqftware.gamenight.table.Hoops.Companion.SWIVEL
import com.sqftware.gamenight.table.Hoops.Companion.TURNED
import com.sqftware.gamenight.table.Hoops.Companion.WALL
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.put
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

// All as in the page's hoops.js, in millimeters across from the middle, toward the far end and up from the table, as seen from the near end

/** The view the pictures are cropped from, as tools/hothoops.html draws them, in its pixels, and the camera it is seen with. */
private val Viewed = Size(720f, 1280f)
internal val HoopsCamera = CourtCamera(Aloft(0f, -800f, 430f), Aloft(0f, -40f, 70f), 42f, Viewed)

/** What the board shows of it. */
private val Picture = Rect(50f, 78f, 670f, 1194f)

/** Where each picture lies in it: beyond the middle, the near half up to its cage's roof and front, and those. */
private val FarRect = Rect(166f, 88f, 651f, 728f)
private val NearRect = Rect(145f, 93f, 671f, 1181f)
private val FrontRect = Rect(138f, 206f, 583f, 727f)

/** The pictures of hoopsparts.webp, each at the middle of a part so large of the view: a ball as wide as one, the near blade at each press, and the near rim's front with its net. */
private val Cell = Size(140f, 197f)
private const val PRESSES = 6
private const val RIM_CELL = PRESSES + 1
private val BladeMiddle = Offset(360.5f, 1030.5f)
private val RimMiddle = Offset(360f, 507.5f)

/** How far a finger draws a lever down all the way, and how little of that lets it go without a shot. */
private val FullPress = 110.dp
private const val BARELY = 0.08f

/** Just over the farthest a ball flies in a tick, at a full pull: one that went farther was fetched, and is put in place at once rather than glide through the toy. */
private const val JUMP = 180f

/** How slowly a ball may spin, in radians a second, to be turned between views the shortest way. */
private const val SPINNING = 0.5f

/** How near the cup of the near lever, at rest, a ball a hand puts on it starts to go into the cup as held instead, and goes there wholly. */
private const val PUTS_FROM = 100f
private const val PUTS_IN = 50f

/** How dark a shadow is right under a ball, as the picture's are, and on the dark felt, where it needs more ink to show as plainly, and how high over its floor one fades to the least. */
private val Shade = Color(0x66201810)
private val FeltShade = Shade.copy(alpha = 0.8f)
private const val FADES = 300f

/** Where the sun of tools/hothoops.html is, so far across and along for each millimeter up: a shadow falls the other way. */
private const val SUN_X = -260f / 900
private const val SUN_Y = -320f / 900

/** How a ball shows through the milky plastic of a funnel: a blur of its orange. */
private val Blur = Color(0x99D66E2C)

/**
 * A ball's seams: three great circles about its axes, as dark and as wide, for its radius, as the lines on the ball of tools/hothoops.html look,
 * and turned as it draws that ball, each drawn in so many steps; and where its axes point in the toy as it was molded, before its host turns it.
 */
private val Seam = Color(0xFF3A2416)
private const val SEAM_WIDE = 0.045f
private const val SEAM_STEPS = 48
private val Rest = Orientation(Aloft(0.516f, 0.585f, -0.625f), Aloft(-0.160f, 0.783f, 0.601f))

/** Each step around a seam, as the cosine and the sine of its angle. */
private val SeamCos = FloatArray(SEAM_STEPS + 1) { cos(2 * PI.toFloat() * it / SEAM_STEPS) }
private val SeamSin = FloatArray(SEAM_STEPS + 1) { sin(2 * PI.toFloat() * it / SEAM_STEPS) }

private val boards = listOf(R.drawable.hoopsfar, R.drawable.hoopsnear, R.drawable.hoopsfront).map(::PictureSheet)
private val parts = PictureSheet(R.drawable.hoopsparts, columns = PRESSES + 2)

internal val HoopsBoard = Whole(Picture.height / Picture.width) { pile, ui, touches, modifier -> Pulling(pile, ui, touches, modifier) }

private val Pivot = Aloft(0f, -HINGE.toFloat(), PIVOT_HIGH.toFloat())

/** Where a finger grabs the near lever: the pedestal, its lever and a ball in its cup, with room around for a finger. */
private val Grabs: Rect = listOf(-1f, 1f).flatMap { side ->
    listOf(-(PEDESTAL_END + PEDESTAL_HALF), -HALF_LONG).flatMap { along -> listOf(0f, 140f).map { up -> HoopsCamera.see(Aloft(side * (PEDESTAL_HALF + 15f), along.toFloat(), up)) } }
}.let { corners -> Rect(corners.minOf { it.x }, corners.minOf { it.y }, corners.maxOf { it.x }, corners.maxOf { it.y }) }

/** The near lever drawn down so far, of all the way, and turned so many degrees clockwise as its player sees it; or let go so, while the [ball] it flung still shows in its cup. */
private data class HeldLever(val press: Float, val turn: Float, val ball: Int? = null)

private val PivotSeen = HoopsCamera.see(Pivot)
private val PivotDepth = HoopsCamera.depth(Pivot)

/** Where the ball on the near lever at rest is seen. */
private val CupSeen = HoopsCamera.see(cupAt(0f))
private val Reach = (CupSeen - PivotSeen).getDistance()

/**
 * How far clockwise the near lever turns, in degrees, as its cup follows a finger that has gone [by] in pixels of the view since it came down,
 * so that one drawn straight down turns it not at all, wherever it came down.
 */
private fun turnFor(by: Offset) = atan2(-by.x, Reach + by.y) * 180 / PI.toFloat()

/** Where a finger comes down and where it lets go, in pixels of a board [wide] across, to make [pull], as [Pulling] reads it. */
internal fun Density.pulledFor(pull: Move.Pull, wide: Float): Pair<Offset, Offset> {
    val low = FullPress.toPx() * pull.far / Move.Pull.ALL * Picture.width / wide
    val up = CupSeen + Offset(-tan(pull.turn / 10f * PI.toFloat() / 180) * (Reach + low), low)

    return (CupSeen - Picture.topLeft) / Picture.width * wide to (up - Picture.topLeft) / Picture.width * wide
}

/** How a lever pressed so far is drawn: its picture, and where the middle of a ball in its cup is, turned so many degrees clockwise as its player sees it. */
private fun pictureOf(press: Float) = (press * (PRESSES - 1)).roundToInt()

private fun cupAt(press: Float, turn: Float = 0f): Aloft {
    val angle = (BLADE_REST + (PRESSED - BLADE_REST) * pictureOf(press) / (PRESSES - 1f)) * PI.toFloat() / 180
    val reach = (BLADE - CUP_IN).toFloat()
    val out = reach * cos(angle)
    val swivel = turn * PI.toFloat() / 180

    return Aloft(-out * sin(swivel), -HINGE - out * cos(swivel), PIVOT_HIGH + reach * sin(angle) + BALL)
}

/**
 * Where a ball that a hand is putting on the near lever is drawn while that lever is [held] down: on its way into the held cup, the nearer it
 * comes, rather than onto the blade where the host has it rest.
 */
private fun Aloft.puttingOn(held: HeldLever?): Aloft {
    if (held == null || held.ball != null) return this

    val off = this - cupAt(0f)
    val near = ((PUTS_FROM - sqrt(off dot off)) / (PUTS_FROM - PUTS_IN)).coerceIn(0f, 1f)
    return this + (cupAt(held.press, held.turn) - cupAt(0f)) * near
}

private fun between(from: Hoops, to: Hoops, by: Float): Hoops {
    if (from.balls.size != to.balls.size) return to

    return to.copy(balls = from.balls.zip(to.balls) { was, now ->
        // One a hand takes up for a lever goes on into its hand, and on down into its cup
        val isAlike = was.state == now.state || was.state == BallState.FREE && now.state == BallState.LOADING || was.state == BallState.LOADING && now.state == BallState.CUP
        val isGlide = isAlike && hypot(hypot((was.x - now.x).toFloat(), (was.y - now.y).toFloat()), (was.z - now.z).toFloat()) < JUMP
        if (isGlide) now.copy(x = lerp(was.x, now.x, by), y = lerp(was.y, now.y, by), z = lerp(was.z, now.z, by), turned = spunBetween(was.turned, now.turned, was.spin, by)) else now
    })
}

/**
 * So far [by] from one way a ball is turned, [from], to the next, [to]: spinning on as its host says it spun at the first, [spin], for a tick, and
 * turned besides at an even pace by whatever more it takes to land on the next. So the turns of a ball that spins fast show as they are, where the
 * shortest way from one to the next may be backward.
 */
internal fun spunBetween(from: List<Int>, to: List<Int>, spin: List<Int>, by: Float): List<Int> {
    val start = turnOf(from)
    val end = turnOf(to)
    val fast = if (spin.size == 3) sqrt(spin.sumOf { it.toDouble() * it }).toFloat() / SPIN else 0f
    if (start == null || end == null || !(fast >= SPINNING)) return turnBetween(from, to, by)

    val axis = spin.map { it / (fast * SPIN) }.let { (x, y, z) -> Aloft(x, y, z) }
    val needed = end * start.inverse
    // How far it turns about its spin from the one to the other, by as many more whole turns as its spin comes nearest
    val about = 2 * atan2(needed.i * axis.x + needed.j * axis.y + needed.k * axis.z, needed.w)
    val turns = ((fast * GLIDE_MILLIS / 1000 - about) / (2 * PI.toFloat())).roundToInt()
    val aside = needed * Turn.about(axis, about).inverse

    val now = aside.part(by) * Turn.about(axis, (about + turns * 2 * PI.toFloat()) * by) * start
    return listOf(now.w, now.i, now.j, now.k).map { (it * TURNED).roundToInt() }
}

/** As its host [told] it, or none if that makes no sense. */
private fun turnOf(told: List<Int>): Turn? {
    if (told.size != 4) return null

    val (w, x, y, z) = told.map { it.toFloat() }
    val long = sqrt(w * w + x * x + y * y + z * z)
    return if (long > 0f) Turn(x / long, y / long, z / long, w / long) else null
}

/** So far [by] the shortest way from one way a ball is [from] to the next, [to], as its host turns it, at an even pace. */
internal fun turnBetween(from: List<Int>, to: List<Int>, by: Float): List<Int> {
    val cos = from.zip(to) { one, other -> one.toFloat() * other }.sum() / (TURNED * TURNED)
    // A quaternion and its opposite turn alike, so the shorter way is to whichever is nearer
    val toward = if (cos < 0) -1f else 1f
    val angle = acos(abs(cos).coerceAtMost(1f))
    val (part, rest) = if (angle < 0.001f) (1 - by) to by else sin((1 - by) * angle) / sin(angle) to sin(by * angle) / sin(angle)

    return from.zip(to) { one, other -> (one * part + other * rest * toward).roundToInt() }
}

/**
 * The toy as the newest snapshot has it, seen from the end of the seat played here, or a watcher from the first's. While that seat may pull,
 * a finger on its pedestal grabs the lever: dragged down it presses it, as far as [FullPress] takes it all the way, and aside it turns it about its
 * pivot. Let go, it shoots and is heard to snap up at once, unless it was barely pressed. The lever shows as let go until its host shows the ball fly, so the two start together.
 */
@Composable
private fun Pulling(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val hoops = pile.pieces.firstOrNull() as? Hoops ?: return
    val end = ui.here?.index ?: 0
    val (seat, pull) = touches.live { it.pull } ?: (null to null)
    var held by rememberHeld<HeldLever> { it.ball != null }
    var hasPulled by remember { mutableStateOf(false) }
    val shown = held?.takeIf { it.ball == null || hoops.balls.getOrNull(it.ball)?.state == BallState.CUP }
    val canGrab by rememberUpdatedState(pull != null && shown == null)
    val heard = LocalHeard.current
    val onPull by rememberUpdatedState { lever: HeldLever ->
        val made = pull?.copy(turn = (lever.turn * 10).roundToInt(), far = (lever.press * Move.Pull.ALL).roundToInt().coerceAtLeast(1))?.takeIf(pull::covers)

        held = made?.let { lever.copy(ball = hoops.balls.indexOfFirst { it.isOnNearLever(end) }) }
        made?.let {
            hasPulled = true
            touches.onMove(checkNotNull(seat), it)
            heard(Cue.LEVER_SNAPPED)
        }
    }
    val now = gliding(hoops, between = ::between)
    val pictures = boards.map { it.read(LocalResources.current) }
    val sheet = parts.read(LocalResources.current)

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = pile.label.shown() }
            .systemGestureExclusion()
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun seen(at: Offset) = Picture.topLeft + at / size.width.toFloat() * Picture.width

                    val down = awaitFirstDown()
                    if (!canGrab || !Grabs.contains(seen(down.position))) return@awaitEachGesture

                    down.consume()
                    held = HeldLever(0f, 0f)
                    val isLifted = drag(down.id) { change ->
                        change.consume()
                        val press = ((change.position.y - down.position.y) / FullPress.toPx()).coerceIn(0f, 1f)
                        held = HeldLever(press, turnFor(seen(change.position) - seen(down.position)).coerceIn(-SWIVEL.toFloat(), SWIVEL.toFloat()))
                    }
                    val lever = held
                    if (!isLifted || lever == null || lever.press < BARELY) {
                        held = null
                        return@awaitEachGesture
                    }

                    onPull(lever)
                }
            }
            .drawBehind {
                inPicture(Picture) { toy(now(), end, shown, isHinted = pull != null && !hasPulled, pictures, sheet) }
            },
    )
}

/** Turned to be seen from the near end of [end]. */
private fun Aloft.seenFrom(end: Int) = Hoops.ahead(end).toFloat().let { ahead -> Aloft(ahead * x, ahead * y, z) }

private fun Hoops.Ball.seenFrom(end: Int) = Aloft(x.toFloat(), y.toFloat(), z.toFloat()).seenFrom(end)

/** Which way it is turned, seen from the near end of [end]: as it was molded, turned as its host says, or as molded if that makes no sense. */
internal fun Hoops.Ball.orientation(end: Int): Orientation {
    val told = turned.takeIf { it.size == 4 && it.any { part -> part != 0 } } ?: listOf(TURNED, 0, 0, 0)
    val long = sqrt(told.sumOf { it * it }.toFloat())
    val (w, i, j, k) = told.map { it / long }
    val axis = Aloft(i, j, k)
    fun Aloft.turned() = (axis cross this).let { twice -> this + twice * (2 * w) + (axis cross twice) * 2f }.seenFrom(end)

    return Orientation(Rest.x.turned(), Rest.y.turned())
}

private fun Hoops.Ball.isOnNearLever(end: Int) = state == BallState.CUP && seenFrom(end).y < 0

/**
 * The toy, seen from [end], with its balls, turned as its host says, its near lever as [held] if it is, and on it the ring and arrows that show
 * how to pull it if it [isHinted]: the shadows on the table under all, the far half and its balls, then the near half, and its balls and lever from
 * the far to the near, each through the funnel's front while it drops into it, and under the cage's roof and front while it is inside.
 */
private fun DrawScope.toy(hoops: Hoops, end: Int, held: HeldLever?, isHinted: Boolean, pictures: List<ImageBitmap>, sheet: ImageBitmap) {
    val turned = hoops.balls.map { SeenBall(it.seenFrom(end).let { at -> if (it.state == BallState.LOADING) at.puttingOn(held) else at }, it.orientation(end)) }

    fun ball(drawn: SeenBall, at: Aloft = drawn.at) {
        val radius = BALL * HoopsCamera.scale(at)
        put(parts, sheet, centered(HoopsCamera.see(at), Cell * (2 * radius / Cell.width)))
        seams(at, drawn.orientation, radius)
    }

    fun overRim(drawn: SeenBall) = within(-Viewed.height, drawn.at.funnel.lip) { ball(drawn) }

    val (onLever, rest) = hoops.balls.zip(turned).partition { (each) -> each.isOnNearLever(end) }
    val lever = onLever.firstOrNull()?.second
    // A basket shows only while it sinks down its funnel
    val seen = rest.mapNotNull { (each, drawn) -> drawn.takeIf { each.state != BallState.CHUTE || it.at.isInFunnel } }.sortedByDescending { HoopsCamera.depth(it.at) }
    val (far, near) = seen.partition { (at) -> at.y > 0 }
    val (sinking, undropped) = near.partition { (at) -> at.isInFunnel }
    val (caged, outside) = undropped.partition { (at) -> abs(at.x) < HALF_WIDE && at.y > -CAGE_FROM && at.z < Hoops.roof(at.y.toDouble()) }
    val (behind, before) = outside.partition { (at) -> HoopsCamera.depth(at) > PivotDepth }
    val (onTable, onCourts) = seen.mapNotNull { shadowOf(it.at) }.partition { it.isOnTable }
    val (onFarCourt, onNearCourt) = onCourts.partition { it.on.y > 0 }
    val press = held?.press ?: 0f

    onTable.forEach { shadow(it) }
    put(boards[0], pictures[0], FarRect)
    onFarCourt.forEach { shadow(it) }
    far.forEach { each ->
        if (each.at.isInFunnel) {
            overRim(each)
            throughFunnel(each.at)
        } else {
            ball(each)
        }
    }
    put(boards[1], pictures[1], NearRect)
    inside { onNearCourt.forEach { shadow(it) } }

    sinking.forEach(::overRim)
    put(parts, sheet, centered(RimMiddle, Cell), column = RIM_CELL)
    sinking.forEach { throughFunnel(it.at) }
    caged.forEach { ball(it) }
    put(boards[2], pictures[2], FrontRect)

    behind.forEach { if (it.at.isInside) inside { ball(it) } else ball(it) }
    rotate(held?.turn ?: 0f, PivotSeen) {
        put(parts, sheet, centered(BladeMiddle, Cell), column = 1 + pictureOf(press))
        // Where the cup is held, and above it as far as the host still has it on its way down into the cup
        if (lever != null) ball(lever, at = cupAt(press) + (lever.at - cupAt(0f)))
        if (isHinted && lever != null && held == null) hint(CupSeen, HoopsCamera.scale(cupAt(0f)) * BALL)
    }
    before.forEach { ball(it) }
}

/** A ball as seen from the end it is drawn for, and which way it is turned. */
private data class SeenBall(val at: Aloft, val orientation: Orientation)

/** The seams of a ball [at] there, turned so, over its picture of so large a [radius] as drawn: each a band around one of its axes, where it is seen. */
private fun DrawScope.seams(at: Aloft, orientation: Orientation, radius: Float) {
    val middle = HoopsCamera.see(at)
    val seen = HoopsCamera.straightOn(at)
    // Each seam filled apart, since where two cross, their bands may wind opposite ways and so leave a hole
    for ((one, other, axis) in orientation.let { listOf(Triple(it.x, it.y, it.z), Triple(it.y, it.z, it.x), Triple(it.z, it.x, it.y)) }) {
        // Each step of it is where its two other axes are seen, mixed by its angle, and its edges are off that toward the axis it goes around
        val (a, aToward) = seen(one)
        val (b, bToward) = seen(other)
        val edge = seen(axis).first * (SEAM_WIDE / 2)
        fun isSeen(step: Int) = SeamCos[step] * aToward + SeamSin[step] * bToward > 0
        fun Path.reach(step: Int, side: Float, isFirst: Boolean = false) {
            val point = middle + (a * SeamCos[step] + b * SeamSin[step] + edge * side) * radius
            if (isFirst) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }

        val path = Path()
        var step = 0
        while (step <= SEAM_STEPS) {
            val first = step
            while (step < SEAM_STEPS && isSeen(step) && isSeen(step + 1)) step++
            if (step > first) {
                path.reach(first, 1f, isFirst = true)
                for (each in first + 1..step) path.reach(each, 1f)
                for (each in step downTo first) path.reach(each, -1f)
                path.close()
            }
            step++
        }
        drawPath(path, Seam)
    }
}

/** Inside the toy and low enough that the near end wall may hide some of it: one clear over its top shows whole. */
private val Aloft.isInside get() = abs(x) < HALF_WIDE && y > -HALF_LONG && z < END_HIGH + BALL

/** Where the near end wall's top hides what is inside the toy behind it, below the back of its top as seen. */
private val Lip = HoopsCamera.see(Aloft(0f, WALL.toFloat() - HALF_LONG, END_HIGH.toFloat())).y

private fun DrawScope.inside(draw: DrawScope.() -> Unit) = within(-Viewed.height, Lip, draw)

/** Draws only what lies between [top] and [bottom] of the view. */
private fun DrawScope.within(top: Float, bottom: Float, draw: DrawScope.() -> Unit) = clipRect(-Viewed.width, top, 2 * Viewed.width, bottom, block = draw)

/** A hoop's funnel so far along, as seen: the front of its rim, below which a ball in it shows only through it, and of its foot, below which it is gone into the elbow. */
private class Funnel(along: Float) {
    val lip = HoopsCamera.see(Aloft(0f, along - RIM, RIM_Z.toFloat())).y
    val foot = HoopsCamera.see(Aloft(0f, along - NET_FOOT, (RIM_Z - NET_DOWN).toFloat())).y
}

private val NearFunnel = Funnel(-RIM_Y.toFloat())
private val FarFunnel = Funnel(RIM_Y.toFloat())

private val Aloft.funnel get() = if (y < 0) NearFunnel else FarFunnel

/** Whether it is down a hoop's funnel, or dropping into it inside the rim. */
private val Aloft.isInFunnel get() = hypot(x, abs(y) - RIM_Y) < RIM - RIM_TUBE && z < RIM_Z + RIM_TUBE + BALL && z > RIM_Z - NET_DOWN - BALL

/** What of a ball [at] in a funnel does not show over the front of its rim, as a blur through the funnel down to its foot. */
private fun DrawScope.throughFunnel(at: Aloft) = within(at.funnel.lip, at.funnel.foot) { shadow(HoopsCamera.see(at), 2.2f * BALL * HoopsCamera.scale(at), 1f, Blur) }

/** The shadow of a ball [at] on a floor so high, which the sun of the pictures casts a little to the right and away: where that of its middle falls, and how high over the floor the ball is. */
private class BallShadow(at: Aloft, floor: Float) {
    val up = at.z - floor - BALL
    val on = Aloft(at.x - SUN_X * (at.z - floor), at.y - SUN_Y * (at.z - floor), floor)
    val isOnTable = floor == 0f
}

/** Its shadow on the court or tray it is over, or else on the table beside the toy, as one off it has, if it falls on either. One down a funnel has none of its own. */
private fun shadowOf(at: Aloft): BallShadow? {
    if (at.isInFunnel && at.z < RIM_Z) return null

    val court = BallShadow(at, Hoops.floor(at.y.toDouble()).toFloat())
    if (abs(court.on.x) <= HALF_WIDE - WALL && abs(court.on.y) <= HALF_LONG - WALL) return court

    return BallShadow(at, 0f).takeIf { it.on.isBesideToy }
}

private val Aloft.isBesideToy get() = (abs(x) > HALF_WIDE || abs(y) > HALF_LONG) && !(abs(x) < PEDESTAL_HALF && abs(y) < PEDESTAL_END + PEDESTAL_HALF)

private fun DrawScope.shadow(cast: BallShadow) {
    val ink = if (cast.isOnTable) FeltShade else Shade
    shadow(HoopsCamera.see(cast.on), 2.2f * BALL * HoopsCamera.scale(cast.on), HoopsCamera.flatness(cast.on), ink.copy(alpha = ink.alpha * (1 - cast.up / FADES).coerceIn(0.3f, 1f)))
}

/** A ring around the ball in a lever's cup, [radius] across as drawn [at] its middle, an arrow down from it and one around the pivot both ways. */
private fun DrawScope.hint(at: Offset, radius: Float) {
    val ink = Color.White
    val thick = Stroke(radius * 0.09f, cap = StrokeCap.Round)
    val tip = at + Offset(0f, radius * 2.6f)
    val head = radius * 0.35f
    val bow = Rect(at - Offset(radius * 2.2f, radius * 1.2f), Size(radius * 4.4f, radius * 3f))

    fun arrowhead(point: Offset, along: Offset) {
        val (one, other) = Offset(along.y, -along.x).let { back -> point + (back - along) * head to point - (back + along) * head }
        drawPath(Path().apply { moveTo(one.x, one.y); lineTo(point.x, point.y); lineTo(other.x, other.y) }, ink, style = thick)
    }

    drawCircle(ink, radius * 1.05f, at, style = thick)
    drawLine(ink, at + Offset(0f, radius * 1.05f), tip, thick.width, StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(radius * 0.25f, radius * 0.2f)))
    arrowhead(tip, Offset(0f, 1f))

    drawArc(ink, 30f, 120f, useCenter = false, topLeft = bow.topLeft, size = bow.size, style = thick)
    for (angle in listOf(30f, 150f)) {
        val radians = angle * PI.toFloat() / 180
        // Each pointing on around its way
        arrowhead(bow.center + Offset(cos(radians) * bow.width / 2, sin(radians) * bow.height / 2), if (angle < 90) Offset(sin(radians), -cos(radians)) else Offset(-sin(radians), cos(radians)))
    }
}
