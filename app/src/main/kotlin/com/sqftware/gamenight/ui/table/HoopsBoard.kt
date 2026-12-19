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
import com.sqftware.gamenight.table.Hoops.Companion.SWIVEL
import com.sqftware.gamenight.table.Hoops.Companion.WALL
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.put
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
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

/** How dark a shadow is right under a ball, as the picture's are, and on the dark felt, where it needs more ink to show as plainly, and how high over its floor one fades to the least. */
private val Shade = Color(0x66201810)
private val FeltShade = Shade.copy(alpha = 0.8f)
private const val FADES = 300f

/** Where the sun of tools/hothoops.html is, so far across and along for each millimeter up: a shadow falls the other way. */
private const val SUN_X = -260f / 900
private const val SUN_Y = -320f / 900

/** How a ball shows through the milky plastic of a funnel: a blur of its orange. */
private val Blur = Color(0x99D66E2C)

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

/** How a lever pressed so far is drawn: its picture, and where the middle of a ball in its cup is when it is not turned. */
private fun pictureOf(press: Float) = (press * (PRESSES - 1)).roundToInt()

private fun cupAt(press: Float): Aloft {
    val angle = (BLADE_REST + (PRESSED - BLADE_REST) * pictureOf(press) / (PRESSES - 1f)) * PI.toFloat() / 180
    val reach = (BLADE - CUP_IN).toFloat()

    return Aloft(0f, -HINGE - reach * cos(angle), PIVOT_HIGH + reach * sin(angle) + BALL)
}

private fun between(from: Hoops, to: Hoops, by: Float): Hoops {
    if (from.balls.size != to.balls.size) return to

    return to.copy(balls = from.balls.zip(to.balls) { was, now ->
        val isGlide = was.state == now.state && hypot(hypot((was.x - now.x).toFloat(), (was.y - now.y).toFloat()), (was.z - now.z).toFloat()) < JUMP
        if (isGlide) now.copy(x = lerp(was.x, now.x, by), y = lerp(was.y, now.y, by), z = lerp(was.z, now.z, by)) else now
    })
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
private fun Hoops.Ball.seenFrom(end: Int) = Hoops.ahead(end).toFloat().let { ahead -> Aloft(ahead * x, ahead * y, z.toFloat()) }

private fun Hoops.Ball.isOnNearLever(end: Int) = state == BallState.CUP && seenFrom(end).y < 0

/**
 * The toy, seen from [end], with its balls, its near lever as [held] if it is, and on it the ring and arrows that show how to pull it if it [isHinted]:
 * the shadows on the table under all, the far half and its balls, then the near half, and its balls and lever from the far to the near, each
 * through the funnel's front while it drops into it, and under the cage's roof and front while it is inside.
 */
private fun DrawScope.toy(hoops: Hoops, end: Int, held: HeldLever?, isHinted: Boolean, pictures: List<ImageBitmap>, sheet: ImageBitmap) {
    fun ball(at: Aloft) = put(parts, sheet, centered(HoopsCamera.see(at), Cell * (2 * BALL * HoopsCamera.scale(at) / Cell.width)))

    val (onLever, rest) = hoops.balls.partition { it.isOnNearLever(end) }
    val loaded = onLever.isNotEmpty()
    // A basket shows only while it sinks down its funnel
    val seen = rest.mapNotNull { each -> each.seenFrom(end).takeIf { each.state != BallState.CHUTE || it.isInFunnel } }.sortedByDescending(HoopsCamera::depth)
    val (far, near) = seen.partition { it.y > 0 }
    val (sinking, undropped) = near.partition { it.isInFunnel }
    val (caged, outside) = undropped.partition { abs(it.x) < HALF_WIDE && it.y > -CAGE_FROM && it.z < Hoops.roof(it.y.toDouble()) }
    val (behind, before) = outside.partition { HoopsCamera.depth(it) > PivotDepth }
    val (onTable, onCourts) = seen.mapNotNull(::shadowOf).partition { it.isOnTable }
    val (onFarCourt, onNearCourt) = onCourts.partition { it.on.y > 0 }
    val press = held?.press ?: 0f

    onTable.forEach { shadow(it) }
    put(boards[0], pictures[0], FarRect)
    onFarCourt.forEach { shadow(it) }
    far.forEach { at ->
        if (at.isInFunnel) {
            overRim(at, ::ball)
            throughFunnel(at)
        } else {
            ball(at)
        }
    }
    put(boards[1], pictures[1], NearRect)
    inside { onNearCourt.forEach { shadow(it) } }

    sinking.forEach { overRim(it, ::ball) }
    put(parts, sheet, centered(RimMiddle, Cell), column = RIM_CELL)
    sinking.forEach { throughFunnel(it) }
    caged.forEach(::ball)
    put(boards[2], pictures[2], FrontRect)

    behind.forEach { if (it.isInside) inside { ball(it) } else ball(it) }
    rotate(held?.turn ?: 0f, PivotSeen) {
        put(parts, sheet, centered(BladeMiddle, Cell), column = 1 + pictureOf(press))
        if (loaded) ball(cupAt(press))
        if (isHinted && loaded && held == null) hint(CupSeen, HoopsCamera.scale(cupAt(0f)) * BALL)
    }
    before.forEach(::ball)
}

private val Aloft.isInside get() = abs(x) < HALF_WIDE && y > -HALF_LONG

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

/** As much of a ball [at] in a funnel as shows over the front of its rim, drawn by [ball]. */
private fun DrawScope.overRim(at: Aloft, ball: (Aloft) -> Unit) = within(-Viewed.height, at.funnel.lip) { ball(at) }

/** The rest of it, as a blur through the funnel down to its foot. */
private fun DrawScope.throughFunnel(at: Aloft) = within(at.funnel.lip, at.funnel.foot) { shadow(HoopsCamera.see(at), 2.2f * BALL * HoopsCamera.scale(at), 1f, Blur) }

/** The shadow of a ball [at] on a floor so high, which the sun of the pictures casts a little to the right and away: where that of its middle falls, and how high over the floor the ball is. */
private class Shadow(at: Aloft, floor: Float) {
    val up = at.z - floor - BALL
    val on = Aloft(at.x - SUN_X * (at.z - floor), at.y - SUN_Y * (at.z - floor), floor)
    val isOnTable = floor == 0f
}

/** Its shadow on the court or tray it is over, or else on the table beside the toy, as one off it has, if it falls on either. One down a funnel has none of its own. */
private fun shadowOf(at: Aloft): Shadow? {
    if (at.isInFunnel && at.z < RIM_Z) return null

    val court = Shadow(at, Hoops.floor(at.y.toDouble()).toFloat())
    val table = Shadow(at, 0f)

    return when {
        abs(court.on.x) <= HALF_WIDE - WALL && abs(court.on.y) <= HALF_LONG - WALL -> court
        table.on.isBesideToy -> table
        else -> null
    }
}

private val Aloft.isBesideToy get() = (abs(x) > HALF_WIDE || abs(y) > HALF_LONG) && !(abs(x) < PEDESTAL_HALF && abs(y) < PEDESTAL_END + PEDESTAL_HALF)

private fun DrawScope.shadow(cast: Shadow) {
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
