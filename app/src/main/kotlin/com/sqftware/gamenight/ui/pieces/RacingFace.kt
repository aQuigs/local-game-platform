package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.HorseRace
import com.sqftware.gamenight.table.HorseRace.Companion.GATE
import com.sqftware.gamenight.table.HorseRace.Companion.LANES
import com.sqftware.gamenight.table.HorseRace.Companion.LENGTHS
import com.sqftware.gamenight.table.HorseRace.Companion.LOOKS
import com.sqftware.gamenight.table.HorseRace.Companion.MILLIS
import com.sqftware.gamenight.table.HorseRace.Companion.WIRE
import com.sqftware.gamenight.table.HorseRace.Companion.margin
import com.sqftware.gamenight.table.LONGEST_SAID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

// All of this is in `racing.js` too: a change to one is a change to both. Lengths are in squares of the board, of which the screen is so many wide, and as high between
// races, and times in milliseconds
private const val WIDE = 232f
private const val REST = 40f

/** How far it goes past its place on either side, or what is printed at the edge of that would show beside it. */
private const val OVER = 1.2f

/** From the top down: a bar with the title, what the camera sees, what the caller says, and a row for each horse. */
private const val BAR = 14f
private const val CAMERA = 148f
private const val CALL = 21f
private const val ROW = 14.75f
private const val HIGH = BAR + CAMERA + CALL + LANES * ROW

/** When it first says who leads. */
private const val SETTLES = GATE + 1_200

/** How long it takes to come out over its board, and to go back. */
private const val COMES = 350f

/** What a horse's place is taken from, for its row to glide past another and never to stay over it: where it was at so many moments, so far apart. */
private const val MOMENTS = 8
private const val MOMENT = 40

/** The pictures of each horse: one stride, how long that takes, that of one that stands, how high they are for their width, and where its nose and hooves are in them. */
private const val STRIDES = 12
private const val STRIDE = 470f
private const val STANDS = 10
private const val SHAPE = 192f / 264
private const val NOSE = 0.955f
private const val HOOVES = 0.935f

private val horses = PictureSheet(R.drawable.racehorses, STRIDES, LANES)
private val dirt = PictureSheet(R.drawable.racedirt)

/** What is behind them: how large it is, and how far it goes [by] with each length they run, since what is farther away goes by slower. */
private class Backdrop(val sheet: PictureSheet, val wide: Float, val high: Float, val by: Float)

private val Park = Backdrop(PictureSheet(R.drawable.racepark), 620f, 54f, by = 4.7f)
private val Grandstand = Backdrop(PictureSheet(R.drawable.racestand), 250f, 50f, by = 15f)

/** Of each number: its cloth, and the number on that. */
private val Cloths = listOf(0xFFF4F4F0, 0xFF1B1B1D, 0xFFD3202A, 0xFF1F57C8, 0xFFF7D21E, 0xFF18914A, 0xFFF07C1A, 0xFFEE5FA7).map(::Color)
private val Digits = listOf(0, 4, 6, 7).let { dark -> List(LANES) { if (it in dark) Color(0xFF111111) else Color.White } }
private val Gold = Color(0xFFFFD86B)
private val Gilt = listOf(Color(0xFFFFE9A3), Color(0xFFDCA93A))
private val OnGold = Color(0xFF1C1503)
private val Dark = Color(0xFF0A1626)
private val Pale = Color(0xFFA9C2DA)
private val Red = Color(0xFFD3202A)
private val Green = Color(0xFF17764A)
private val Greens = listOf(Color(0xFF1D7A4B), Color(0xFF0D4A2C))
private val Bars = Color(0xFFF2F2EE)

/** Of what the camera sees: how far down the far rail, the dirt, the lanes and the near rail are. */
private const val RAIL = 45.4f
private const val DIRT = 53f
private const val FIRST_LANE = 79f
private const val NEAR = 137.6f

/** How many lengths of the track the picture of the dirt goes on for, before it is the same again. */
private const val SAME = 6.4f

/** Where the wire is on the screen once they are at it. */
private const val AT_WIRE = 0.7f

/** How many of those in the stand may take a picture at once, and in which rows they are. */
private const val FLASHES = 34
private val Seats = listOf(23f, 38f, 41f, 44f)

private val Lit = Brush.verticalGradient(listOf(Color(0x663A240E), Color(0x00FFDBA0), Color(0x18FFDBA0), Color(0x553A240E)), DIRT, CAMERA)
private val Dim = Brush.radialGradient(0.4f to Color.Transparent, 1f to Color(0x66000000), center = Offset(WIDE / 2, CAMERA / 2), radius = 175f)

/** A puff of it, about its middle and one square to its edge. */
private val Dust = Brush.radialGradient(0f to Color(0xFFDCBF94), 0.5f to Color(0x99D3B486), 1f to Color(0x00D3B486), center = Offset.Zero, radius = 1f)

private fun eased(done: Float) = done.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

private fun uneven(seed: Double) = (abs(sin(seed) * 43_758.5453) % 1).toFloat()

/** How far it is out over its board after so many [millis], from its place there to all of it. */
private fun come(millis: Float) = eased(minOf(millis, MILLIS - millis) / COMES)

/** The screen of a [race], with so much of the time [left] that it takes, as large as its place between races, and over all of its board while they run. */
@Composable
internal fun RacingFace(race: HorseRace, left: () -> Float, modifier: Modifier) {
    val images = listOf(horses, dirt, Park.sheet, Grandstand.sheet).associateWith { it.read(LocalResources.current) }
    // Of names and all that is said of them, or each would be measured again with each frame
    val measurer = rememberTextMeasurer(cacheSize = 96)

    // A layer of its own, or the whole board would be drawn again with each frame
    Canvas(modifier.graphicsLayer {}) {
        val pixel = size.width / (WIDE - 2 * OVER)
        val still = left()
        val millis = MILLIS * (1 - still)
        val out = if (still > 0) come(millis) else 0f
        val seen = Path().apply { addRoundRect(RoundRect(0f, 0f, WIDE, lerp(REST, HIGH, out), CornerRadius(2f))) }

        translate(-OVER * pixel) {
            scale(pixel, Offset.Zero) {
                clipPath(seen) {
                    RaceScreen(this, race, images, measurer, pixel).run {
                        if (out > 0) running(millis)
                        if (out < 1) drawContext.canvas.withSaveLayer(Rect(0f, 0f, WIDE, REST), Paint().apply { alpha = 1 - out }) { resting(hasRun = millis > GATE) }
                    }
                }
            }
        }
    }
}

/** Draws a [race] in squares of its board, each so many times a [pixel] wide. */
private class RaceScreen(private val scope: DrawScope, private val race: HorseRace, private val images: Map<PictureSheet, ImageBitmap>, private val measurer: TextMeasurer, private val pixel: Float) {
    private val told = WIRE + if (race.isPhoto) LOOKS else 0

    private fun box(x: Float, y: Float, wide: Float, high: Float, color: Color, round: Float = 0f) = scope.drawRoundRect(color, Offset(x, y), Size(wide, high), CornerRadius(round))
    private fun dot(x: Float, y: Float, radius: Float, color: Color) = scope.drawCircle(color, radius, Offset(x, y))

    /** Those [colors], evenly spread from its top down. */
    private fun box(x: Float, y: Float, wide: Float, high: Float, colors: List<Color>, round: Float = 0f, alpha: Float = 1f) =
        scope.drawRoundRect(Brush.verticalGradient(colors, y, y + high), Offset(x, y), Size(wide, high), CornerRadius(round), alpha = alpha)

    /** [words] at so much of the way along them, in letters measured in the pixels they are drawn with, and narrower where they would take up more than the [most]. */
    private fun text(words: String, x: Float, y: Float, size: Float, color: Color, along: Float = 0f, weight: Int = 700, most: Float = Float.MAX_VALUE, grown: Float = 1f) = with(scope) {
        val layout = measurer.measure(words, TextStyle(fontSize = (size * pixel).toSp(), fontWeight = FontWeight(weight), fontFamily = Lettering), softWrap = false, maxLines = 1)
        val wide = layout.size.width * grown / pixel
        val narrowed = minOf(1f, most / wide)

        translate(x, y) {
            scale(grown * narrowed / pixel, grown / pixel, Offset.Zero) { drawText(layout, color, Offset(-layout.size.width * along, -layout.size.height / 2f)) }
        }
    }

    private fun cloth(horse: Int, x: Float, y: Float, size: Float) {
        val corner = Offset(x - size / 2, y - size / 2)
        val round = CornerRadius(size * 0.2f)

        scope.drawRoundRect(Cloths[horse], corner, Size(size, size), round)
        scope.drawRoundRect(Color.Black, corner, Size(size, size), round, Stroke(size * 0.05f), alpha = 0.4f)
        text("${horse + 1}", x, y, size * 0.8f, Digits[horse], along = 0.5f, weight = 900)
    }

    private fun picture(sheet: PictureSheet, x: Float, y: Float, wide: Float, high: Float, column: Int = 0, row: Int = 0) =
        scope.putIn(pixel, sheet, images.getValue(sheet), Rect(Offset(x, y), Size(wide, high)), column, row)

    /** A horse with its [nose] and [hooves] there, in a picture so [wide]. */
    private fun horseAt(horse: Int, nose: Float, hooves: Float, wide: Float, step: Int) =
        picture(horses, nose - wide * NOSE, hooves - wide * SHAPE * HOOVES, wide, wide * SHAPE, step, horse)

    /** All of the screen while they run. */
    fun running(millis: Float) {
        box(0f, 0f, WIDE, HIGH, Color(0xFF060D18))
        scope.clipRect(0f, BAR, WIDE, BAR + CAMERA) { translate(0f, BAR) { track(millis) } }

        box(0f, 0f, WIDE, BAR, listOf(Color(0xFF1B3B60), Dark))
        scope.drawPath(outline(listOf(Offset(0f, 0f), Offset(41f, 0f), Offset(36f, BAR), Offset(0f, BAR))), Brush.verticalGradient(Gilt, 0f, BAR))
        text("RACE ${race.number}", 5f, BAR / 2, 8f, OnGold, weight = 900, most = 32f)
        text(race.title.shown(LONGEST_SAID), 45f, BAR / 2, 8.4f, Color.White, most = WIDE - 80)
        box(WIDE - 29, 3f, 25f, BAR - 6, Color(0xFFD81F2C), round = 1.6f)
        dot(WIDE - 24.6f, BAR / 2, 1.5f, Color.White.copy(alpha = if ((millis / 600).toInt() % 2 == 1) 1f else 0.35f))
        text("LIVE", WIDE - 6.6f, BAR / 2, 6.4f, Color.White, along = 1f, weight = 900)

        said(millis)
        rows(millis)
    }

    /** What the caller said last, which lights up with each thing said, and stays lit once there is a winner. */
    private fun said(millis: Float) {
        val call = race.calls.lastOrNull { it.at <= millis }
        val fresh = call?.let { exp((it.at - millis) / 90) } ?: 0f
        val lit = if (call != null && call == race.calls.last()) 1f else fresh

        box(0f, BAR + CAMERA, WIDE, CALL, listOf(Color(0xFF16304F), Dark))
        box(0f, BAR + CAMERA, WIDE, CALL, Gilt, alpha = lit)
        for (y in listOf(0f, CALL - 0.9f)) box(0f, BAR + CAMERA + y, WIDE, 0.9f, Gold)
        call?.run { text(words.shown(LONGEST_SAID), WIDE / 2, BAR + CAMERA + CALL / 2, 11.2f, if (lit > 0.5f) OnGold else Color.White, along = 0.5f, weight = 900, most = WIDE - 12, grown = 1 + 0.12f * fresh) }
    }

    /** What the camera sees: from the front of the field back, and closer as the wire nears. */
    private fun track(millis: Float) {
        val at = race.lengths(millis)
        val ran = race.ranFor(millis)
        val lead = at.max()
        val zoom = lerp(33f, 47f, eased((lead / LENGTHS - 0.72f) / 0.2f)) * lerp(1.14f, 1f, eased((millis - GATE) / 2_500))
        val seen = WIDE / zoom
        // The leader stays right of the middle, and so does the wire once they are at it
        val eye = minOf(lead + lerp(0.75f, seen * 0.2f, eased((millis - GATE) / 3_000)), LENGTHS + seen * (1 - AT_WIRE)) - seen
        fun across(length: Float) = (length - eye) * zoom
        fun along(every: Float) = floor(eye / every).toInt()..floor((eye + seen) / every).toInt()
        val wire = across(LENGTHS.toFloat())

        fun rail(y: Float, foot: Float, thick: Float, every: Float, post: Float) {
            box(0f, foot - thick * 0.2f, WIDE, thick * 0.8f, Color(0x4D241204))
            for (i in along(every)) {
                box(across(i * every), y, post, foot - y, Color(0xFFC9CCD0))
                box(across(i * every), y, post * 0.45f, foot - y, Color.White)
            }
            box(0f, y - thick / 2, WIDE, thick, listOf(Color.White, Color(0xFFF3F4F5), Color(0xFFA9AFB6)))
        }

        with(Park) { for (next in 0..1) picture(sheet, next * wide - (eye * by).mod(wide), 0f, wide + 0.3f, high) }
        stand(WIDE / 2 + (LENGTHS - eye - seen * AT_WIRE) * Grandstand.by, if (race.isPhoto) minOf(millis, WIRE.toFloat()) else millis)
        for (i in along(SAME)) picture(dirt, across(i * SAME), DIRT, SAME * zoom + 0.3f, CAMERA - DIRT)
        scope.drawRect(Lit, Offset(0f, DIRT), Size(WIDE, CAMERA - DIRT))
        rail(RAIL, DIRT + 1.6f, 1.9f, every = 0.9f, post = 1.1f)

        // The poles at each quarter of the way, the last of them red
        for (quarter in 1..3) {
            val x = across(LENGTHS * quarter / 4f)
            for (stripe in 0..4) box(x, 28.4f + stripe * 4.6f, 2.2f, 4.8f, if (stripe % 2 == 1) Color.White else if (quarter == 3) Red else Green)
            dot(x + 1.1f, 26.6f, 2.6f, Color.White)
            dot(x + 1.1f, 26.6f, 1.9f, Gold)
        }
        if (wire < WIDE + 40) post(wire)

        for (horse in at.indices) runner(horse, across(at[horse]), zoom, ran)
        // The numbers of those that are bet on, or of all where nobody is to know of any
        for (horse in at.indices) if (race.backed.isNullOrEmpty() || horse in race.backed.orEmpty()) lane(horse).let { (hooves, near) -> tag(horse, across(at[horse]) - near * zoom * 0.6f, hooves - near * zoom * 1.08f) }
        across(0.12f).let { if (it > -90) gate(it, open = ((millis - GATE) / 180).coerceIn(0f, 1f)) }
        rail(CAMERA * 0.925f, CAMERA * 1.06f, 4f, every = 1.55f, post = 2.6f)
        scope.drawRect(Dim, size = Size(WIDE, CAMERA))

        around(at)
        if (race.isPhoto && millis > WIRE) {
            val since = millis - WIRE

            scope.drawRect(Color.Gray, size = Size(WIDE, CAMERA), alpha = (since / 200).coerceAtMost(1f), blendMode = BlendMode.Saturation)
            box(wire - 0.45f, 0f, 0.9f, CAMERA, Color(0xFFFF2A2A))
            box(0f, 0f, WIDE, CAMERA, Color.White.copy(alpha = (1 - since / 450).coerceAtLeast(0f)))
        }
    }

    /** The stand by the wire with its [middle] there, where more and more of them take a picture as the horses come in. */
    private fun stand(middle: Float, millis: Float) {
        if (middle > WIDE + Grandstand.wide / 2) return

        with(Grandstand) { picture(sheet, middle - wide / 2, 0f, wide, high) }
        for (i in 0 until FLASHES) {
            val on = (millis / 110).toInt() + i * 7
            if (((millis - WIRE + 3_500) / 2_500).coerceIn(0f, 1f) * uneven(on * 3.17 + i * 9.1) < 0.62f) continue

            val x = middle - 96 + 192 * uneven(on * 1.31 + i)
            val y = Seats[(on + i) % Seats.size] + 2 * uneven(on + i * 5.0)
            dot(x, y, 2.6f, Color(0x45FFFFFF))
            dot(x, y, 1.1f, Color.White)
        }
    }

    private fun post(at: Float) {
        val top = 13f
        val foot = DIRT + 2
        val square = (NEAR - foot) / 22

        for (row in 0..21) for (column in 0..2) box(at + (column - 1.5f) * 2.2f, foot + row * square, 2.25f, square + 0.1f, if ((row + column) % 2 == 1) Color(0xFF1A1512) else Color(0xFFFBF7EE))
        box(at - 0.9f, top, 1.8f, foot - top, Color(0xFFF6F6F2))
        for (stripe in 0..3) box(at - 0.9f, top + 11 + stripe * 7, 1.8f, 3.5f, Red)
        dot(at, top + 1, 7.2f, Color.White)
        dot(at, top + 1, 6.2f, Red)
        text("WIN", at, top + 1, 4.6f, Color.White, along = 0.5f, weight = 900)
    }

    /** How far down the hooves of a horse in its lane are, and how much nearer than most it is. */
    private fun lane(horse: Int) = (horse / (LANES - 1f)).let { lerp(FIRST_LANE, NEAR * 0.985f, it) to lerp(0.86f, 1.08f, it) }

    private fun runner(horse: Int, nose: Float, zoom: Float, ran: Float) {
        val (hooves, near) = lane(horse)
        val wide = near * zoom * 1.46f
        if (nose < -20 || nose > WIDE + wide * 1.3f) return

        // No two gallop in step
        horseAt(horse, nose, hooves, wide, if (ran > 0) ((ran / STRIDE + horse * 0.37f) * STRIDES).toInt() % STRIDES else STANDS)
        if (ran <= 0) return

        for (puff in 0..6) {
            val gone = (ran / 460 + puff / 7f + horse * 0.13f) % 1
            val large = near * zoom * (0.07f + gone * 0.22f)

            scope.translate(nose - wide * (0.66f + gone * 0.5f + 0.1f * uneven(puff.toDouble())), hooves - wide * (0.01f + gone * 0.07f * (1 + puff % 3))) {
                scale(large * 1.3f, large, Offset.Zero) { drawRect(Dust, Offset(-1f, -1f), Size(2f, 2f), alpha = 0.8f * (1 - gone).pow(1.3f)) }
            }
        }
        // Clods, thrown up behind it
        for (clod in 0..2) {
            val gone = (ran / 380 + clod / 3f + horse * 0.29f) % 1

            dot(nose - wide * (0.72f + gone * 0.3f), hooves - wide * (0.04f + (0.5f + 0.2f * clod) * gone * (1 - gone)), 0.5f + 0.25f * (clod % 2), Color(0xFF6D4A28))
        }
    }

    /** What points at a horse with its number. */
    private fun tag(horse: Int, x: Float, y: Float) {
        scope.drawPath(outline(listOf(Offset(x - 2.6f, y + 4), Offset(x + 2.6f, y + 4), Offset(x, y + 7.6f))), Color.White)
        box(x - 5.1f, y - 5.1f, 10.2f, 10.2f, Color.White, round = 2.4f)
        cloth(horse, x, y, 8.8f)
    }

    /** A stall for each of them, with doors that swing toward whoever looks on as they [open]. */
    private fun gate(at: Float, open: Float) {
        for (horse in 0 until LANES) {
            val (hooves, near) = lane(horse)
            val tall = near * 38
            val back = at - tall * 1.6f
            val top = hooves - tall * 1.12f

            box(back, top, 1.8f, tall * 1.12f, listOf(Color(0xFF2A9A62), Greens.last()))
            box(back, top, tall * 1.6f + 1.8f, 1.4f, Green)
            box(at, top, 1.8f, tall * 1.12f, Green)
            for (bar in listOf(0.84f, 0.5f)) box(at + 1.8f, hooves - tall * bar, 0.7f + open * 3.4f, 0.8f, Bars)
            box(at + 1.8f + open * 3.4f, hooves - tall * 0.84f, 0.8f, tall * 0.62f, Bars)
        }
        box(at - 62, FIRST_LANE - 44, 66f, 10f, Greens, round = 1.5f)
        text("GAME NIGHT DOWNS", at - 29, FIRST_LANE - 39, 5.8f, Color.White, along = 0.5f, weight = 900, most = 60f)
    }

    /** How far around the track they are, on a map of it in a corner, the last of them first. */
    private fun around(at: List<Float>) {
        fun place(done: Float) = (PI * (0.32 + done * 1.9)).let { Offset(31 - 21 * cos(it).toFloat(), 13.5f + 5 * sin(it).toFloat()) }

        box(4f, 4f, 54f, 19f, Color(0xCC0A1626), round = 3.5f)
        scope.drawOval(Color(0xFFC9A874), Offset(10f, 8.5f), Size(42f, 10f), style = Stroke(3f))
        place(1f).let { box(it.x - 0.6f, it.y - 3, 1.2f, 6f, Color.White) }
        for (horse in at.indices.sortedBy(at::get)) {
            val spot = place((at[horse] / LENGTHS).coerceIn(0f, 1.03f))

            dot(spot.x, spot.y, 2.5f, Color(0x99000000))
            dot(spot.x, spot.y, 2f, Cloths[horse])
        }
    }

    /** The horses in the order they are in, each in a row that glides past another's as it goes by that. */
    private fun rows(millis: Float) {
        val at = race.lengths(millis)
        val lead = at.max()
        // Nobody tells the first two of a photo finish apart until everyone has looked at it
        fun isOpen(at: Float) = race.isPhoto && at > WIRE - 700 && at < told
        // By their lanes while it can't be told who is ahead
        val orders = List(MOMENTS) { back ->
            val then = millis - back * MOMENT
            val order = race.lengths(then).let { were -> at.indices.sortedByDescending { if (then > SETTLES) were[it] else 0f } }

            if (isOpen(then)) order.take(2).sorted() + order.drop(2) else order
        }
        val isOpen = isOpen(millis)

        for (horse in at.indices) {
            val rank = orders.sumOf { it.indexOf(horse) } / MOMENTS.toFloat()
            val isFirst = rank < 0.5f && !isOpen && millis > SETTLES
            val middle = BAR + CAMERA + CALL + (rank + 0.5f) * ROW
            val top = middle - ROW / 2 + 0.5f
            val behind = lead - at[horse]
            val apart = when {
                millis < SETTLES -> ""
                isOpen && rank < 1.5f -> "?"
                behind >= 0.02f -> "+${margin(behind)}"
                rank >= 0.5f -> ""
                else -> if (millis < told) "leads" else "wins"
            }

            box(17f, top, WIDE - 19, ROW - 1, if (isFirst) listOf(Color(0xFF2F69A8), Color(0xFF1D4876)) else listOf(Color(0xFF1B3452), Color(0xFF13263D)), round = 2f)
            box(17f, top, 17f, ROW - 1, Cloths[horse], round = 2f)
            text("${horse + 1}", 25.5f, middle, 10.4f, Digits[horse], along = 0.5f, weight = 900)
            text(race.horses[horse].shown(), 39f, middle, 9.6f, Color.White, most = 130f)
            if (horse in race.backed.orEmpty()) chip(WIDE - 52, middle)
            text(apart, WIDE - 7, middle, 8.4f, if (isFirst) Gold else Pale, along = 1f)
        }
        for (place in at.indices) text(if (isOpen && place < 2) "?" else "${place + 1}", 9f, BAR + CAMERA + CALL + (place + 0.5f) * ROW, 9.4f, Gold, along = 0.5f, weight = 900)
    }

    /** What marks a horse that is bet on. */
    private fun chip(x: Float, y: Float) {
        dot(x, y, 5f, Color.White)
        dot(x, y, 4.4f, Color(0xFFC4161F))
        for (edge in 0..5) scope.drawArc(Color.White, edge * 60f, 23f, useCenter = false, Offset(x - 3.8f, y - 3.8f), Size(7.6f, 7.6f), style = Stroke(1.2f))
        dot(x, y, 2f, Color.White)
    }

    /** Between races: who won, with those after them, or before the first the gate, and what is about to be run. */
    fun resting(hasRun: Boolean) {
        val order = if (hasRun) race.order else emptyList()

        with(Park) { picture(sheet, -375f, -5.5f, wide, high) }
        picture(dirt, 0f, REST * 0.62f, 180f, 57f)
        // The winner, or all of them side by side
        if (order.isEmpty()) race.horses.indices.forEach { horseAt(it, 35 + it * 8.5f, REST * (0.72f + it * 0.03f), 37f, STANDS) } else horseAt(order.first(), 57f, REST * 0.94f, 53f, STANDS)

        scope.drawRect(Brush.horizontalGradient(listOf(Dark.copy(alpha = 0f), Dark), 72f, 99f), Offset(72f, 0f), Size(WIDE - 72, REST))
        if (order.isEmpty()) {
            text("RACE ${race.number}", 102f, 10f, 8f, Gold, weight = 900)
            text(race.title.shown(LONGEST_SAID), 102f, 20.2f, 10.4f, Color.White, most = WIDE - 106)
            text("Place your bets", 102f, 30.6f, 7.4f, Pale, weight = 500)
            return
        }

        text("RACE ${race.number} RESULT", 100f, 5.8f, 6.4f, Pale)
        order.take(3).forEachIndexed { place, horse ->
            val middle = 14.8f + place * 9.8f

            text(listOf("1st", "2nd", "3rd")[place], 100f, middle, 7.8f, Gold, weight = 900)
            cloth(horse, 121f, middle, 9f)
            text(race.horses[horse].shown(), 129f, middle, 9f, Color.White, weight = if (place == 0) 900 else 500, most = 100f)
        }
    }
}
