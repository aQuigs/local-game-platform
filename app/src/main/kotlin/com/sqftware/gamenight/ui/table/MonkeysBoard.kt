package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.heard
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Holding
import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.reached
import com.sqftware.gamenight.table.sight
import com.sqftware.gamenight.table.ticked
import com.sqftware.gamenight.ui.nanos
import com.sqftware.gamenight.ui.now
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlinx.coroutines.delay

// All as in the page's monkeys.js, in millimeters, as the mockup that tools/barrelofmonkeys.html cut the pictures for had them

/** How far around the hand its ring is, and how wide that is drawn. The one around the arm that lifting the chain hooks is twice as wide. */
private const val RING = 8.5f
private const val LINE = 1f

/** How dark the shadow of a monkey that lies is, how far from it that falls, and how soft the edge of every shadow is. */
private const val SHADE = 0.35f
private val Cast = Vector(1.0, -2.0)
private val Soft = 2.dp

/** The shadow of a monkey over the felt: so much flatter than it, so dark right under it, and fainter by as much for each millimeter it is up, down to the faintest. */
private const val CAST_FLAT = 0.25f
private const val CAST_SHADE = 0.32f
private const val FADES = 1 / 570f
private const val FAINTEST = 0.06f

/** The shadow at the foot of the barrel: so dark while it stands, and so wide and high. */
private const val FOOT_SHADE = 0.3f
private val Foot = Size(84f, 18f)

/** Of barrel.webp, how many pixels to a millimeter. */
private const val BARREL_PER_MM = 599 / Monkeys.BARREL

/** How long a part of a tick is, which the screen of whoever holds the toy moves it by. */
private const val PART_NANOS = 1_000_000_000L / Monkeys.SECOND / Monkeys.PARTS
private const val PART_MILLIS = PART_NANOS / 1_000_000

private val monkeys = PictureSheet(R.drawable.monkey)
private val barrels = PictureSheet(R.drawable.barrel)

/** What a picture is drawn in to be its shadow. */
private val Shadow = ColorFilter.tint(Color.Black)

/** All the width, and all the height any phone has for it, so that what room there is over the felt is where a chain is lifted. */
internal val MonkeysBoard = Whole(aspect = 3f, isAsWide = true) { pile, ui, touches, modifier -> Carried(pile, ui, touches, modifier) }

/**
 * What a board so large shows of the toy with so many [times] as much in sight as at its nearest, where it shows all the width of the felt, or
 * as much less as it takes to show as high as there is to see: the front edge of the felt along its bottom, the middle of that in its middle.
 */
private class Viewport(private val size: Size, private val times: Float = 1f) {
    /** Pixels to a millimeter at its nearest, and how far up from the front edge is in sight then. */
    private val nearest = minOf(size.width / Monkeys.WIDE, size.height / Monkeys.HIGH)
    private val high = size.height / nearest

    val unit = nearest / times

    fun seen(at: Vector) = Offset(size.width / 2 + (at.x.toFloat() - Monkeys.WIDE / 2) * unit, size.height - at.y.toFloat() * unit)

    /** Where a finger there holds: what is under it, or the nearest place in sight that a hand may be. */
    fun held(finger: Offset) = Vector(
        (Monkeys.WIDE / 2 + (finger.x - size.width / 2.0) / unit).coerceIn(0.0, Monkeys.WIDE.toDouble()),
        ((size.height - finger.y.toDouble()) / unit).coerceIn(0.0, high.toDouble() * times),
    )

    /** How many times as much has to be in sight for a chain of so many. */
    fun times(hanging: Int) = maxOf(1f, Monkeys.room(hanging).toFloat() / high)
}

/** Where a point of the felt is seen on a board so large while so many hang. */
internal fun feltAt(point: Vector, size: Size, hanging: Int = 0): Offset = Viewport(size, Viewport(size).times(hanging)).seen(point)

/** A monkey as it is seen, [turn]ed so many thousandths of a degree. Those [up] in the air are over those that lie, a [link] over the next. */
private data class SeenMonkey(val at: Vector, val turn: Int, val flat: Double, val up: Boolean, val link: Int)

/** The toy as it is seen, with the arm that the hook at the end of its chain has [reached]. */
private data class Scenery(val monkeys: List<SeenMonkey>, val hand: Vector?, val reached: Vector?, val tip: Int)

private fun Monkeys.scenery() = Scenery(
    monkeys.map { each -> each.sight.let { SeenMonkey(it.at, each.turn, it.flat, each.isOfChain == (each.floor == null), each.link) } },
    hand?.at,
    reached,
    tip,
)

private fun between(from: Vector, to: Vector, by: Float) = from + (to - from) * by.toDouble()

private fun between(from: Scenery, to: Scenery, by: Float): Scenery = to.copy(
    // One poured out is there at once
    monkeys = if (from.monkeys.size != to.monkeys.size) to.monkeys else from.monkeys.zip(to.monkeys) { was, now -> now.copy(at = between(was.at, now.at, by), turn = lerp(was.turn, now.turn, by), flat = was.flat + (now.flat - was.flat) * by) },
    hand = to.hand?.let { now -> from.hand?.let { between(it, now, by) } ?: now },
    tip = lerp(from.tip, to.tip, by),
)

/**
 * The toy as the newest snapshot has it, with more in sight once a longer chain needs it, until that is put down. While a seat here may hold
 * it, this screen moves it by itself, a part of a tick at a time from the finger, as [Holding] has it: it draws that and not what its host shows, lets
 * its player hear what it does, and tells the host. A finger that comes down while it is offered holds wherever it is until it lifts.
 */
@Composable
private fun Carried(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val piece = pile.pieces.firstOrNull() as? Monkeys ?: return
    val shows by rememberUpdatedState(piece)
    val (seat, hold) = touches.offers.firstNotNullOfOrNull { (seat, offer) -> offer.hold?.takeIf(offer::isLive)?.let { seat to it } } ?: (null to null)
    val onHold by rememberUpdatedState { made: Move.Hold -> seat?.let { touches.onMove(it, made) } }
    val isOffered by rememberUpdatedState(hold != null)
    val hear by rememberUpdatedState(LocalHeard.current)
    // Kept while nothing is offered for a while, as in a pause, so that a finger still down then goes on holding
    var finger by remember { mutableStateOf<Offset?>(null) }
    // Its toy alone, so that nothing is drawn anew while that lies still
    var held by remember(hold) { mutableStateOf<Monkeys?>(null) }
    val toy = held ?: shows
    val longest = remember(toy.hand == null) { intArrayOf(0) }.also { it[0] = maxOf(it[0], toy.hanging) }[0]
    // In hand, it is seen where it is, since even the shortest glide is a frame late
    val scenery = remember(toy) { toy.scenery() }
    val glided = gliding(scenery, if (hold == null) GLIDE_MILLIS else 0, between = ::between)
    val now = if (hold == null) glided else ({ scenery })
    val resources = LocalResources.current
    val (monkey, barrel) = listOf(monkeys, barrels).map { it.read(resources) }
    val playable = LocalTableColors.current.playable

    // Only a press begun while it is offered holds, and none past its chain being put down
    val pressing = if (hold == null && toy.hand == null) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            if (!isOffered) return@awaitEachGesture

            // Lifted, or taken away by the system, as when the app goes out of sight
            try {
                down.consume()
                finger = down.position
                drag(down.id) {
                    it.consume()
                    finger = it.position
                }
            } finally {
                finger = null
            }
        }
    }

    BoxWithConstraints(modifier.testTag(pileTag(pile.id)).semantics { contentDescription = pile.label.shown() }.systemGestureExclusion().then(pressing)) {
        val size = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val times by animateFloatAsState(Viewport(size).times(longest), tween(ZOOM_MILLIS, easing = InAndOut), label = "sight")
        val port by rememberUpdatedState(Viewport(size, times))

        if (hold != null) {
            LaunchedEffect(hold) {
                var holding: Holding? = null

                everyTick(PART_NANOS, times = 1L..2L * Monkeys.PARTS, {
                    delay(PART_MILLIS)
                    nanos()
                }) {
                    // Wherever the finger is seen now, so that the hand comes after one that keeps still as more comes in sight
                    val next = holding.ticked(shows, finger?.let { port.held(it) })

                    holding = next
                    held = next.toy
                    next.toy.heard(next.was).forEach { (cue, _) -> hear(cue) }
                    if (next.isTold) onHold(hold.copy(held = next.toy))
                }
            }
        }

        fun DrawScope.scene(draw: DrawScope.(Scenery, Viewport) -> Unit) = draw(now(), Viewport(this.size, times))

        Box(Modifier.matchParentSize().blur(Soft, BlurredEdgeTreatment.Unbounded).drawBehind { scene { drawn, sight -> shadows(drawn, sight, monkey) } })
        Box(Modifier.matchParentSize().drawBehind { scene { drawn, sight -> pieces(drawn, sight, monkey, barrel, playable) } })
    }
}

/**
 * Draws [image], which has so many pixels to a millimeter, with its [middle] where [at] is seen, turned so many thousandths of a degree
 * counterclockwise and then so much [flat]ter, or as its shadow of that [shade].
 */
private fun DrawScope.put(image: ImageBitmap, perMm: Double, middle: Vector, port: Viewport, at: Vector, turn: Int, flat: Float = 1f, shade: Float? = null) {
    val seen = port.seen(at)
    val part = (1 / perMm).toFloat()

    withTransform({
        translate(seen.x, seen.y)
        scale(port.unit, port.unit * flat, Offset.Zero)
        rotate(-turn / Monkeys.FINE.toFloat(), Offset.Zero)
        scale(part, part, Offset.Zero)
        translate(-middle.x.toFloat(), -middle.y.toFloat())
    }) { drawImage(image, dstSize = IntSize(image.width, image.height), alpha = shade ?: 1f, colorFilter = shade?.let { Shadow }, filterQuality = FilterQuality.Medium) }
}

private fun DrawScope.put(monkey: ImageBitmap, port: Viewport, at: Vector, turn: Int, flat: Float = 1f, shade: Float? = null) =
    put(monkey, Monkeys.PER_MM, Monkeys.MIDDLE, port, at, turn, flat, shade)

/** The shadow of the barrel while it stands, of each monkey that lies beside it, and of each other on the felt under it, at most as far back as one comes to lie. */
private fun DrawScope.shadows(toy: Scenery, port: Viewport, monkey: ImageBitmap) {
    val foot = port.seen(Monkeys.STANDS - Vector(0.0, Monkeys.BARREL / 2))
    drawOval(Color.Black, foot - Offset(Foot.width, Foot.height) * (port.unit / 2), Foot * port.unit, FOOT_SHADE * (1 - toy.tip / Monkeys.TIPPED.toFloat()))

    for (each in toy.monkeys) {
        if (!each.up) {
            put(monkey, port, each.at + Cast, each.turn, each.flat.toFloat(), SHADE)
        } else {
            val under = Vector(each.at.x, minOf(each.at.y, Monkeys.BACK))

            put(monkey, port, under, each.turn, CAST_FLAT, maxOf(FAINTEST, CAST_SHADE - (each.at.y - under.y).toFloat() * FADES))
        }
    }
}

/**
 * The barrel behind the monkeys while it stands, and over them as it pours, those on the felt from the back to the front, what falls, the chain
 * from its end up, each in the hook that has it, and a ring around the hand and the arm that the chain has [Scenery.reached].
 */
private fun DrawScope.pieces(toy: Scenery, port: Viewport, monkey: ImageBitmap, barrel: ImageBitmap, playable: Color) {
    fun barrel() = put(barrel, BARREL_PER_MM, Vector(barrel.width / 2.0, barrel.height / 2.0), port, Monkeys.barrel(toy.tip), toy.tip)
    val (up, down) = toy.monkeys.partition { it.up }

    if (toy.tip == 0) barrel()
    for (each in down.sortedByDescending { it.at.y } + up.sortedByDescending { it.link }) put(monkey, port, each.at, each.turn, each.flat.toFloat())
    if (toy.tip > 0) barrel()

    toy.reached?.let { ring(port.seen(it), port.unit, playable, line = 2 * LINE) }
    toy.hand?.let { ring(port.seen(it), port.unit, Color.White, LINE) }
}

private fun DrawScope.ring(at: Offset, unit: Float, color: Color, line: Float) {
    drawCircle(color, RING * unit, at, alpha = 0.28f)
    drawCircle(color, RING * unit, at, alpha = 0.85f, style = Stroke(line * unit))
}
