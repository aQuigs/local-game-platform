package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Stick
import com.sqftware.gamenight.table.Tube
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.put
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// All as in the page's tube.js, in a marble's radii

/** How far down everything is seen from, as in tools/kerplunk.html. */
private const val PITCH = 35 * PI / 180
private val Sin = sin(PITCH).toFloat()
private val Cos = cos(PITCH).toFloat()

/** What is in the picture, from the middle of the tube and up from where its holes start, and where each part of it goes. */
private val Picture = Rect(-12.3f, -22.7f, 12.3f, 16.9f)
private val LogoAt = Rect(-5f, -22.6f, 5f, -19.03f)
private val BaseAt = Rect(-12.3f, 1.9f, 12.3f, 16.9f)
private val TubeAt = Rect(-6.4f, -18.9f, 6.4f, 13.4f)

/** How many lengths a stick is drawn in where it is among the marbles, and how long its tips are. */
private const val LENGTHS = 8
private const val TIP = 2f

private val Reach = 28.dp

/** How far the tube is turned before anyone has, for no stick to point straight at its player. */
internal const val TURNED = 0.35f

/** What goes with a [dye], or with yellow where a host has one that there is nothing for. */
private fun <T> Map<Dye, T>.of(dye: Dye): T = this[dye] ?: getValue(Dye.YELLOW)

/** Where a touch is in the picture, drawn so many pixels [wide], and how far one that has moved [by] has turned the tube. */
internal fun inPicture(at: Offset, wide: Int) = at / (wide / Picture.width) + Picture.topLeft
internal fun turn(by: Float, wide: Int) = by / (wide / Picture.width) / Stick.RADIUS.toFloat()

private val logo = PictureSheet(R.drawable.kerplunk)
private val bases = PictureSheet(R.drawable.tubebase, columns = 2, rows = 2)
private val balls = PictureSheet(R.drawable.catseyes, columns = 5, rows = 4)
private val tubes = mapOf(Dye.YELLOW to R.drawable.tubeyellow, Dye.BLUE to R.drawable.tubeblue, Dye.PURPLE to R.drawable.tubepurple).mapValues { PictureSheet(it.value, columns = 2) }

/** A stick's edge, its side and its shine. */
private val Inks = mapOf(
    Dye.RED to listOf(Color(0xFF8F1218), Color(0xFFE8262B), Color(0xFFFF8F86)),
    Dye.YELLOW to listOf(Color(0xFFA87C00), Color(0xFFF7D017), Color(0xFFFFF2A0)),
)

private val HoleInk = Color(0x80262C3C)
private val HoleEdge = Color(0x80FFFFFF)

internal val TubeBoard = Whole(Picture.height / Picture.width) { pile, ui, touches, modifier ->
    Standing(pile, ui.newest, ui.seats.firstOrNull { it.here }?.seat, touches.piles[pile.id] as? Touch.Pieces, modifier)
}

/** To the right of the middle of the tube, away from whoever looks at it, and up. */
internal data class Aloft(val x: Float, val y: Float, val z: Float) {
    /** Counterclockwise as seen from above. */
    fun turned(angle: Float) = (cos(angle) to sin(angle)).let { (cos, sin) -> Aloft(x * cos - y * sin, x * sin + y * cos, z) }

    /** Where it is seen, down from where the holes start. */
    val seen get() = Offset(x, -z * Cos - y * Sin)

    val nearness get() = z * Sin - y * Cos
}

private fun between(from: Aloft, to: Aloft, by: Float) = Aloft(lerp(from.x, to.x, by), lerp(from.y, to.y, by), lerp(from.z, to.z, by))

private fun Stick.Hole.aloft() = Aloft(x.toFloat(), y.toFloat(), z.toFloat())

/** A part of the stick of that [place] among them as it is seen, straight from one end to the other, where it is so [thick], about its [middle]. */
private class Part(val place: Int, val dye: Dye, val ends: Pair<Offset, Offset>, val thick: Pair<Float, Float>, val middle: Aloft) {
    val isOutside = hypot(middle.x, middle.y) > Stick.RADIUS

    /** How far it is seen from [point]. */
    fun apart(point: Offset): Float {
        val along = ends.second - ends.first
        val by = ((point - ends.first).run { x * along.x + y * along.y } / along.getDistanceSquared()).coerceIn(0f, 1f)

        return (point - lerp(ends.first, ends.second, by)).getDistance()
    }
}

/** A stick once the tube has been [turned] so far, in parts short enough to be in front of a marble or behind it, which thin toward its tips. */
private fun Stick.parts(place: Int, turned: Float): List<Part> {
    val (start, end) = listOf(from, to).map { it.aloft().turned(turned) }
    val across = hypot(hypot(end.x - start.x, end.y - start.y), end.z - start.z)
    val first = across / 2 - Stick.HALF.toFloat() + out / 100f
    val last = first + 2 * Stick.HALF.toFloat()
    val bends = (0..LENGTHS).map { across * it / LENGTHS } + listOf(first, first + TIP, last - TIP, last)

    fun at(far: Float) = between(start, end, far / across)
    fun thick(far: Float) = Stick.THICK.toFloat() * minOf(1f, 0.35f + minOf(far - first, last - far) / TIP)

    return bends.filter { it in first..last }.distinct().sorted().zipWithNext { from, to -> Part(place, dye, at(from).seen to at(to).seen, thick(from) to thick(to), at((from + to) / 2)) }
}

/**
 * A tube in its base with the tray of [seat] in front, as the [newest] snapshot has it. Dragged, it is turned for that player alone, along with
 * all that is in it, and a tap touches the stick nearest to it.
 */
@Composable
private fun Standing(table: PileView, newest: State<Snapshot?>?, seat: Seat?, touch: Touch.Pieces?, modifier: Modifier) {
    val pile = table.latest(newest)
    val tube = pile.pieces.firstOrNull() as? Tube ?: return
    val sticks = pile.pieces.filterIsInstance<Stick>()
    val front = maxOf(tube.sides.indexOf(seat), 0)
    val facing = (front * PI / 2).toFloat()
    var turned by remember { mutableFloatStateOf(TURNED) }
    val parts by remember(sticks, facing) { derivedStateOf { sticks.flatMapIndexed { place, stick -> stick.parts(place, facing + turned) }.sortedBy { it.middle.nearness } } }
    val marbles = gliding(tube.marbles.map { (x, y, z) -> Aloft(x / 100f, y / 100f, z / 100f) })

    val onTap by rememberUpdatedState { at: Offset, reach: Float ->
        val (far, nearest) = parts.filter { it.isOutside }.map { it.apart(at) to it.place }.minByOrNull { it.first } ?: return@rememberUpdatedState

        if (far < reach) touch?.onTouch(nearest + 1)
    }

    val resources = LocalResources.current
    val pictures = listOf(logo, bases, balls, tubes.of(tube.dye)).associateWith { it.read(resources) }

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = pile.label.shown() }
            .systemGestureExclusion()
            .pointerInput(Unit) { detectTapGestures { onTap(inPicture(it, size.width), Reach.toPx() / size.width * Picture.width) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, by ->
                    change.consume()
                    turned += turn(by, size.width)
                }
            }
            .graphicsLayer {}
            .drawBehind {
                withTransform({
                    scale(size.width / Picture.width, size.width / Picture.width, Offset.Zero)
                    translate(-Picture.left, -Picture.top)
                }) {
                    Drawing(this, pictures).draw(tube.dye, front, turned, marbles(), parts) { touch?.offer?.isPicked(pile.id, it + 1) == true }
                }
            },
    )
}

/** Where [marbles] are on their way there, from wherever they were. One that goes back up is there at once. */
@Composable
private fun gliding(marbles: List<Aloft>): () -> List<Aloft> {
    val way = remember { Animatable(1f) }
    val trip = remember { arrayOf(marbles, marbles) }

    fun now() = trip[0].zip(trip[1]) { from, to -> if (to.z > from.z + 10) to else between(from, to, way.value) }

    LaunchedEffect(marbles) {
        trip[0] = now()
        trip[1] = marbles
        way.snapTo(0f)
        way.animateTo(1f, tween(GLIDE_MILLIS, easing = LinearEasing))
    }

    return ::now
}

private class Drawing(private val scope: DrawScope, private val pictures: Map<PictureSheet, ImageBitmap>) {
    private val path = Path()

    /** From the back to the front: what is seen through the tube, the tube, and what is before it, with the [parts] of the sticks from the back to the front too. */
    fun draw(dye: Dye, front: Int, turned: Float, marbles: List<Aloft>, parts: List<Part>, isPicked: (Int) -> Boolean) {
        val facing = (front * PI / 2).toFloat()
        val (trays, loose) = marbles.withIndex().filter { it.value.z < Tube.TOP }.partition { (_, at) -> hypot(at.x, at.y) > Stick.RADIUS }
        val (behind, before) = trays.map { (index, at) -> index to at.turned(facing) }.sortedBy { it.second.nearness }.partition { it.second.y > 0 }
        val (outside, among) = parts.partition { it.isOutside }
        // Each turns less the lower it has fallen, for it to come out at the tray
        val inside = among.map { it.middle.nearness to { rod(it, isPicked(it.place)) } } + loose.map { (index, at) ->
            at.turned(facing + turned * (1 - at.z / Tube.FLOOR.toFloat()).coerceIn(0f, 1f)).let { it.nearness to { ball(index, it) } }
        }

        put(logo, LogoAt)
        put(bases, BaseAt, front % 2, front / 2)
        behind.forEach { (index, at) -> ball(index, at) }
        outside.filter { it.middle.y > 0 }.forEach { rod(it, isPicked(it.place)) }
        put(tubes.of(dye), TubeAt)
        holes(facing + turned, isBehind = true)
        inside.sortedBy { it.first }.forEach { (_, draw) -> draw() }
        put(tubes.of(dye), TubeAt, column = 1)
        holes(facing + turned, isBehind = false)
        before.forEach { (index, at) -> ball(index, at) }
        outside.filter { it.middle.y <= 0 }.forEach { rod(it, isPicked(it.place)) }
    }

    private fun put(sheet: PictureSheet, at: Rect, column: Int = 0, row: Int = 0) = scope.put(sheet, pictures.getValue(sheet), at, column, row)

    // Each looks its own way, whatever its color
    private fun ball(index: Int, at: Aloft) = (index * 7 % 20).let { put(balls, Rect(at.seen, 1f), it % 5, it / 5) }

    private fun holes(turned: Float, isBehind: Boolean) {
        val high = 0.54f * Cos

        for (column in 0 until Stick.COLUMNS) {
            val across = Stick.Hole(column, 0).aloft().turned(turned)
            if (across.y > 0 != isBehind) continue

            val size = Size(0.54f * abs(across.y) / Stick.RADIUS.toFloat(), high)
            for (row in 0 until Stick.ROWS) {
                val at = across.copy(z = Stick.Hole(0, row).z.toFloat()).seen - Offset(size.width / 2, high / 2)

                if (!isBehind) scope.drawOval(HoleEdge, at + Offset(0f, 0.07f), size)
                scope.drawOval(HoleInk, at, size, alpha = if (isBehind) 0.6f else 1f)
            }
        }
    }

    private fun rod(part: Part, isPicked: Boolean) {
        val (start, end) = part.ends
        val along = (end - start).run { this / maxOf(getDistance(), 1e-3f) }
        // To the side that the light comes from, above
        val up = if (along.x > 0) Offset(along.y, -along.x) else Offset(-along.y, along.x)
        // A little into the next, for no gap to show between them
        val (a, b) = start - along * 0.03f to end + along * 0.03f
        val (thick, thin) = part.thick

        fun strip(low: Float, high: Float, ink: Color) {
            if (thick == thin) {
                val middle = up * ((low + high) / 2 * thick)
                return scope.drawLine(ink, a + middle, b + middle, (high - low) * thick)
            }

            path.rewind()
            path.moveTo(a + up * (low * thick))
            for (corner in listOf(b + up * (low * thin), b + up * (high * thin), a + up * (high * thick))) path.lineTo(corner)
            path.close()
            scope.drawPath(path, ink)
        }

        val (edge, side, shine) = Inks.of(part.dye)
        if (isPicked) strip(-2.1f, 2.1f, Color.White)
        strip(-1f, 1f, edge)
        strip(-0.62f, 1f, side)
        strip(0.3f, 0.62f, shine)
    }
}

private fun Path.moveTo(at: Offset) = moveTo(at.x, at.y)

private fun Path.lineTo(at: Offset) = lineTo(at.x, at.y)
