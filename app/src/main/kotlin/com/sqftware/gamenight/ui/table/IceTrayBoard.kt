package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInQuad
import androidx.compose.animation.core.EaseOutQuad
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.IceBlock
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.Move.Flick
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.put
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// All as in the page's icetray.js, in sides of a small block from the inner near-left corner at the top of the ice: to the right, away and up

/** How large the picture is, in its own pixels, where the eye looks at in it and from how far, as in tools/dontbreaktheice.html. */
private const val ACROSS = 1000f
private const val MIDDLE_X = 500f
private const val MIDDLE_Y = 480f
private const val FOCAL = 1800f

/** Where the eye is, and how steeply it looks down. */
private val Eye = Aloft(3f, -7.2f, 13f)
private const val SIN = 0.8192f
private const val COS = 0.5736f

private const val BLOCK = IceTray.BLOCK.toFloat()
private const val FLOOR = IceTray.FLOOR / BLOCK
private const val WALL = IceTray.WALL / BLOCK

/** Where the figure and the mallet are in their pictures, from between its feet and from the middle of its foot. */
private val ManAt = Rect(-0.8f, -1.75f, 0.8f, 0.15f)
private val MalletAt = Rect(-0.3f, -1f, 4.9f, 2.9f)

/** How high a mallet is before it comes down, how long it is seen to bounce back, in milliseconds, and how far. */
private const val RAISED = 1.5f
private const val BOUNCE = 160
private const val BOUNCED = 0.5f

/** How far from the middle of a block the rings of its target are. */
private val Rings = listOf(0.34f, 0.2f)

private val Ice = Color(0xFFF4F7FA)
private val Seam = Color(0xFFB9C6D2)
private val Shade = Color(0xFF1C2B3A)
private val Target = Color(0xFFE0261C)

/** How much light each side of a block gets: the near one, its right, the far one and its left. */
private val Lit = listOf(0.86f, 0.74f, 0.66f, 0.92f)

private val frames = PictureSheet(R.drawable.icetray, columns = 2)
private val man = PictureSheet(R.drawable.iceman)
private val mallets = PictureSheet(R.drawable.icemallet)

private val Picture = Rect(0f, 0f, ACROSS, ACROSS)

internal val IceTrayBoard = Whole(1f) { pile, ui, touches, modifier -> Iced(pile, ui, touches, modifier) }

private fun depth(at: Aloft) = (at.y - Eye.y) * COS - (at.z - Eye.z) * SIN

private fun see(at: Aloft) = depth(at).let { far -> Offset(MIDDLE_X + FOCAL * (at.x - Eye.x) / far, MIDDLE_Y - FOCAL * ((at.y - Eye.y) * SIN + (at.z - Eye.z) * COS) / far) }

/**
 * What the eye sees at a point of the picture: the top of the nearest block in the ice that is drawn there, as its place in the pile, and where on
 * it, or else where on the level of the ice. So a mallet lands where the finger is, however far the block under it has sunk or tilted.
 */
private fun seenAt(seen: Offset, blocks: List<IceBlock>): Pair<Int?, Aloft> {
    val ray = ((seen.x - MIDDLE_X) / FOCAL to (MIDDLE_Y - seen.y) / FOCAL).let { (aside, up) -> Aloft(aside, up * SIN + COS, up * COS - SIN) }

    return blocks.mapIndexedNotNull { index, block -> block.takeIf { it.down < IceTray.FLOOR }?.floe()?.met(ray)?.let { index + 1 to it } }.minByOrNull { depth(it.second) }
        ?: (null to Eye + ray * (-Eye.z / ray.z))
}

/** Where a point of the ice is seen that is so far [down], in thousandths of a block as its tray has it, in widths of the board from its corner. */
internal fun iceSeenAt(x: Int, y: Int, down: Int = 0): Offset = see(Aloft(x / BLOCK, y / BLOCK, -down / BLOCK)) / ACROSS

/** A block where it is: the middle of its top, and how it leans to its right and tips away, in radians. */
private data class Floe(val top: Aloft, val lean: Float, val tip: Float, val isBig: Boolean = false) {
    val half get() = if (isBig) 1f else 0.5f

    /** Where a point of it is that is so far from the middle of its top. */
    fun at(aside: Float, away: Float, up: Float): Aloft {
        val (x, high) = aside * cos(lean) + up * sin(lean) to up * cos(lean) - aside * sin(lean)

        return top + Aloft(x, away * cos(tip) + high * sin(tip), high * cos(tip) - away * sin(tip))
    }

    fun holds(point: Offset) = abs(point.x - top.x) < half && abs(point.y - top.y) < half

    /** Where a [ray] from the eye meets its top, if it does. */
    fun met(ray: Aloft): Aloft? {
        val (aside, away) = at(1f, 0f, 0f) - top to at(0f, 1f, 0f) - top
        val facing = aside cross away
        val from = Eye + ray * (((top - Eye) dot facing) / (ray dot facing)) - top

        return (top + from).takeIf { abs(from dot aside) < half && abs(from dot away) < half }
    }
}

private fun IceBlock.floe() = Floe(Aloft(x / BLOCK, y / BLOCK, -down / BLOCK), radians(lean), radians(tip), isBig)

private fun radians(tenths: Int) = (tenths * PI / 1800).toFloat()

private fun degrees(radians: Float) = (radians * 180 / PI).toFloat()

private fun between(from: Floe, to: Floe, by: Float) =
    // One that goes back into the ice is there at once
    if (to.top.z > from.top.z + 0.3f) to else Floe(between(from.top, to.top, by), lerp(from.lean, to.lean, by), lerp(from.tip, to.tip, by), to.isBig)

/**
 * The frame with its ice as the [newest][TableUi.newest] snapshot has it. A touch aims at a block, for its player alone until it is struck, and a finger
 * that flicks down strikes where it first touched, as hard as it went down: the block under it, as the aim follows the finger, or else the one
 * aimed at, which its host has the mallet reach for.
 */
@Composable
private fun Iced(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val tray = pile.pieces.firstOrNull() as? IceTray ?: return
    val blocks = pile.pieces.drop(1).filterIsInstance<IceBlock>()
    val (seat, strikes) = touches.offers.firstNotNullOfOrNull { (seat, offer) -> offer.strikes.filter(offer::isLive).takeIf { it.isNotEmpty() }?.let { seat to it } } ?: (null to emptyList())

    var picked by remember(strikes.map { it.position }) { mutableStateOf<Int?>(null) }
    // The only one there is to strike is aimed at already
    val aimed = tray.target ?: strikes.singleOrNull()?.position ?: picked
    val lying = gliding(blocks.map { it.floe() }) { from, to, by -> if (from.size == to.size) from.zip(to) { was, now -> between(was, now, by) } else to }

    // How far down a mallet has come, and then how far back up, which it has not unless one came down while this was seen, and how high what it lands on is
    val swing = remember { Animatable(0f) }
    var seen by remember { mutableStateOf(tray.strikes) }
    var landing by remember { mutableStateOf(0f) }
    LaunchedEffect(tray.strikes) {
        if (tray.strikes > seen) {
            landing = blocks.map { it.floe() }.firstOrNull { it.holds(Offset(tray.x / BLOCK, tray.y / BLOCK)) && it.top.z > -FLOOR }?.top?.z ?: 0f
            swing.snapTo(0f)
            swing.animateTo(1f, tween(IceTray.SWING, easing = EaseInQuad))
            swing.animateTo(2f, tween(BOUNCE, easing = EaseOutQuad))
        }
        seen = tray.strikes
    }

    val onGesture by rememberUpdatedState { at: Offset, fast: Float ->
        val (on, point) = seenAt(at, blocks)
        val under = strikes.firstOrNull { it.position == on }
        val strike = under ?: strikes.firstOrNull { it.position == aimed }
        fun onTray(far: Float) = (far * BLOCK).roundToInt().coerceIn(0, IceTray.ACROSS * IceTray.BLOCK)

        if (fast < Flick.SLOWEST) {
            picked = under?.position ?: picked
        } else if (strike != null && seat != null) {
            picked = strike.position
            touches.onMove(seat, strike.copy(x = onTray(point.x), y = onTray(point.y), fast = fast.roundToInt().coerceAtMost(Flick.FASTEST)))
        }
    }

    val resources = LocalResources.current
    val pictures = listOf(frames, man, mallets).associateWith { it.read(resources) }

    Box(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = pile.label.shown() }
            .systemGestureExclusion()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val trail = mutableListOf(down.uptimeMillis to down.position * (ACROSS / size.width))
                    val isLifted = drag(down.id) {
                        it.consume()
                        trail += it.uptimeMillis to it.position * (ACROSS / size.width)
                    }
                    if (!isLifted) return@awaitEachGesture

                    currentEvent.changes.firstOrNull { it.id == down.id }?.let { trail += it.uptimeMillis to it.position * (ACROSS / size.width) }
                    // A finger that only rolls as it taps has flicked nothing, however fast
                    val isFlick = trail.any { (_, at) -> (at - trail[0].second).getDistance() > viewConfiguration.touchSlop * ACROSS / size.width }
                    onGesture(trail[0].second, if (isFlick) flicked(trail).y else 0f)
                }
            }
            .drawBehind {
                val high = swing.value.takeIf { it > 0f && it < 2f }?.let { landing + if (it < 1) RAISED * (1 - it) else BOUNCED * (it - 1) }

                inPicture(Picture) { IceDrawing(this, pictures).draw(tray, lying(), aimed, high) }
            },
    )
}

private class IceDrawing(scope: DrawScope, private val pictures: Map<PictureSheet, ImageBitmap>) : DrawScope by scope {
    private val path = Path()

    /**
     * From the back to the front: the frame behind the ice, the blocks on the table and then those in the ice, far rows first and in each from its
     * ends inward, as the eye is over the middle, the big one with the nearer of its rows, and the figure in its slot, leaning as it does, then the near
     * side of the frame, and a mallet with its foot so [high].
     */
    fun draw(tray: IceTray, blocks: List<Floe>, aimed: Int?, high: Float?) {
        val inOrder = blocks.withIndex().sortedWith(compareBy({ it.value.top.z > -FLOOR }, { it.value.half - it.value.top.y }, { -abs(it.value.top.x - Eye.x) }))

        put(frames, Picture)
        for ((index, block) in inOrder) {
            box(block)
            if (index + 1 == aimed) target(block)
            if (block.isBig) stand(man, ManAt, block.top, degrees(block.lean))
        }
        put(frames, Picture, column = 1)
        // Its handle reaches past the picture, as far as the page shows of it
        if (high != null) clipRect(0f, 0f, ACROSS, ACROSS) { this@IceDrawing.stand(mallets, MalletAt, Aloft(tray.x / BLOCK, tray.y / BLOCK, high)) }
    }

    private fun put(sheet: PictureSheet, at: Rect, column: Int = 0) = put(sheet, pictures.getValue(sheet), at, column)

    /** How much less light there is so far down, under the frame. */
    private fun dim(z: Float) = 0.5f * ((-z - WALL) / (FLOOR - WALL)).coerceIn(0f, 1f)

    private fun outline(corners: List<Aloft>) = path.apply {
        rewind()
        corners.map(::see).forEachIndexed { index, at -> if (index == 0) moveTo(at.x, at.y) else lineTo(at.x, at.y) }
        close()
    }

    /** A block as a box: each side that faces the eye, lit from the near left, and its top, with a seam around it. */
    private fun box(block: Floe) {
        val half = block.half
        val corners = listOf(-half to -half, half to -half, half to half, -half to half)
        val (top, bottom) = listOf(0f, -1f).map { up -> corners.map { (aside, away) -> block.at(aside, away, up) } }

        for (side in corners.indices) {
            val next = (side + 1) % 4
            val face = listOf(bottom[side], bottom[next], top[next], top[side])
            val middle = between(face[0], face[2], 0.5f)

            if ((Eye - middle) dot ((face[1] - face[0]) cross (face[3] - face[0])) > 0) drawPath(outline(face), lerp(lerp(Shade, Ice, Lit[side]), Shade, dim(middle.z)))
        }
        if ((Eye - top[0]) dot ((top[1] - top[0]) cross (top[3] - top[0])) > 0) {
            val shade = dim(block.top.z)

            drawPath(outline(top), lerp(Ice, Shade, shade))
            drawPath(path, lerp(Seam, Shade, shade), style = Stroke(1.6f))
        }
    }

    /** The rings of a target on the top of a block. */
    private fun target(block: Floe) {
        for (far in Rings) {
            val ring = List(24) { (it * PI / 12).toFloat().let { angle -> block.at(far * cos(angle), far * sin(angle), 0f) } }

            drawPath(outline(ring), Target, style = Stroke(5f))
        }
    }

    /** Draws what stands [at] a point as large as it is seen there, [within] so much around that point in sides, turned so far clockwise about it. */
    private fun stand(sheet: PictureSheet, within: Rect, at: Aloft, turned: Float = 0f) {
        val seen = see(at)
        val unit = FOCAL / depth(at)

        rotate(turned, seen) { this@IceDrawing.put(sheet, Rect(seen + within.topLeft * unit, within.size * unit)) }
    }
}
