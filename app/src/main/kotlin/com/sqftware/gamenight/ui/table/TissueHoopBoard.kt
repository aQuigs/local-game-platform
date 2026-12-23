package com.sqftware.gamenight.ui.table

import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Softly
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.setDownLoud
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TissueHoop
import com.sqftware.gamenight.table.TissueHoop.Companion.ACROSS
import com.sqftware.gamenight.table.TissueHoop.Companion.CHANNEL
import com.sqftware.gamenight.table.TissueHoop.Companion.FINE
import com.sqftware.gamenight.table.TissueHoop.Companion.FINER
import com.sqftware.gamenight.table.TissueHoop.Companion.HELD
import com.sqftware.gamenight.table.TissueHoop.Companion.HOOP
import com.sqftware.gamenight.table.TissueHoop.Companion.MARBLE
import com.sqftware.gamenight.table.TissueHoop.Companion.RIM
import com.sqftware.gamenight.table.TissueView
import com.sqftware.gamenight.table.Tweezers
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.eased
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// All as in the page's tissuehoop.js, in centimeters from the middle of the base, to the right, away and up, and in units of the picture as TissueView has it

/** The teal of the hoop and legs, in shade, as most of it is, lit and at its top, and the white of the base, as measured from films of the 1990 toy under warm light. */
private val TealDark = Color(0xFF294A48)
private val Teal = Color(0xFF325F60)
private val TealLit = Color(0xFF3D6B6E)
private val TealTop = Color(0xFF4B7476)
private val White = Color(0xFFFBE7D5)
private val WhiteLit = Color(0xFFFFF4DE)
private val WhiteShade = Color(0xFFDCCBC2)
private val Mortar = Color(0x8C968C7D)
private val Water = Color(0xFFD3D5CF)

/** Each marble's glass, lit, as most of it is seen, and in shade, by its letter in [TissueHoop.COLORS]. */
private val Glass = mapOf(
    'B' to listOf(Color(0xFF45547D), Color(0xFF2E3D71), Color(0xFF16224A)),
    'G' to listOf(Color(0xFF5B8D63), Color(0xFF4C8256), Color(0xFF203F24)),
    'Y' to listOf(Color(0xFFFABA5E), Color(0xFFF1A54B), Color(0xFF8C5218)),
)

/** The tissue dry and soaked through, lit straight on, and how much of the base it lets show through once soaked, as measured from the films. */
private val Dry = Color(0xFFF5DCC8)
private val Soaked = Color(0xFFB29984)
private const val SHOWS_THROUGH = 0.15f

/** Whence the tissue is lit, and how dark it is that faces away from that and how much lighter what faces it. */
private val Light = floatArrayOf(-0.3f, -0.55f, 0.78f)
private const val SHADED = 0.66f
private const val LIT = 0.4f

/** The base: its rim, the channel of water, the igloo's wall around the picture in the middle and how high each is, out to how far. */
private const val BASE = 14.4
private const val BASE_UP = 0.9
private const val WATER_FROM = 9.4
private const val WATER_UP = 0.5
private const val WALL_UP = 3.0
private const val PICTURE = 7.0
private const val PICTURE_UP = 1.2

/** The three legs and the tabs under them, by where they stand around, and how high the hoop's band is. */
private val Legs = listOf(90.0, 210.0, 330.0).map { it * PI / 180 }
private const val BAND = 0.5

/** How long and wide each arm of the tweezers is drawn, how far apart their tips are when shut, and where they lie at rest, mine along the bottom. */
private const val ARM = 815f
private const val ARM_WIDE = 35f
private const val SHUT = 10f
private val MineAtRest = Offset(TissueView.WIDE / 2 - 330, TissueView.HIGH - 45)
private const val OTHERS_AT_REST = 40f

/** How long tweezers that are passed take to get there, and the marbles to be gathered into the water for a fresh tissue, in milliseconds. */
private const val PASSES = 340
private const val GATHER = 700

/** How high a marble is carried over the tissue, in centimeters, and how long it takes to get up there, in milliseconds. */
private const val CARRIED = 2.4
private const val RISES = 200f

/** How fast a finger lets go to drop a marble as hard as any, in units of the picture a second, how far from a marble a finger still picks it up, and how often where it is carried is told, in milliseconds. */
private const val HARDEST = 4_000f
private const val PICKS = 45f
private const val REPORTS = 2 * GLIDE_MILLIS

private val picture = PictureSheet(R.drawable.thinice_picture)
private val sticker = PictureSheet(R.drawable.thinice_sticker)

internal val TissueHoopBoard = Whole(TissueView.HIGH / TissueView.WIDE) { pile, ui, touches, modifier -> Hooped(pile, ui, touches, modifier) }

/** Where a point is seen in the picture, and how many units of it a centimeter there is across, as the eye of [TissueView] sees it. */
private class Seen(val x: Float, val y: Float, val k: Float) {
    val at get() = Offset(x, y)
}

private val pitch = TissueView.PITCH * PI / 180
private val eyeY = -cos(pitch) * TissueView.DISTANT
private val eyeZ = TissueView.AIM + sin(pitch) * TissueView.DISTANT

private fun see(x: Double, y: Double, z: Double): Seen {
    val (dy, dz) = y - eyeY to z - eyeZ
    val k = TissueView.FOCAL / (dy * cos(pitch) - dz * sin(pitch))

    return Seen((TissueView.MIDDLE_X + x * k).toFloat(), (TissueView.MIDDLE_Y - (dy * sin(pitch) + dz * cos(pitch)) * k).toFloat(), k.toFloat())
}

/** Where a point is seen, as parts of the board's width, for a finger in a test. */
internal fun tissueSeenAt(x: Double, y: Double, z: Double): Offset = see(x, y, z).at / TissueView.WIDE

/** The point so [high] up that is seen at that point of the picture: where a finger there is on it. */
private fun underFinger(at: Offset, high: Double): Pair<Double, Double> {
    val (across, up) = (at.x - TissueView.MIDDLE_X) / TissueView.FOCAL.toDouble() to (TissueView.MIDDLE_Y - at.y) / TissueView.FOCAL.toDouble()
    val far = (high - eyeZ) / (-sin(pitch) + up * cos(pitch))

    return across * far to eyeY + (cos(pitch) + up * sin(pitch)) * far
}

/** A tissue as it is drawn, gliding from one view to the next: how far down each point of the finer grid is and how wet, what has torn, and where the marbles are. */
private class Sagged(val sag: FloatArray, val wet: FloatArray, val torn: BooleanArray, val marbles: Map<Int, Triple<Double, Double, Double>>, val tissues: Int) {
    /** The point of the finer grid nearest a point, and how high the tissue is there. */
    fun nearest(x: Double, y: Double): Int {
        fun near(at: Double) = ((at + HOOP) / (2 * HOOP) * (FINER - 1)).roundToInt().coerceIn(0, FINER - 1)

        return near(y) * FINER + near(x)
    }

    fun surface(x: Double, y: Double): Double = HELD - sag[nearest(x, y)]

    fun between(to: Sagged, by: Float) = if (to.tissues != tissues) to else Sagged(
        FloatArray(sag.size) { lerp(sag[it], to.sag[it], by) },
        FloatArray(wet.size) { lerp(wet[it], to.wet[it], by) },
        to.torn,
        to.marbles.mapValues { (number, now) -> marbles[number]?.let { was -> Triple(lerp(was.first, now.first, by), lerp(was.second, now.second, by), lerp(was.third, now.third, by)) } ?: now },
        tissues,
    )
}

private fun lerp(from: Double, to: Double, by: Float) = from + (to - from) * by

private fun TissueHoop.sheet() = Sagged(
    finer { sagAt(it).toFloat() },
    finer { wetAt(it).toFloat() },
    BooleanArray(FINER * FINER).also { for (point in torn) it[point] = true },
    marbles.associate { it.number to Triple(it.x / FINE.toDouble(), it.y / FINE.toDouble(), it.z / FINE.toDouble()) },
    tissues,
)

/** What is told at each point of the grid a centimeter apart, at each point of one twice as fine, the points between taken smoothly from the four around along each way. */
private fun finer(at: (Int) -> Float): FloatArray {
    val rows = Array(ACROSS) { up -> FloatArray(FINER) { across -> along(across) { at(up * ACROSS + it.coerceIn(0, ACROSS - 1)) } } }

    return FloatArray(FINER * FINER) { point -> along(point / FINER) { rows[it.coerceIn(0, ACROSS - 1)][point % FINER] } }
}

private inline fun along(fine: Int, at: (Int) -> Float): Float = if (fine % 2 == 0) at(fine / 2) else (fine / 2).let { (9 * (at(it) + at(it + 1)) - at(it - 1) - at(it + 2)) / 16 }

/**
 * The toy as the newest snapshot has it, from the tissue to whose tweezers they are. While a seat here holds them, a finger that comes down on a marble in the water
 * picks it up, carries it over the tissue and lets go of it there, as hard as it was still moving, which this screen shows and lets its player hear at once.
 */
@Composable
private fun Hooped(table: PileView, ui: TableUi, touches: Touches, modifier: Modifier) {
    val pile = table.latest(ui.newest)
    val shown = pile.pieces.firstOrNull() as? Tweezers ?: return
    val hoop = pile.pieces.getOrNull(1) as? TissueHoop ?: return
    val (seat, hold) = touches.offers.firstNotNullOfOrNull { (seat, offer) -> offer.hold?.takeIf(offer::isLive)?.let { seat to it } } ?: (null to null)
    val onHold by rememberUpdatedState { made: Tweezers -> seat?.let { touches.onMove(it, (hold ?: Move.Hold(pile.id)).copy(held = made)) } }
    val hear by rememberUpdatedState(LocalHeard.current)
    val held = rememberHeld<Tweezers> { it.drop != null }
    val tweezers = held.value ?: shown
    val resources = LocalResources.current
    val images = picture.read(resources) to sticker.read(resources)

    val sheet = remember(hoop) { hoop.sheet() }
    val now = gliding(sheet) { from, to, by -> from.between(to, by) }
    val latest by rememberUpdatedState(hoop)
    val last = remember { arrayOf(hoop) }
    val gone = remember(hoop.tissues) { last[0].takeIf { it.tissues != hoop.tissues }?.sheet() }
    val fresh = remember(hoop.tissues) { Animatable(if (gone == null) 1f else 0f) }
    SideEffect { last[0] = hoop }
    LaunchedEffect(fresh) { fresh.animateTo(1f, tween(GATHER)) }

    val others = ui.seats.firstOrNull { it.here }?.let { here -> ui.seats.inTurnFrom(here).drop(1) } ?: ui.seats
    val rest = gliding(restOf(tweezers.seat, ui.seats.firstOrNull { it.here }?.seat, others.map { it.seat }), PASSES) { from, to, by -> androidx.compose.ui.geometry.lerp(from, to, eased(by)) }
    val tip = gliding(tweezers.takeIf { it.isCarrying }?.let { see(it.x / FINE.toDouble(), it.y / FINE.toDouble(), it.z / FINE.toDouble()).at }, if (held.value != null) 0 else 2 * GLIDE_MILLIS) { from, to, by ->
        if (from == null || to == null) to else androidx.compose.ui.geometry.lerp(from, to, by)
    }

    val picking = if (hold == null) Modifier else Modifier.pointerInput(hold) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val unit = TissueView.WIDE / size.width
            val at = down.position * unit
            val inHand = latest.marbles.map { it.number }.toSet()
            val near = (0 until TissueHoop.ALL).filter { it !in inHand }.minByOrNull { (inWater(it).at - at).getDistance() }?.takeIf { (inWater(it).at - at).getDistance() < PICKS } ?: return@awaitEachGesture
            val slot = TissueHoop.slot(near)
            val gripped = Tweezers(shown.seat, fine(slot.x), fine(slot.y), fine(WATER_UP + MARBLE), near, grips = shown.grips + 1)

            down.consume()
            held.value = gripped
            hear(Cue.TWEEZERS_GRIPPED)
            onHold(gripped)
            fun carried(finger: Offset, millis: Long): Tweezers {
                val high = HELD + MARBLE + CARRIED * min(1f, (millis - down.uptimeMillis) / RISES)
                val (x, y) = underFinger(finger, high)

                return gripped.copy(x = fine(x), y = fine(y), z = fine(high))
            }

            val trail = mutableListOf(down.uptimeMillis to at)
            var told = down.uptimeMillis
            val isLifted = drag(down.id) { change ->
                change.consume()
                trail += change.uptimeMillis to change.position * unit
                held.value = carried(change.position * unit, change.uptimeMillis).also { if (change.uptimeMillis - told >= REPORTS) onHold(it).also { told = change.uptimeMillis } }
            }
            // A finger that rests tells of nothing until it is lifted, and so sets its marble down still
            val end = trail.last().second
            val lifted = currentEvent.changes.firstOrNull { it.id == down.id }?.uptimeMillis ?: trail.last().first
            trail += lifted to end
            // One taken away by the system, as when the app goes out of sight, is let go of where it was, gently
            val letGo = carried(end, lifted).copy(drop = if (isLifted) (flicked(trail).getDistance() / HARDEST * Tweezers.HARD).roundToInt().coerceIn(0, Tweezers.HARD) else 0, tick = latest.tick)

            held.value = letGo
            if (letGo.isOverTissue) hear(Softly(Cue.MARBLE_SET_DOWN, setDownLoud(letGo.drop!!)))
            onHold(letGo)
        }
    }

    Box(
        modifier.testTag(pileTag(pile.id)).semantics { contentDescription = pile.label.shown() }.systemGestureExclusion().then(picking).drawBehind {
            val scale = size.width / TissueView.WIDE
            withTransform({ scale(scale, scale, Offset.Zero) }) {
                toy(now(), gone, fresh.value, tweezers.marble.takeIf { tweezers.isCarrying }, images.first)
                hoopFront()
                tweezers(tip() ?: rest(), rest(), tweezers.marble.takeIf { tweezers.isCarrying }, images.second)
            }
        },
    )
}

private fun fine(centimeters: Double) = (centimeters * FINE).roundToInt()

/** Where tweezers lie while nobody carries a marble with them: mine along the bottom, and another's along the top where their place is among the others. */
private fun restOf(holder: Seat, here: Seat?, others: List<Seat>): Offset = if (holder == here) {
    MineAtRest
} else {
    Offset((TissueView.WIDE * (others.indexOf(holder).coerceAtLeast(0) + 0.5f) / others.size.coerceAtLeast(1) - ARM / 2).coerceIn(10f, TissueView.WIDE - ARM - 10), OTHERS_AT_REST)
}

/** Where a marble of that number lies in the water. */
private fun inWater(number: Int): Seen = TissueHoop.slot(number).let { see(it.x, it.y, WATER_UP + MARBLE * 0.8) }

/** The base and legs, the tissue over them with the marbles on it, under it and in the water, those of a tissue [gone] being gathered back into the water as a fresh one comes. */
private fun DrawScope.toy(sheet: Sagged, gone: Sagged?, fresh: Float, carried: Int?, picture: ImageBitmap) {
    val back = 0.0..PI
    val gathering = gone?.marbles.orEmpty().mapValues { (number, at) ->
        val slot = TissueHoop.slot(number)
        val by = eased(fresh)

        Triple(lerp(at.first, slot.x, by), lerp(at.second, slot.y, by), lerp(at.third, WATER_UP + MARBLE * 0.8, by) + sin(by * PI) * 4)
    }
    val out = gathering + sheet.marbles
    val water = (0 until TissueHoop.ALL).filter { it !in out && it != carried }.associateWith { TissueHoop.slot(it).let { slot -> Triple(slot.x, slot.y, WATER_UP + MARBLE * 0.8) } }
    val (low, high) = (out + water).entries.partition { (_, at) -> at.third < WALL_UP + 2 * MARBLE }
    val (under, over) = high.partition { (number, at) -> number !in gathering && at.third < sheet.surface(at.first, at.second) }
    fun List<Map.Entry<Int, Triple<Double, Double, Double>>>.drawn() = sortedByDescending { it.value.second }.forEach { (number, at) -> marble(number, at) }

    drawOval(Color.Black.copy(alpha = 0.25f), see(0.0, 0.0, 0.0).at + Offset(11f, 18f) - Offset(500f, 352f), Size(1000f, 704f))
    band(BASE, 0.0, BASE_UP, -PI..0.0, WhiteShade)
    for (angle in Legs) shape(listOf(12.8 to -1, 15.2 to -1, 15.2 to 1, 12.8 to 1).map { (out, side) -> legAt(angle, out, side * 1.4, BASE_UP) }, White)
    annulus(WATER_FROM + 3, BASE, BASE_UP, White)
    annulus(WATER_FROM, WATER_FROM + 3, WATER_UP, Water)
    low.filter { it.value.second > 0 && hypot(it.value.first, it.value.second) > WATER_FROM }.drawn()

    val middle = see(0.0, 0.0, PICTURE_UP)
    val (across, away) = see(PICTURE, 0.0, PICTURE_UP).x - middle.x to middle.y - see(0.0, PICTURE, PICTURE_UP).y
    clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(middle.at - Offset(across, away), Size(2 * across, 2 * away))) }) {
        drawImage(picture, IntOffset.Zero, IntSize(picture.width, picture.height), IntOffset((middle.x - across).roundToInt(), (middle.y - away).roundToInt()), IntSize((2 * across).roundToInt(), (2 * away).roundToInt()))
    }
    low.filter { hypot(it.value.first, it.value.second) <= WATER_FROM }.drawn()
    band(PICTURE, PICTURE_UP, WALL_UP, back, WhiteShade)
    annulus(PICTURE, WATER_FROM, WALL_UP, White)
    band(WATER_FROM, WATER_UP, WALL_UP, -PI..0.0, WhiteLit)
    for (row in 0..1) blocks(WATER_UP + row * 1.25, row)
    low.filter { it.value.second <= 0 && hypot(it.value.first, it.value.second) > WATER_FROM }.drawn()

    leg(Legs[0])
    under.drawn()
    leg(Legs[1])
    leg(Legs[2])
    gone?.let { tissue(it, 1 - fresh) }
    tissue(sheet, fresh)
    creases(sheet)
    for ((_, at) in over) see(at.first, at.second, at.third - MARBLE + 0.05).let { drawOval(Color(0x473C3C37), it.at + Offset(3f, 2f) - Offset(MARBLE.toFloat() * it.k * 1.05f, MARBLE.toFloat() * it.k * 0.62f), Size(2.1f * MARBLE.toFloat() * it.k, 1.24f * MARBLE.toFloat() * it.k)) }
    over.drawn()
}

/** A marble of glass of its number's color, lit from the upper left. */
private fun DrawScope.marble(number: Int, at: Triple<Double, Double, Double>) {
    val seen = see(at.first, at.second, at.third)
    val radius = MARBLE.toFloat() * seen.k
    val (lit, glass, shade) = Glass.getValue(TissueHoop.COLORS[number])

    drawCircle(Brush.radialGradient(0f to lit, 0.45f to glass, 1f to shade, center = seen.at - Offset(radius * 0.35f, radius * 0.4f), radius = radius * 1.25f), radius, seen.at)
    withTransform({ rotate(-34f, seen.at - Offset(radius * 0.38f, radius * 0.42f)) }) {
        drawOval(Color.White.copy(alpha = 0.7f), seen.at - Offset(radius * 0.58f, radius * 0.55f), Size(radius * 0.4f, radius * 0.26f))
    }
}

private fun ring(radius: Double, high: Double, around: ClosedFloatingPointRange<Double> = 0.0..2 * PI, steps: Int = 72) =
    (0..steps).map { around.start + (around.endInclusive - around.start) * it / steps }.map { see(radius * cos(it), radius * sin(it), high).at }

private fun DrawScope.shape(points: List<Offset>, color: Color) = drawPath(Path().apply { points.forEachIndexed { at, point -> if (at == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }; close() }, color)

/** The upright side of something round, so far out, from so high to so high, around so far. */
private fun DrawScope.band(radius: Double, from: Double, to: Double, around: ClosedFloatingPointRange<Double>, color: Color) = shape(ring(radius, to, around, 48) + ring(radius, from, around, 48).reversed(), color)

private fun DrawScope.annulus(inner: Double, outer: Double, high: Double, color: Color) = drawPath(
    Path().apply {
        fillType = PathFillType.EvenOdd
        for (radius in listOf(outer, inner)) ring(radius, high).let { points -> points.forEachIndexed { at, point -> if (at == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }; close() }
    },
    color,
)

/** The igloo's blocks along the front of its wall, a row of them so high up, set off by half a block from the row under it. */
private fun DrawScope.blocks(from: Double, row: Int) {
    val to = from + 1.25
    val line = Stroke(1.2f)

    drawPath(Path().apply { ring(WATER_FROM, to, -PI..0.0, 36).forEachIndexed { at, point -> if (at == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) } }, Mortar, style = line)
    for (block in 0 until 18) (-PI + (block + row * 0.5) * PI / 18).let { drawLine(Mortar, see(WATER_FROM * cos(it), WATER_FROM * sin(it), from).at, see(WATER_FROM * cos(it), WATER_FROM * sin(it), to).at, 1.2f) }
}

private fun legAt(angle: Double, out: Double, aside: Double, high: Double) = see(out * cos(angle) - aside * sin(angle), out * sin(angle) + aside * cos(angle), high).at

/** A flat leg from a tab of the base up to the hoop, seen from its outside and the side toward the middle of the picture. */
private fun DrawScope.leg(angle: Double) {
    val side = if (sin(angle) < 0 && cos(angle) > 0) -1.05 else 1.05
    fun face(depth: Double, aside: Double) = listOf(legAt(angle, 13.6 + depth, aside, BASE_UP), legAt(angle, 11.4 + depth, aside, HELD - 0.4))

    shape(face(0.0, side) + face(-1.1, side).reversed(), TealDark)
    val outside = face(0.0, -1.05) + face(0.0, 1.05).reversed()
    drawPath(Path().apply { outside.forEachIndexed { at, point -> if (at == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }; close() }, Brush.linearGradient(0f to TealDark, 0.45f to TealTop, 1f to Teal, start = outside[0], end = outside[3]))
}

/** The hoop's band in front, over the tissue, and its rim. */
private fun DrawScope.hoopFront() {
    band(HOOP, HELD, HELD + BAND, 0.0..PI, TealDark)
    annulus(HOOP, RIM, HELD + BAND, TealLit)
    drawPath(Path().apply { ring((HOOP + RIM) / 2, HELD + BAND).forEachIndexed { at, point -> if (at == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) } }, TealTop, style = Stroke(2f))
    band(RIM, HELD - 0.5, HELD + BAND, -PI..0.0, Teal)
    band(RIM, HELD - 0.5, HELD - 0.3, -PI..0.0, TealDark)
    // The white tab that hangs from the front of the hoop
    shape(listOf(see(-1.5, -RIM, HELD - 0.5), see(1.5, -RIM, HELD - 0.5), see(1.0, -RIM + 0.3, HELD - 2.0), see(-1.0, -RIM + 0.3, HELD - 2.0)).map { it.at }, WhiteShade)
}

/** The two folds the tissue came with, across its middle, turned as each tissue happens to lie in the hoop, but where it has torn. */
private fun DrawScope.creases(sheet: Sagged) {
    for (fold in 0..1) {
        val angle = sheet.tissues * 1.1 + fold * PI / 2
        val path = Path()
        var isDrawing = false

        for (step in 0..76) {
            val along = -HOOP + 0.5 + step * 0.25
            val (x, y) = along * cos(angle) to along * sin(angle)
            if (sheet.torn[sheet.nearest(x, y)]) {
                isDrawing = false
                continue
            }
            val at = see(x, y, sheet.surface(x, y) + 0.02)
            if (isDrawing) path.lineTo(at.x, at.y) else path.moveTo(at.x, at.y)
            isDrawing = true
        }
        drawPath(path, Crease, style = Stroke(1.5f))
    }
}

private val Crease = Color(0x4D8C7F73)

/** The two triangles of each square of the mesh, split one way or the other here and there, so a tear's edge runs ragged rather than along the grid. */
private val Halves = listOf(intArrayOf(0, 1, 2, 0, 2, 3), intArrayOf(0, 1, 3, 1, 2, 3))

private val TissuePaint = Paint().apply { isAntiAlias = true }
private val Spots = FloatArray(2 * FINER * FINER)
private val Tints = IntArray(FINER * FINER)
private val Triangles = ShortArray(6 * (FINER - 1) * (FINER - 1))
private val IsIn = BooleanArray(FINER * FINER) { hypot(-HOOP + it % FINER * HOOP * 2 / (FINER - 1), -HOOP + it / FINER * HOOP * 2 / (FINER - 1)) < HOOP - 0.05 }

/** The tissue as one sheet of triangles, from the far side to the near one, lit by how it slopes, darker and more see-through where wet, with none where torn, so [shown]. */
private fun DrawScope.tissue(sheet: Sagged, shown: Float) {
    if (shown <= 0f) return
    val apart = 2 * HOOP / (FINER - 1)
    fun high(point: Int) = HELD - sheet.sag[point]

    for (point in 0 until FINER * FINER) {
        val (across, up) = point % FINER to point / FINER
        var (x, y) = -HOOP + across * apart to -HOOP + up * apart
        val seen = if (IsIn[point]) {
            see(x, y, high(point))
        } else {
            val out = hypot(x, y)
            x *= HOOP / out
            y *= HOOP / out
            see(x, y, HELD)
        }
        Spots[2 * point] = seen.x
        Spots[2 * point + 1] = seen.y

        fun at(a: Int, u: Int) = if (a in 0 until FINER && u in 0 until FINER && IsIn[u * FINER + a]) high(u * FINER + a) else HELD
        val slope = floatArrayOf(((at(across + 1, up) - at(across - 1, up)) / (2 * apart)).toFloat(), ((at(across, up + 1) - at(across, up - 1)) / (2 * apart)).toFloat())
        val lit = (-slope[0] * Light[0] - slope[1] * Light[1] + Light[2]) / kotlin.math.sqrt(slope[0] * slope[0] + slope[1] * slope[1] + 1)
        val wet = min(1f, sheet.wet[point] * 1.4f)
        val tint = lerp(Dry, Soaked, wet).let { it.copy(red = min(1f, it.red * (SHADED + LIT * max(0f, lit))), green = min(1f, it.green * (SHADED + LIT * max(0f, lit))), blue = min(1f, it.blue * (SHADED + LIT * max(0f, lit)))) }
        Tints[point] = tint.copy(alpha = (1 - SHOWS_THROUGH * wet) * shown).toArgb()
    }

    var count = 0
    for (up in FINER - 2 downTo 0) for (across in 0 until FINER - 1) {
        val corners = intArrayOf(up * FINER + across, up * FINER + across + 1, (up + 1) * FINER + across + 1, (up + 1) * FINER + across)
        if (corners.none { IsIn[it] }) continue
        val halves = Halves[if ((across * 31 + up * 17) % 3 == 0) 1 else 0]
        for (half in 0..1) {
            val three = IntArray(3) { corners[halves[3 * half + it]] }
            if (three.none { sheet.torn[it] }) for (point in three) Triangles[count++] = point.toShort()
        }
    }
    if (count > 0) drawContext.canvas.nativeCanvas.drawVertices(Canvas.VertexMode.TRIANGLES, Spots.size, Spots, 0, null, 0, Tints, 0, Triangles, 0, count, TissuePaint)
}

/**
 * Tweezers whose tips are at [tip], their arms reaching back toward where they lie at [rest], around the marble they have [carried], if any, with the sticker on the
 * arm on top, and their shadow while they are lifted.
 */
private fun DrawScope.tweezers(tip: Offset, rest: Offset, carried: Int?, sticker: ImageBitmap) {
    val tail = rest + Offset(ARM / 2, 0f)
    val angle = if (tip == rest) 0f else atan2(tail.y - tip.y, tail.x - tip.x)
    val across = MARBLE.toFloat() * see(0.0, 0.0, HELD).k
    val open = if (carried != null) 2 * across else SHUT

    carried?.let { number ->
        val (lit, glass, shade) = Glass.getValue(TissueHoop.COLORS[number])
        drawCircle(Brush.radialGradient(0f to lit, 0.45f to glass, 1f to shade, center = tip - Offset(across * 0.35f, across * 0.4f), radius = across * 1.25f), across, tip)
    }

    withTransform({
        translate(tip.x, tip.y)
        rotate(angle * 180 / PI.toFloat(), Offset.Zero)
    }) {
        if (tip != rest) drawRoundRect(Color.Black.copy(alpha = 0.2f), Offset(16f, 22f - ARM_WIDE - open / 2), Size(ARM, 2 * ARM_WIDE + open), androidx.compose.ui.geometry.CornerRadius(14f))
        for (side in listOf(1f, -1f)) {
            val turn = atan2(side * open / 2, ARM) * 180 / PI.toFloat()
            withTransform({
                translate(-6f, side * (open / 2 + ARM_WIDE / 2))
                rotate(-turn, Offset.Zero)
            }) {
                val face = side < 0
                drawRoundRect(if (face) Color(0xFFF8F6F0) else Color(0xFFE6E1D6), Offset(0f, -ARM_WIDE / 2), Size(ARM, ARM_WIDE), androidx.compose.ui.geometry.CornerRadius(13f))
                drawRoundRect(Color.Black.copy(alpha = 0.28f), Offset(0f, -ARM_WIDE / 2), Size(ARM, ARM_WIDE), androidx.compose.ui.geometry.CornerRadius(13f), style = Stroke(1.5f))
                if (face) drawImage(sticker, IntOffset(14, 6), IntSize(600, 72), IntOffset(48, (-ARM_WIDE / 2 + 4).roundToInt()), IntSize((ARM - 110).roundToInt(), (ARM_WIDE - 8).roundToInt()))
            }
        }
    }
}
