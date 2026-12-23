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
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TissueHoop
import com.sqftware.gamenight.table.TissueHoop.Companion.ACROSS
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

/**
 * The light aqua of the hoop and legs, in shade, as most of it is, lit and at its top, and the white of the base, as measured from films of the 1990 toy
 * with their warm cast divided out, as the tissue and the base show it, both being white.
 */
private val TealDark = Color(0xFF2E646A)
private val Teal = Color(0xFF468C92)
private val TealLit = Color(0xFF60AAAE)
private val TealTop = Color(0xFF78BEC0)
private val White = Color(0xFFF0EFEB)
private val WhiteLit = Color(0xFFFBFAF7)
private val WhiteShade = Color(0xFFCDCDC9)
private val Mortar = Color(0x73787C80)
private val Water = Color(0xFFC9D4D6)

/** Each marble's glass, lit, as most of it is seen, and in shade, by its letter in [TissueHoop.COLORS]: royal blue, mid green and golden yellow. */
private val Glass = mapOf(
    'B' to listOf(Color(0xFF5C78D6), Color(0xFF2A4AAE), Color(0xFF111E5C)),
    'G' to listOf(Color(0xFF79BE7E), Color(0xFF3E8A4E), Color(0xFF173F1F)),
    'Y' to listOf(Color(0xFFFAD86A), Color(0xFFEBB43E), Color(0xFF8F6114)),
)

/** The tissue dry and soaked through, lit straight on, and how much of what lies under it shows through once soaked, gray and translucent as in the films. */
private val Dry = Color(0xFFF7F6F2)
private val Soaked = Color(0xFF969894)
private const val SHOWS_THROUGH = 0.12f

/** How soaked tissue looks with so much water: as soaked as it gets from a little, as in films of the toy, where the wet is gray out to a clear edge. */
private fun damp(wet: Float) = eased((wet - 0.03f) / 0.17f)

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
    /** The point of the finer grid nearest a point, and how high the tissue is there, between the four points around it. */
    fun nearest(x: Double, y: Double): Int {
        fun near(at: Double) = ((at + HOOP) / (2 * HOOP) * (FINER - 1)).roundToInt().coerceIn(0, FINER - 1)

        return near(y) * FINER + near(x)
    }

    /** With the marble of that [number] lying on it at [x] and [y], as one just set down here does until the host has it there too. */
    fun with(number: Int, x: Double, y: Double) = Sagged(sag, wet, torn, marbles + (number to Triple(x, y, surface(x, y) + MARBLE)), tissues)

    fun surface(x: Double, y: Double): Double {
        fun grid(at: Double) = ((at + HOOP) / (2 * HOOP) * (FINER - 1)).coerceIn(0.0, FINER - 1.001)
        val (across, up) = grid(x) to grid(y)
        val point = up.toInt() * FINER + across.toInt()
        val (u, v) = (across % 1).toFloat() to (up % 1).toFloat()

        return HELD - lerp(lerp(sag[point], sag[point + 1], u), lerp(sag[point + FINER], sag[point + FINER + 1], u), v)
    }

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

    val carried = tweezers.marble.takeIf { tweezers.isCarrying }
    val lastCarried = remember { arrayOf<Pair<Int, Offset>?>(null) }
    val back = remember(carried) { lastCarried[0]?.takeIf { (number) -> number != carried && !(tweezers.drop != null && tweezers.isOverTissue) && hoop.marbles.none { it.number == number } } }
    val backBy = remember(back) { Animatable(if (back == null) 1f else 0f) }
    LaunchedEffect(backBy) { backBy.animateTo(1f, tween(GATHER)) }
    // Nothing is held once its offer is gone, as when the tissue tears under a marble being carried
    LaunchedEffect(hold) { if (hold == null) held.value = null }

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
            // One marble a turn: the one just set down is on its way to the host
            if (held.value?.let { it.drop != null && it.isOverTissue } == true) return@awaitEachGesture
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
            val letGo = carried(end, lifted).copy(drop = if (isLifted) (flicked(trail).getDistance() / HARDEST * Tweezers.HARD).roundToInt().coerceIn(0, Tweezers.HARD) else 0)

            held.value = letGo
            onHold(letGo)
        }
    }

    Box(
        modifier.testTag(pileTag(pile.id)).semantics { contentDescription = pile.label.shown() }.systemGestureExclusion().then(picking).drawBehind {
            val scale = size.width / TissueView.WIDE
            withTransform({ scale(scale, scale, Offset.Zero) }) {
                val tipAt = tip() ?: rest()
                lastCarried[0] = carried?.let { it to tipAt }
                val setDown = tweezers.marble?.takeIf { tweezers.drop != null && tweezers.isOverTissue && hoop.marbles.none { m -> m.number == it } }
                toy(now().let { sheet -> setDown?.let { sheet.with(it, tweezers.x / FINE.toDouble(), tweezers.y / FINE.toDouble()) } ?: sheet }, gone, fresh.value, carried, back?.takeIf { backBy.value < 1f }?.let { (number, from) -> Triple(number, from, backBy.value) }, images.first)
                hoopFront()
                tweezers(tipAt, rest(), carried, images.second)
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

/**
 * The base and legs, the tissue over them with the marbles on it, under it and in the water, those of a tissue [gone] being gathered back into the water as a
 * fresh one comes, and one [returning] from where the tweezers had it, so far.
 */
private fun DrawScope.toy(sheet: Sagged, gone: Sagged?, fresh: Float, carried: Int?, returning: Triple<Int, Offset, Float>?, picture: ImageBitmap) {
    val back = 0.0..PI
    val gathering = gone?.marbles.orEmpty().mapValues { (number, at) ->
        val slot = TissueHoop.slot(number)
        val by = eased(fresh)

        Triple(lerp(at.first, slot.x, by), lerp(at.second, slot.y, by), lerp(at.third, WATER_UP + MARBLE * 0.8, by) + sin(by * PI) * 4)
    }
    val out = gathering + sheet.marbles
    val water = (0 until TissueHoop.ALL).filter { it !in out && it != carried && it != returning?.first }.associateWith { TissueHoop.slot(it).let { slot -> Triple(slot.x, slot.y, WATER_UP + MARBLE * 0.8) } }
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
    shaded()
    under.drawn()
    leg(Legs[1])
    leg(Legs[2])
    gone?.let { tissue(it, 1 - fresh) }
    tissue(sheet, fresh)
    creases(sheet)
    for ((_, at) in over) see(at.first, at.second, at.third - MARBLE + 0.05).let { drawOval(Color(0x473C3C37), it.at + Offset(3f, 2f) - Offset(MARBLE.toFloat() * it.k * 1.05f, MARBLE.toFloat() * it.k * 0.62f), Size(2.1f * MARBLE.toFloat() * it.k, 1.24f * MARBLE.toFloat() * it.k)) }
    over.drawn()
    returning?.let { (number, from, by) -> inWater(number).let { to -> glass(number, androidx.compose.ui.geometry.lerp(from, to.at, eased(by)) - Offset(0f, sin(by * PI.toFloat()) * 60), MARBLE.toFloat() * to.k) } }
}

/** The shade of the tissue over all that is seen through it, as through a tear, or faintly through the wet. */
private fun DrawScope.shaded() = shape(ring(HOOP, HELD), Under)

private val Under = Color(0x8C141C1C)

/** A marble of glass of its number's color, lit from the upper left. */
private fun DrawScope.marble(number: Int, at: Triple<Double, Double, Double>) = see(at.first, at.second, at.third).let { glass(number, it.at, MARBLE.toFloat() * it.k) }

/** A marble so big where it is seen, wherever it is. */
private fun DrawScope.glass(number: Int, at: Offset, radius: Float) {
    val (lit, glass, shade) = Glass.getValue(TissueHoop.COLORS[number])

    drawCircle(Brush.radialGradient(0f to lit, 0.45f to glass, 1f to shade, center = at - Offset(radius * 0.35f, radius * 0.4f), radius = radius * 1.25f), radius, at)
    withTransform({ rotate(-34f, at - Offset(radius * 0.38f, radius * 0.42f)) }) {
        drawOval(Color.White.copy(alpha = 0.7f), at - Offset(radius * 0.58f, radius * 0.55f), Size(radius * 0.4f, radius * 0.26f))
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

private val Crease = Color(0x4D8C8C8A)

/** The two triangles of each whole square of the mesh, split one way or the other here and there, so its light does not run in lines. */
private val Halves = listOf(intArrayOf(0, 1, 2, 0, 2, 3), intArrayOf(0, 1, 3, 1, 2, 3))

/**
 * Where a tear crosses the side of a square of the mesh, and the middle of its edge in a square, are points of their own after the grid's, the edge's
 * pushed in or out of the hole by chance, so the slit's outline is ragged finer than the mesh. Its edge lies at least so far from the paper left toward
 * the torn point, as a slit is narrower than the mesh is fine, curls down so far, in centimeters, and is so much darker for it.
 */
private const val SIDES = FINER * FINER
private const val MIDDLES = SIDES + 2 * FINER * (FINER - 1)
private const val SLIT = 0.5
private const val CURL = 0.35
private const val CURLED = 0.72f

private val TissuePaint = Paint().apply { isAntiAlias = true }
private val Spots = FloatArray(2 * (MIDDLES + (FINER - 1) * (FINER - 1)))
private val Tints = IntArray(MIDDLES + (FINER - 1) * (FINER - 1))
private val Triangles = ShortArray(12 * (FINER - 1) * (FINER - 1))
private val Points = Array(MIDDLES + (FINER - 1) * (FINER - 1)) { DoubleArray(3) }
private val IsIn = BooleanArray(FINER * FINER) { hypot(-HOOP + it % FINER * HOOP * 2 / (FINER - 1), -HOOP + it / FINER * HOOP * 2 / (FINER - 1)) < HOOP - 0.05 }

/** A number from 0 to 1 for each [number], the same on every screen. */
internal fun chance(number: Int): Double = ((number * -1640531535) ushr 22) / 1024.0

/** The tissue as one sheet of triangles, from the far side to the near one, lit by how it slopes, gray and see-through where wet, with ragged holes where torn, so [shown]. */
private fun DrawScope.tissue(sheet: Sagged, shown: Float) {
    if (shown <= 0f) return
    val apart = 2 * HOOP / (FINER - 1)
    fun high(point: Int) = HELD - sheet.sag[point]
    fun place(point: Int, x: Double, y: Double, z: Double, tint: Int) {
        val seen = see(x, y, z)
        Points[point][0] = x
        Points[point][1] = y
        Points[point][2] = z
        Spots[2 * point] = seen.x
        Spots[2 * point + 1] = seen.y
        Tints[point] = tint
    }

    for (point in 0 until FINER * FINER) {
        val (across, up) = point % FINER to point / FINER
        val (x, y) = -HOOP + across * apart to -HOOP + up * apart
        val out = hypot(x, y)

        fun at(a: Int, u: Int) = if (a in 0 until FINER && u in 0 until FINER && IsIn[u * FINER + a]) high(u * FINER + a) else HELD
        val slope = floatArrayOf(((at(across + 1, up) - at(across - 1, up)) / (2 * apart)).toFloat(), ((at(across, up + 1) - at(across, up - 1)) / (2 * apart)).toFloat())
        val lit = (-slope[0] * Light[0] - slope[1] * Light[1] + Light[2]) / kotlin.math.sqrt(slope[0] * slope[0] + slope[1] * slope[1] + 1)
        val wet = damp(sheet.wet[point])
        val light = SHADED + LIT * max(0f, lit)
        val tint = lerp(Dry, Soaked, wet).let { it.copy(red = min(1f, it.red * light), green = min(1f, it.green * light), blue = min(1f, it.blue * light), alpha = (1 - SHOWS_THROUGH * wet) * shown) }
        if (IsIn[point]) place(point, x, y, high(point), tint.toArgb()) else place(point, x * HOOP / out, y * HOOP / out, HELD, tint.toArgb())
    }

    /** Where the tear crosses the side from [one] point to [other], placed alike from either square it bounds. */
    fun side(one: Int, other: Int): Int {
        val (low, high) = minOf(one, other) to maxOf(one, other)
        val point = SIDES + if (high - low == 1) low / FINER * (FINER - 1) + low % FINER else FINER * (FINER - 1) + low
        val kept = if (sheet.torn[low]) high else low
        val cut = SLIT + (1 - SLIT) * 0.9 * chance(point)
        val by = if (kept == low) cut else 1 - cut
        val (from, to) = Points[low] to Points[high]
        val tint = Color(Tints[kept]).let { it.copy(red = it.red * CURLED, green = it.green * CURLED, blue = it.blue * CURLED) }

        place(point, from[0] + (to[0] - from[0]) * by, from[1] + (to[1] - from[1]) * by, from[2] + (to[2] - from[2]) * by - CURL, tint.toArgb())
        return point
    }

    var count = 0
    fun triangle(a: Int, b: Int, c: Int) {
        Triangles[count++] = a.toShort()
        Triangles[count++] = b.toShort()
        Triangles[count++] = c.toShort()
    }

    for (up in FINER - 2 downTo 0) for (across in 0 until FINER - 1) {
        val corners = intArrayOf(up * FINER + across, up * FINER + across + 1, (up + 1) * FINER + across + 1, (up + 1) * FINER + across)
        if (corners.none { IsIn[it] }) continue
        val kept = BooleanArray(4) { !sheet.torn[corners[it]] }
        fun next(corner: Int) = (corner + 1) % 4

        val keeps = kept.count { it }
        when {
            keeps == 0 -> Unit
            keeps == 4 -> Halves[if ((across * 31 + up * 17) % 3 == 0) 1 else 0].let { halves -> for (half in 0..1) triangle(corners[halves[3 * half]], corners[halves[3 * half + 1]], corners[halves[3 * half + 2]]) }
            // Torn across one way, kept across the other: the slit goes on between the kept corners
            keeps == 2 && kept[0] == kept[2] -> for (corner in 0..3) if (kept[corner]) triangle(corners[corner], side(corners[corner], corners[next(corner)]), side(corners[(corner + 3) % 4], corners[corner]))
            else -> {
                val from = (0..3).first { !kept[it] && kept[next(it)] }
                val ring = mutableListOf(side(corners[from], corners[next(from)]))
                var corner = next(from)
                while (kept[corner]) ring += corners[corner].also { corner = next(corner) }
                ring += side(corners[(corner + 3) % 4], corners[corner])

                val (one, other) = Points[ring.first()] to Points[ring.last()]
                val (dx, dy) = other[0] - one[0] to other[1] - one[1]
                val push = (chance(corners[0] + 7) - 0.5) * 0.6
                val middle = MIDDLES + up * (FINER - 1) + across
                place(middle, (one[0] + other[0]) / 2 - dy * push, (one[1] + other[1]) / 2 + dx * push, (one[2] + other[2]) / 2, Tints[ring.first()])
                for (at in 0 until ring.size - 1) triangle(middle, ring[at], ring[at + 1])
            }
        }
    }
    if (count > 0) drawContext.canvas.nativeCanvas.drawVertices(Canvas.VertexMode.TRIANGLES, Spots.size, Spots, 0, null, 0, Tints, 0, Triangles, 0, count, TissuePaint)
    ridges(sheet, shown)
}

/**
 * How many ridges a soaked tissue wrinkles into, out from the middle of its wet, darker and lighter by turns, a few millimeters wide, softly from their
 * middle out, fading in from so far out of the middle, where they would crowd into hairs, how far apart the points along each are, in centimeters, and
 * how strongly they show where it is wettest.
 */
private const val RIDGES = 56
private const val FROM = 1.5
private const val RIDGE_STEP = 0.25
private const val LENGTH = 40
private val Ridge = listOf(Color(0xFF323432), Color(0xFFF4F4F0))
private val RIDGED = floatArrayOf(0.14f, 0.2f)

private val RidgeSpots = FloatArray(2 * 3 * RIDGES * (LENGTH + 1))
private val RidgeTints = IntArray(3 * RIDGES * (LENGTH + 1))
private val RidgeTriangles = ShortArray(12 * RIDGES * LENGTH)

/** The ridges of a soaked tissue, so [shown], fading out to where it is dry, as bands between the rays on either side, but where it has torn. */
private fun DrawScope.ridges(sheet: Sagged, shown: Float) {
    val apart = 2 * HOOP / (FINER - 1)
    var (wet, x, y) = Triple(0.0, 0.0, 0.0)
    for (point in sheet.wet.indices) if (IsIn[point]) {
        wet += sheet.wet[point]
        x += sheet.wet[point] * (-HOOP + point % FINER * apart)
        y += sheet.wet[point] * (-HOOP + point / FINER * apart)
    }
    if (wet < 1 || shown <= 0f) return
    val (middleX, middleY) = x / wet to y / wet

    val rays = Array(RIDGES) { ray ->
        Array(LENGTH + 1) { step ->
            val far = FROM + step * RIDGE_STEP
            val angle = 2 * PI * (ray + 0.4 * chance(ray + 97 * sheet.tissues)) / RIDGES + 0.06 * sin(far * 0.9 + ray)
            val (along, aside) = middleX + far * cos(angle) to middleY + far * sin(angle)
            val point = sheet.nearest(along, aside)
            val strength = ((damp(sheet.wet[point]) - 0.3f) / 0.7f).coerceIn(0f, 1f) * ((far - FROM) / FROM).coerceIn(0.0, 1.0).toFloat() * (0.6f + 0.4f * sin(far * 0.7 + 5 * chance(ray)).toFloat())

            (see(along, aside, sheet.surface(along, aside) + 0.02).at to strength).takeIf { hypot(along, aside) < HOOP - 0.3 && !sheet.torn[point] }
        }
    }

    var (spots, triangles) = 0 to 0
    for (ridge in 0 until RIDGES) {
        val first = spots
        fun spot(side: Int, step: Int) = first + (side + 1) * (LENGTH + 1) + step
        fun ray(side: Int) = rays[(ridge + side + RIDGES) % RIDGES]

        for (side in -1..1) for (step in 0..LENGTH) {
            val (at, strength) = ray(side)[step] ?: (Offset.Zero to 0f)
            RidgeSpots[2 * spots] = at.x
            RidgeSpots[2 * spots + 1] = at.y
            RidgeTints[spots++] = Ridge[ridge % 2].copy(alpha = if (side == 0) RIDGED[ridge % 2] * strength * shown else 0f).toArgb()
        }
        for (side in listOf(-1, 1)) for (step in 0 until LENGTH) {
            if (listOf(ray(0)[step], ray(0)[step + 1], ray(side)[step], ray(side)[step + 1]).any { it == null }) continue
            val quad = intArrayOf(spot(0, step), spot(side, step), spot(side, step + 1), spot(0, step + 1))
            for (corner in intArrayOf(0, 1, 2, 0, 2, 3)) RidgeTriangles[triangles++] = quad[corner].toShort()
        }
    }
    if (triangles > 0) drawContext.canvas.nativeCanvas.drawVertices(Canvas.VertexMode.TRIANGLES, 2 * spots, RidgeSpots, 0, null, 0, RidgeTints, 0, RidgeTriangles, 0, triangles, TissuePaint)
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

    carried?.let { glass(it, tip, across) }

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
                drawRoundRect(if (face) Color(0xFFF8F8F6) else Color(0xFFE2E2DE), Offset(0f, -ARM_WIDE / 2), Size(ARM, ARM_WIDE), androidx.compose.ui.geometry.CornerRadius(13f))
                drawRoundRect(Color.Black.copy(alpha = 0.28f), Offset(0f, -ARM_WIDE / 2), Size(ARM, ARM_WIDE), androidx.compose.ui.geometry.CornerRadius(13f), style = Stroke(1.5f))
                if (face) drawImage(sticker, IntOffset(14, 6), IntSize(600, 72), IntOffset(48, (-ARM_WIDE / 2 + 4).roundToInt()), IntSize((ARM - 110).roundToInt(), (ARM_WIDE - 8).roundToInt()))
            }
        }
    }
}
