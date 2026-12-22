package com.sqftware.gamenight.ui.pieces

import android.animation.ValueAnimator
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.OceanCue
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.SlotScreen
import com.sqftware.gamenight.table.SlotScreen.Bonus
import com.sqftware.gamenight.table.SlotScreen.Companion.BLOWS
import com.sqftware.gamenight.table.SlotScreen.Companion.LINE
import com.sqftware.gamenight.table.SlotScreen.Companion.OPENS
import com.sqftware.gamenight.table.SlotScreen.Companion.SHOWN
import com.sqftware.gamenight.table.SlotScreen.Companion.SPEED
import com.sqftware.gamenight.table.SlotScreen.Companion.WILDS
import com.sqftware.gamenight.table.SlotScreen.LineWin
import com.sqftware.gamenight.table.SlotScreen.Times
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.ui.table.LocalHeard
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// All of this is in `slots.js` too: a change to one is a change to both. Lengths are in pixels of IGT's own film of a cabinet's screen, and times in milliseconds

/**
 * How the screen of a cabinet is drawn, as so many pixels [wide] and [high]: its reels from [left] and [top], in cells so wide and high, seen through a [window], over
 * what is won and bet from [foot] down, with the badge of Bubble Boost [at][badgeAt] a place of its own, and pictures of its own.
 */
private data class SlotLook(
    val wide: Float,
    val high: Float,
    val left: Float,
    val top: Float,
    val cellWide: Float,
    val cellHigh: Float,
    val foot: Float,
    val window: Rect,
    val badgeAt: Rect,
    val seaAt: Rect,
    val symbols: PictureSheet,
    val paid: PictureSheet,
    val free: PictureSheet,
    val sea: PictureSheet,
    val mermaids: PictureSheet,
    val badge: PictureSheet,
    val big: PictureSheet,
) {
    val sheets get() = listOf(symbols, paid, free, sea, mermaids, badge, big)
}

private val oceanMagic = SlotLook(
    1_808f, 1_140f, 66f, 44f, 336f, 224f, 962f, Rect(36f, 30f, 1_776f, 944f), Rect(Offset(1_450f, 969f), Size(356f, 169f)), Rect(Offset(-110f, 0f), Size(2_027f, 1_140f)),
    PictureSheet(R.drawable.slotsymbols, ACROSS, DOWN), PictureSheet(R.drawable.slotreels), PictureSheet(R.drawable.slotreelsfree),
    PictureSheet(R.drawable.slotsea), PictureSheet(R.drawable.slotmermaids), PictureSheet(R.drawable.slotbadge), PictureSheet(R.drawable.slotbigbubble),
)

/** Ocean Magic Grand's is measured from IGT's films of it, with reels and a sea of its own. */
private val looks = mapOf(
    PrintedBoard.OCEAN_MAGIC to oceanMagic,
    PrintedBoard.OCEAN_MAGIC_GRAND to oceanMagic.copy(
        high = 1_580f,
        left = 51f,
        foot = 1_416f,
        window = Rect(21f, 30f, 1_761f, 1_398f),
        badgeAt = Rect(Offset(1_435f, 1_373f), Size(373f, 177f)),
        seaAt = Rect(Offset.Zero, Size(1_808f, 1_580f)),
        paid = PictureSheet(R.drawable.slotgrandreels),
        free = PictureSheet(R.drawable.slotgrandreelsfree),
        sea = PictureSheet(R.drawable.slotgrandsea),
    ),
)

/** What is in the sheet of symbols, each so wide and high: a letter of a reel, or what is drawn over those. */
private val SYMBOLS = listOf("L", "S", "J", "F", "T", "H", "Y", "R", "G", "C", "WILD", "BUBBLE", "FRAME", "LIT", "PICK")
private const val ACROSS = 5
private const val DOWN = 3
private const val SYMBOL_WIDE = 448f
private const val SYMBOL_HIGH = 336f
private const val LOGO = 'L'

/**
 * How long bubbles take to go up a row, how far a bubble shows that is about to rise into the reels, how long before those that the horn blows leave it a big one swells
 * there, and how long that takes to grow.
 */
private const val RISES = 900f
private const val PEEKS = 34f
private const val BIG_BUBBLE = 420
private const val GROWS = 250f

/** How wide the picture of a bubble two cells wide and high is. */
private const val BIG_WIDE = 600f

/** How far a reel goes past where it stops, in cells, and how long it takes to come back. */
private const val OVERSHOOTS = 0.12f
private const val BOUNCES = 140f

/**
 * How a bubble bursts over a logo, as in IGT's film, by how far it is from when it does: how large the logo is, its star of light and the flash after it, how far the
 * bubbles that it makes have come out of it, and how far it is lit up. What turns wild does so as the first third of [WILDS] goes by, and is hot all of it.
 */
private val SWELLS = listOf(0f to 1f, 130f to 1f, 300f to 1.3f, 380f to 1.5f, 545f to 1.5f, 630f to 1.3f, 710f to 1f)
private val SHINES = listOf(0f to 0f, 130f to 0.6f, 210f to 1.6f, 545f to 1.6f, 630f to 1.1f, 710f to 0f)
private val FLASHES = listOf(800f to 0f, 880f to 0.6f, 960f to 1f, 1_300f to 0.85f, 1_880f to 0.7f)
private val SPREADS = 880f to 1_300f
private val LIGHTS = 1_050f to 1_300f

/** How long a big win stays once it is counted, and how long it goes away for. It ends with the first of its lines. */
private const val STAYS = 600f
private const val GOES = 500f

/** Of the bubbles that are picked: how long one takes to the top, how often one comes, where across, and for how long they have come once they are first seen. */
private const val RISING = 7_200
private const val EVERY = 850
private const val COME = 5_100L
private val LANES = listOf(250f, 640f, 1_030f, 1_420f, 1_600f, 850f, 440f, 1_220f)

/** What shows less than this is left out, as the page must for Safari, which paints a shade white that is all but clear. */
private const val FAINT = 0.002f

/** How many pixels high letters are measured, to be drawn at any size from that: each size of a word that grows would be measured anew, and small ones unevenly. */
private const val MEASURED = 100f

private val Gold = listOf(Color(0xFFFFFBD0), Color(0xFFFFD83A), Color(0xFFE07A00))
private val Won = listOf(Color(0xFFFFF3B0), Color(0xFFFFB62E), Color(0xFFFF6A00))
private val White = listOf(Color(0xFFFFFDF0), Color(0xFFFFF3BF), Color(0xFFF0CF6A))
private val Brown = Color(0xFF4A1500)
private val Rust = Color(0xFF7A2500)
private val MeterInk = Color(0xFF1A1000)

private fun degrees(radians: Float) = radians * 180 / PI.toFloat()

private fun rgb(red: Int, green: Int, blue: Int, alpha: Float = 1f) = Color(red / 255f, green / 255f, blue / 255f, alpha.coerceIn(0f, 1f))

/** How much of a big win is still seen, as it goes away after it is counted. */
private fun fading(times: Times, millis: Float) = (1 - (millis - times.done - STAYS) / GOES).coerceIn(0f, 1f)

/** Where [along] is in a curve through these points, as one from each to the next. */
private fun curve(points: List<Pair<Float, Float>>, along: Float): Float {
    val after = points.indexOfFirst { (at) -> at > along }
    if (after < 0) return points.last().second
    if (after == 0) return points.first().second

    val (from, value) = points[after - 1]
    val (to, next) = points[after]

    return lerp(value, next, eased((along - from) / (to - from)))
}

/** A gradient from one circle out to another, as a canvas on the page makes one, which Compose has only about one middle. */
private fun radial(from: Offset, fromRadius: Float, to: Offset, toRadius: Float, vararg stops: Pair<Float, Color>) = ShaderBrush(
    RadialGradient(
        from.x, from.y, fromRadius, to.x, to.y, toRadius,
        LongArray(stops.size) { android.graphics.Color.pack(stops[it].second.toArgb()) }, FloatArray(stops.size) { stops[it].first }, Shader.TileMode.CLAMP,
    ),
)

/** The bubbles seen on a screen of that [look] after they have come for so many [millis], each by its number, with where it is, but for those [gone]. */
private fun risen(look: SlotLook, millis: Long, gone: Set<Int>): List<Pair<Int, Offset>> {
    val last = (millis / EVERY).toInt()

    return (0..(RISING + EVERY - 1) / EVERY).map { last - it }.filter { it >= 0 && it !in gone }.map { bubble ->
        val x = LANES[bubble % LANES.size] + (uneven(bubble + 1.0) - 0.5f) * 120

        bubble to Offset(x + 26 * sin(millis / 700f + x), lerp(look.high + 150, -150f, (millis - bubble.toLong() * EVERY) / RISING.toFloat()))
    }
}

/** What a picked bubble hid, shown from where it was and since when. */
private class Told(val place: Offset, val since: Long)

/** What a screen of that [look] has of the bubbles that its player picks, of which so many were [popped] before it was seen: those that are gone, and what they hid. */
private class Picks(popped: Int, private val look: SlotLook) {
    /** When they first rose, and the time of the frame last drawn, as the frame clock has it. */
    private var since: Long? = null
    var now by mutableLongStateOf(0L)
        private set

    val gone = mutableStateSetOf<Int>()
    private val taps = ArrayDeque<Offset>()
    val told = MutableList<Told?>((popped - 1).coerceAtLeast(0)) { null }

    fun at(frame: Long) {
        since = since ?: frame
        now = frame
    }

    /** How long they have risen for by now: where nothing is to move, only as they are picked. */
    fun rise(isStill: Boolean) = COME + if (isStill) EVERY.toLong() * gone.size else now - (since ?: now)

    /** Pops the bubble nearest to [at] after they have risen for so long, if any, which is gone at once, before what it hid is known. */
    fun pop(at: Offset, rise: Long): Boolean {
        val near = risen(look, rise, gone).filter { (_, place) -> place.y > 0 && place.y < look.high }.minByOrNull { (_, place) -> (place - at).getDistance() } ?: return false

        gone += near.first
        taps += near.second
        return true
    }

    /** Shows what each of so many [popped] hid, from where it was tapped. */
    fun tell(popped: Int, rise: () -> Long) {
        while (told.size < popped) {
            // One picked by a key is any of them
            if (taps.isEmpty()) pop(Offset(look.wide / 2, look.high / 2), rise())
            told += Told(taps.removeFirstOrNull() ?: Offset(look.wide / 2, look.high / 2), now)
        }
    }
}

/**
 * The [screen] of a slot machine, with so much of the time [left] that what it does takes, from 1 to 0. While its player picks bubbles, they rise all the while, and
 * one is popped as it is touched, before the table hears of it.
 */
@Composable
internal fun SlotFace(screen: SlotScreen, left: () -> Float, modifier: Modifier) {
    val look = looks.getValue(screen.cabinet)
    val images = look.sheets.associateWith { it.read(LocalResources.current) }
    // Of all that is said on it, or each would be measured again with each frame
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val bonus = screen.bonus
    val isStillWanted = LocalInLesson.current || !ValueAnimator.areAnimatorsEnabled()
    val isPicking = bonus != null && !bonus.isOver && !screen.isAside
    val picks = remember(bonus != null) { bonus?.let { Picks(it.popped.size, look) } }
    val hear by rememberUpdatedState(LocalHeard.current)
    fun rise() = if (screen.isAside || picks == null) COME else picks.rise(isStillWanted)

    if (bonus != null && picks != null) LaunchedEffect(screen) {
        withFrameMillis(picks::at)
        picks.tell(bonus.popped.size, ::rise)

        // As the page draws it again for as long as what it shows takes, and all the while its player picks
        val shown = picks.now
        while (!screen.isAside && (isPicking && !isStillWanted || picks.now - shown < screen.millis)) withFrameMillis(picks::at)
    }

    // The table makes the move, which this leaves to it, but for its sound, which is heard at the touch
    val popping = if (isPicking && picks != null) {
        Modifier.pointerInput(picks, isStillWanted) {
            awaitPointerEventScope {
                while (true) {
                    for (change in awaitPointerEvent().changes) {
                        val at = Offset(change.position.x * look.wide / size.width, change.position.y * look.high / size.height)
                        if (change.changedToDownIgnoreConsumed() && picks.pop(at, picks.rise(isStillWanted))) hear(OceanCue.POPPED)
                    }
                }
            }
        }
    } else {
        Modifier
    }

    // A layer of its own, or the whole board would be drawn again with each frame, and no larger than its place, which coins fly out of
    Canvas(modifier.graphicsLayer { clip = true }.then(popping)) {
        val still = left()
        val millis = screen.millis * (1 - still)

        scale(size.width / look.wide, size.height / look.high, Offset.Zero) {
            SlotPen(this, screen, look, images, measurer, size.width / look.wide).run {
                if (bonus != null && picks != null) picking(bonus, picks, rise(), millis) else spun(millis, isAtRest = still <= 0f)
            }
        }
    }
}

/** Draws a [screen] in pixels of the film, each so many times a [pixel] wide, as its cabinet [look]s. */
private class SlotPen(
    private val scope: DrawScope,
    private val screen: SlotScreen,
    private val look: SlotLook,
    private val images: Map<PictureSheet, ImageBitmap>,
    private val measurer: TextMeasurer,
    private val pixel: Float,
) {
    /** How many reels there are, and how many cells of each show. */
    private val across = screen.reels.size
    private val down = screen.reels.first().from.length

    private fun put(sheet: PictureSheet, at: Rect, column: Int = 0, row: Int = 0, alpha: Float = 1f, blendMode: BlendMode = DrawScope.DefaultBlendMode) =
        scope.putIn(pixel, sheet, images.getValue(sheet), at, column, row, alpha, blendMode)

    private fun middle(at: Int) = Offset(look.left + look.cellWide * (at % across + 0.5f), look.top + look.cellHigh * (at / across + 0.5f))

    /** The middle of a big bubble by the cell of its lower left quarter. */
    private fun middleOfBig(at: Int) = middle(at) + Offset(look.cellWide / 2, -look.cellHigh / 2)

    /** The cells of a big bubble by that of its lower left quarter, as far as it is on the screen, as the rules have them. */
    private fun cellsOfBig(at: Int) = listOf(at - across, at - across + 1, at, at + 1).filter { it >= 0 }

    /** A bubble two cells wide and high about its middle. */
    private fun bigBubble(at: Offset, alpha: Float = 1f) {
        if (alpha >= FAINT) put(look.big, Rect(at, BIG_WIDE / 2), alpha = alpha.coerceAtMost(1f))
    }

    /** One of [SYMBOLS] about its middle, so many times as large as it is, and with what is under it where it [isAdded]. */
    private fun symbol(name: String, at: Offset, scale: Float = 1f, alpha: Float = 1f, isAdded: Boolean = false) {
        if (alpha < FAINT) return

        val cell = SYMBOLS.indexOf(name)
        val box = Rect(at.x - SYMBOL_WIDE * scale / 2, at.y - SYMBOL_HIGH * scale / 2, at.x + SYMBOL_WIDE * scale / 2, at.y + SYMBOL_HIGH * scale / 2)
        put(look.symbols, box, cell % ACROSS, cell / ACROSS, alpha.coerceAtMost(1f), if (isAdded) BlendMode.Plus else DrawScope.DefaultBlendMode)
    }

    /** Letters shaded from their top down, with a dark edge, so far [along] them at [x], and narrower where they would take up more than the [most]. */
    private fun gilt(words: String, x: Float, y: Float, size: Float, colors: List<Color> = Gold, edge: Color = Brown, weight: Int = 900, along: Float = 0.5f, most: Float = Float.MAX_VALUE, alpha: Float = 1f) = with(scope) {
        if (size < 2) return@with

        // Laid out as for text that moves, or its letters would keep to whole pixels at the size measured, unevenly at any other
        val style = TextStyle(fontSize = MEASURED.toSp(), fontWeight = FontWeight(weight), fontFamily = Lettering, textMotion = TextMotion.Animated)
        val layout = measurer.measure(words, style, softWrap = false, maxLines = 1)
        val grown = size / MEASURED
        val narrowed = minOf(1f, most / (layout.size.width * grown))
        // Centered as a canvas on the page centers it: by how far the font rises over its baseline and falls under it, shared out over an em
        val baseline = layout.firstBaseline
        val high = layout.getLineBottom(0)
        val middle = baseline - MEASURED * (2 * baseline - high) / (2 * high)
        val corner = Offset(-layout.size.width * along, -middle)
        // Shaded about where it is said to be, which the letters are a little under
        val shade = Brush.verticalGradient(colors, middle - MEASURED * 0.46f, middle + MEASURED * 0.34f)

        translate(x, y + size * 0.06f) {
            scale(grown * narrowed, grown, Offset.Zero) {
                drawText(layout, edge, corner, alpha, drawStyle = Stroke(MEASURED * 0.14f, join = StrokeJoin.Round))
                // Said outright, since a measured layout keeps the stroke it was last drawn with
                drawText(layout, shade, corner, alpha, drawStyle = Fill)
            }
        }
    }

    private fun letterAt(at: Int) = screen.reels[at % across].let { it.ring[(it.at + at / across) % it.ring.length] }

    /** What shows on the reels after so many [millis]. */
    private fun reels(stops: List<Int>, millis: Float) {
        val shown = screen.reels.flatMapIndexed { reel, (ring, at, from) ->
            val stop = stops.getOrElse(reel) { 0 }.toFloat()
            val goes = (stop / 1_000 * SPEED).roundToInt()
            val left = (stop - millis).coerceAtLeast(0f) / 1_000 * SPEED
            // It goes a little past and comes back
            val past = millis - stop
            val ahead = when {
                left >= goes -> goes.toFloat()
                left > 0 -> left
                past < BOUNCES -> -OVERSHOOTS * sin(PI.toFloat() * past / BOUNCES)
                else -> 0f
            }

            (0..down).mapNotNull { row ->
                val place = floor(ahead).toInt() + row
                // Nothing is past the last of those that were there before, and a reel that stops at once has none of those
                val letter = if (place >= goes && goes > 0) from.getOrNull(place - goes) else ring[(at + place).mod(ring.length)]

                letter?.let { it to Offset(look.left + look.cellWide * (reel + 0.5f), look.top + look.cellHigh * (place - ahead + 0.5f)) }
            }
        }

        // Those of the logo last, which are larger than their cells
        for (isLogo in listOf(false, true)) for ((letter, place) in shown) if ((letter == LOGO) == isLogo) symbol("$letter", place)
    }

    /** Water streams up a reel that is held for the chest that may come. */
    private fun stream(reel: Int, millis: Float) {
        val x = look.left + look.cellWide * reel
        val glow = Brush.horizontalGradient(0f to Color(0xCC8FF4FF), 0.12f to Color(0x882A9DFF), 0.5f to Color(0x441262FF), 0.88f to Color(0x882A9DFF), 1f to Color(0xCC8FF4FF), startX = x, endX = x + look.cellWide)

        scope.drawRect(glow, Offset(x, look.top), Size(look.cellWide, look.foot - look.top - 22), blendMode = BlendMode.Plus)
        for (drop in 0 until 46) {
            val seed = uneven(drop * 91.7)
            val across = uneven(drop * 37.3)
            val at = Offset(x + 14 + across * (look.cellWide - 28) + sin(millis / 200 + drop) * 5, look.foot - (millis * (0.55f + seed * 0.6f) + seed * 4_000) % (look.foot - look.top))

            scope.drawCircle(rgb(200, 245, 255, 0.25f + seed * 0.5f), 3 + seed * 8, at, blendMode = BlendMode.Plus)
        }
    }

    /** What leads to more lights up. */
    private fun lit(since: Float) {
        val beat = 0.5f + 0.5f * sin(since / 160)

        for (at in screen.lit) {
            val middle = middle(at)
            val glow = radial(middle, 20f, middle, 230f, 0f to rgb(255, 240, 140, 0.55f + 0.4f * beat), 1f to rgb(255, 190, 40, 0f))

            symbol("${letterAt(at)}", middle, 1.04f + 0.08f * beat)
            scope.drawRect(glow, middle - Offset(230f, 230f), Size(460f, 460f), blendMode = BlendMode.Plus)
        }
    }

    /** The star of light that a logo bursts in, so many cells across, which turns as it goes. */
    private fun star(at: Offset, size: Float, alpha: Float, millis: Float) {
        if (alpha < FAINT || size <= 0) return

        scope.translate(at.x, at.y) {
            rotate(degrees(millis / 1_600), Offset.Zero) {
                for (ray in 0 until 12) {
                    val long = look.cellHigh * size * if (ray % 2 == 1) 0.62f else 1f
                    val light = Brush.linearGradient(0f to rgb(255, 250, 210, alpha), 0.45f to rgb(255, 214, 80, alpha * 0.8f), 1f to rgb(255, 170, 20, 0f), start = Offset.Zero, end = Offset(0f, -long))

                    rotate(ray * 30f, Offset.Zero) { drawPath(outline(listOf(Offset(-look.cellHigh * 0.16f, 0f), Offset(0f, -long), Offset(look.cellHigh * 0.16f, 0f))), light, blendMode = BlendMode.Plus) }
                }

                val core = radial(Offset.Zero, 0f, Offset.Zero, look.cellHigh * 0.7f * size, 0f to rgb(255, 236, 140, alpha * 0.9f), 1f to rgb(255, 170, 30, 0f))
                drawRect(core, Offset(-look.cellHigh * size, -look.cellHigh * size), Size(2 * look.cellHigh * size, 2 * look.cellHigh * size), blendMode = BlendMode.Plus)
            }
        }
    }

    /** A white flash behind a logo, so far out in cells. */
    private fun flash(at: Offset, size: Float, alpha: Float) {
        if (alpha < FAINT) return

        val glow = radial(at, 0f, at, look.cellHigh * size, 0f to rgb(255, 255, 255, alpha), 0.55f to rgb(255, 252, 230, alpha * 0.8f), 1f to rgb(255, 240, 190, 0f))
        scope.drawRect(glow, at - Offset(look.cellHigh * size, look.cellHigh * size), Size(2 * look.cellHigh * size, 2 * look.cellHigh * size))
    }

    /** Bubbles too small to pick that drift up from where one burst. */
    private fun froth(at: Offset, since: Float) {
        for (drop in 0 until 9) {
            val seed = uneven(drop * 17.1 + at.x)
            val up = (since + seed * 900) % 900 / 900
            val place = Offset(at.x + (uneven(drop * 7.7 + at.y) - 0.5f) * look.cellWide * 1.4f, at.y + look.cellHigh * (0.5f - 1.3f * up))

            scope.drawCircle(rgb(255, 250, 220, 0.7f * (1 - up)), 5 + seed * 9, place, style = Stroke(3f))
        }
    }

    /** What turns wild from what [was] there, which is hot for a moment as it does. */
    private fun turned(at: Int, since: Float, was: String) {
        val done = (since / (WILDS / 3f)).coerceIn(0f, 1f)
        val hot = 1 - (since / WILDS).coerceIn(0f, 1f)
        val middle = middle(at)

        symbol(was, middle, alpha = 1 - done)
        symbol("WILD", middle, alpha = done)
        if (hot < FAINT) return

        symbol("WILD", middle, 1.02f, hot * done, isAdded = true)
        val glow = radial(middle, look.cellHigh * 0.2f, middle, look.cellHigh * 0.75f, 0f to rgb(255, 90, 20, 0f), 0.8f to rgb(255, 80, 10, 0.55f * hot), 1f to rgb(255, 60, 0, 0f))
        scope.drawRect(glow, middle - Offset(look.cellWide / 2, look.cellHigh / 2), Size(look.cellWide, look.cellHigh), blendMode = BlendMode.Plus)
    }

    /** Bubbles, big ones too, as they rise, are blown, burst and turn wild, or where [times] are null stand still. */
    private fun bubbles(times: Times?, millis: Float) {
        val (before, rose, blown, bursts, next, big) = screen.bubbles
        fun under(reel: Int) = Offset(middle(reel).x, look.top + look.cellHigh * (down + 0.5f) - PEEKS)
        if (times == null) {
            for (at in screen.wilds) symbol("WILD", middle(at))
            for (reel in next) symbol("BUBBLE", under(reel))
            return
        }

        val horn = screen.horn.let { Offset(look.left + look.cellWide * (it.across.toFloat() + 0.5f), look.top + look.cellHigh * (it.down.toFloat() + 0.5f)) }
        val isHurried = screen.isHurried
        val up = if (isHurried) 1f else eased(millis / RISES)
        val isWild = millis >= times.wild
        val since = millis - times.stood
        // Each logo that a bubble bursts over, and each under a big one that does
        val logos = bursts + big.bursts.flatMap { at -> cellsOfBig(at).filter { letterAt(it) == LOGO } }
        val isBursting = logos.isNotEmpty() && since >= 0 && !isWild
        // A bubble over a logo is gone as it bursts
        fun shows(at: Int, isBig: Boolean = false) = !(isBursting && at in if (isBig) big.bursts else bursts)

        // Those that were there are wild until they set off, and what goes off the top is seen a little longer
        for (at in before) {
            val place = middle(at) - Offset(0f, look.cellHigh * up)
            if (at < across) {
                if (!isHurried) symbol("BUBBLE", place, alpha = 1 - eased(millis / 1_500 - 0.2f))
            } else if (!isWild && shows(at - across)) {
                symbol("BUBBLE", place)
            }
            if (!isHurried && !isWild) symbol("WILD", place, alpha = 1 - eased(millis / 260))
        }
        // Big ones likewise, as a block
        for (at in big.before) {
            val place = middleOfBig(at) - Offset(0f, look.cellHigh * up)
            if (at < across) {
                if (!isHurried) bigBubble(place, 1 - eased(millis / 1_500 - 0.2f))
            } else if (!isWild && shows(at - across, isBig = true)) {
                bigBubble(place)
            }
            if (!isHurried && !isWild) for (cell in cellsOfBig(at)) symbol("WILD", middle(cell) - Offset(0f, look.cellHigh * up), alpha = 1 - eased(millis / 260))
        }
        for (reel in rose) {
            val at = (down - 1) * across + reel
            if (!isWild && shows(at)) symbol("BUBBLE", Offset(middle(reel).x, lerp(under(reel).y, middle(at).y, up)))
        }
        for (reel in next) symbol("BUBBLE", under(reel) + Offset(0f, 94 * (1 - eased(since / 500))), alpha = (since / 200).coerceIn(0f, 1f))

        // A big one swells at the horn, and then all leave it at once, over and down, each into its own place, as do those two cells wide after them
        val swelling = millis - BLOWS + BIG_BUBBLE
        if ((blown.isNotEmpty() || big.blown.isNotEmpty()) && !isHurried && swelling >= 0 && millis < BLOWS) symbol("BUBBLE", horn, lerp(0.29f, 1f, (swelling / GROWS).coerceAtMost(1f)))
        for ((index, flown) in (blown.map { it to false } + big.blown.map { it to true }).withIndex()) {
            val (at, isBig) = flown
            val done = if (isHurried) 1f else ((millis - BLOWS) / times.flights[index]).coerceIn(0f, 1f)
            if (done == 0f || isWild || !shows(at, isBig)) continue

            val by = eased(done)
            val bend = sin(by * PI.toFloat())
            val (x, y) = if (isBig) middleOfBig(at) else middle(at)
            val place = Offset(lerp(horn.x, x, by) + bend * 90, lerp(horn.y, y, by) - bend * 150 * (1 - y / 1_200))
            if (isBig) bigBubble(place) else symbol("BUBBLE", place)
        }

        if (isBursting) {
            val risenBig = big.before.map { it - across }.filter { it >= 0 }
            val settled = before.map { it - across } + rose.map { (down - 1) * across + it } + blown + (risenBig + big.blown).flatMap(::cellsOfBig)
            val spread = ((since - SPREADS.first) / (SPREADS.second - SPREADS.first)).coerceIn(0f, 1f)
            val lights = ((since - LIGHTS.first) / (LIGHTS.second - LIGHTS.first)).coerceIn(0f, 1f)
            for (at in logos) {
                val swells = curve(SWELLS, since)
                star(middle(at), curve(SHINES, since), curve(SHINES, since).coerceIn(0f, 1f), since)
                flash(middle(at), lerp(0.9f, 1.25f, ((since - FLASHES.first().first) / 400).coerceIn(0f, 1f)), curve(FLASHES, since))
                if (since > SPREADS.first) froth(middle(at), since)

                scope.translate(middle(at).x, middle(at).y) {
                    rotate(degrees(-0.12f * (swells - 1)), Offset.Zero) {
                        symbol("L", Offset.Zero, swells, 1 - lights)
                        symbol("LIT", Offset.Zero, swells, lights)
                    }
                }
            }
            // Each comes out of the nearest that burst, over what is under it
            if (spread > 0) {
                for (at in screen.wilds) {
                    if (at in settled || at in logos) continue

                    val to = middle(at)
                    val from = middle(logos.minBy { (middle(it) - to).getDistance() })
                    symbol("BUBBLE", lerp(from, to, 0.35f + 0.65f * eased(spread)), lerp(0.8f, 1f, spread), 0.15f + 0.85f * spread * spread)
                }
            }
        }
        if (isWild) for (at in screen.wilds) turned(at, millis - times.wild, if (at in logos) "LIT" else "BUBBLE")
    }

    /** A [line] that won, with a frame around all that is on it, and so much lit up, from 0 to 1. */
    private fun won(line: LineWin, beat: Float) {
        val cells = line.rows.take(line.count).mapIndexed { reel, row -> row.digitToInt() * across + reel }

        for (at in cells) {
            if (at in screen.wilds) continue

            val letter = if (letterAt(at) == LOGO) "LIT" else "${letterAt(at)}"
            symbol(letter, middle(at), 1 + 0.06f * beat)
            if (letter != "LIT") symbol(letter, middle(at), 1 + 0.06f * beat, 0.45f * beat, isAdded = true)
        }
        for (at in cells.asReversed()) symbol("FRAME", middle(at))
        for (at in cells) if (at in screen.wilds) symbol("WILD", middle(at), 1 + 0.05f * beat)
    }

    /** Coins come up from below and down again. */
    private fun coins(millis: Float, alpha: Float) {
        for (coin in 0 until 26) {
            fun seed(by: Int) = uneven(coin * 12.9898 + by * 78.233)
            val round = 1_500 + seed(1) * 900
            val flown = (millis + seed(2) * round) % round / round
            val size = 52 + seed(7) * 34
            val gold = radial(Offset(-size * 0.3f, -size * 0.3f), 0f, Offset.Zero, size, 0f to Color(0xFFFFF7B0), 0.5f to Color(0xFFFFD21F), 0.85f to Color(0xFFD98F00), 1f to Color(0xFF8A4D00))

            scope.withTransform({
                translate(look.wide / 2 + (seed(3) - 0.5f) * look.wide * 1.3f * flown + (seed(4) - 0.5f) * 300, 760 - 900 * (0.55f + seed(5)) * flown + 1_500 * flown * flown)
                rotate(degrees(seed(8) * 3 + millis / 700), Offset.Zero)
                scale(1f, 0.18f + 0.82f * abs(cos(millis / (70 + seed(6) * 60) + coin)), Offset.Zero)
            }) {
                drawCircle(gold, size, Offset.Zero, alpha)
                drawCircle(Color(0x99A86900), size * 0.76f, Offset.Zero, alpha, Stroke(5f))
            }
        }
    }

    private fun bigWin(times: Times, millis: Float) {
        val since = millis - times.pays
        val left = fading(times, millis)
        if (!times.isBig || since < 0 || left < FAINT) return

        val glow = radial(Offset(look.wide / 2, 760f), 0f, Offset(look.wide / 2, 700f), 900f, 0f to Color(0xCCFFB02A), 0.45f to Color(0x55FF7A00), 1f to Color(0x003A1200))
        scope.drawRect(glow, size = Size(look.wide, look.foot), alpha = left)
        coins(millis, left)

        val beat = 1 - 0.28f * abs(cos(since / 900 * PI.toFloat() / 2)).pow(6)
        val banner = listOf(Color(0xFFFFFEF0), Color(0xFFFFEF8A), Color(0xFFFFC400), Color(0xFFD98200))
        gilt(if (screen.pays >= 10 * screen.bet) "MASSIVE WIN!" else "HUGE WIN!", look.wide / 2, 400f, 330 * eased(since / 450) * beat, banner, Color(0xFF5A2A00), most = look.wide - 40, alpha = left)
        gilt(counted(times, millis).grouped, look.wide / 2, 740f, 270f, Won, Rust, alpha = left)
    }

    /** How much of what the spin pays has been counted. */
    private fun counted(times: Times, millis: Float) = (screen.pays * ((millis - times.pays) / maxOf(times.done - times.pays, 1)).coerceIn(0f, 1f)).roundToInt()

    /** Its player's [credits], what this spin or these free games have won, and what is bet, with the badge of the horn over them. */
    private fun meters(credits: Int, sum: Int, line: LineWin?) {
        val free = screen.free
        val ground = if (free == null) listOf(Color(0xFF2B1150), Color(0xFF0D0630)) else listOf(Color(0xFF5A3208), Color(0xFF241002))
        scope.drawRect(Brush.verticalGradient(ground, look.foot, look.high), Offset(0f, look.foot), Size(look.wide, look.high - look.foot))

        fun meter(words: String, value: String, x: Float, wide: Float, isWin: Boolean = false) {
            val corner = Offset(x, look.foot + 14)
            val box = Size(wide, look.high - look.foot - 28)

            scope.drawRoundRect(if (isWin) Color(0xFF0A1F63) else Color(0xFF07103A), corner, box, CornerRadius(16f))
            scope.drawRoundRect(if (isWin) Color(0xFFFFD23A) else Color(0xFFB98A2C), corner, box, CornerRadius(16f), Stroke(if (isWin) 6f else 4f))
            gilt(value, x + wide / 2, look.foot + 68, if (isWin) 104f else 80f, White, MeterInk, most = wide - 30)
            gilt(words, x + wide / 2, look.foot + 134, 42f, listOf(Color(0xFFFFE9A0), Color(0xFFFFD45A)), MeterInk, weight = 700, most = wide - 20)
        }

        val right = if (screen.bubbles.isBoosted) look.badgeAt.left + 12 else look.wide - 24
        meter("CREDIT", credits.grouped, 24f, 440f)
        meter(line?.let { "LINE ${it.line} PAYS ${it.pays.grouped}" } ?: "WIN", (screen.won + sum).grouped, 482f, right - 482 - 324, isWin = true)
        meter(if (free == null) "TOTAL BET" else "FREE GAMES", free?.let { "${it.played} of ${it.of}" } ?: screen.bet.grouped, right - 306, 306f)
        if (screen.bubbles.isBoosted) put(look.badge, look.badgeAt)
    }

    /** The reels after so many [millis], once they are at rest with the best line it won. */
    fun spun(millis: Float, isAtRest: Boolean) {
        val free = screen.free
        val times = screen.times
        val since = if (times == null) -1f else millis - times.wild
        val line = screen.lines.takeIf { since >= 0 && it.isNotEmpty() }?.let { it[if (isAtRest) 0 else (since / LINE).toInt() % it.size] }
        val sum = times?.let { counted(it, millis) } ?: 0

        put(if (free == null) look.paid else look.free, Rect(0f, 0f, look.wide, look.foot))
        scope.clipRect(look.window.left, look.window.top, look.window.right, look.window.bottom) {
            val near = if (times?.isBig == true && millis > times.pays) 1 + 0.07f * eased((millis - times.pays) / GOES) * fading(times, millis) else 1f

            scale(near, Offset(look.wide / 2, look.foot / 2)) {
                reels(times?.stops.orEmpty(), millis)
                if (times != null) {
                    for (reel in screen.held) {
                        val after = times.stops[reel - 1]
                        if (millis > after && millis < times.stops[reel]) stream(reel, millis)
                    }
                }
                if (since > 0) lit(if (isAtRest) 0f else since)
                bubbles(times, millis)
                if (line != null) won(line, if (isAtRest) 0f else sin(since / LINE % 1 * PI.toFloat()))
            }
        }
        if (times != null) bigWin(times, millis)

        // What leads to more is only added once that is over, as is what free games win
        meters(screen.credits + if (free != null || screen.lit.isNotEmpty()) 0 else sum, sum, line)

        if (free?.isOver == true) {
            val by = if (isAtRest) 1f else eased(millis / 450)

            scope.drawRect(Color(0xB03A1500), size = Size(look.wide, look.foot), alpha = by)
            gilt("FREE GAMES WON", look.wide / 2, 330f, 190 * by, most = look.wide - 80, alpha = by)
            gilt(screen.won.grouped, look.wide / 2, 590f, 300 * by, Won, Rust, alpha = by)
        }
    }

    /** The bubbles to pick, risen for so long, each of which hides free games, and what those picked hid, or once that is all, after so many [millis] what they all did. */
    fun picking(bonus: Bonus, picks: Picks, rise: Long, millis: Float) {
        val games = bonus.games

        put(look.sea, look.seaAt)
        if (bonus.isOver && millis > SHOWN) {
            val by = eased((millis - SHOWN) / OPENS)
            val wide = 1_500 * lerp(0.7f, 1f, by)
            val high = wide * 492 / 900

            put(look.mermaids, Rect(Offset((look.wide - wide) / 2, (look.high - high) / 2), Size(wide, high)), alpha = by)
            gilt("$games", look.wide / 2 - 4, look.high / 2, 205 * wide / 1_500, listOf(Color(0xFFFFE9A0), Color(0xFFFFB62E), Color(0xFFFF7A00)), Color(0xFF6A2500), alpha = by)
        } else {
            for ((bubble, place) in risen(look, rise, picks.gone)) symbol("PICK", place, 1.12f + 0.02f * sin(rise / 260f + bubble))
            if (!screen.isAside) {
                picks.told.forEachIndexed { at, told ->
                    if (told == null) return@forEachIndexed

                    val by = (picks.now - told.since) / SHOWN.toFloat()
                    if (by > 1) return@forEachIndexed

                    val (more, extra) = bonus.popped[at]
                    val words = if (extra > 0) listOf("+$extra", "EXTRA", if (extra > 1) "PICKS" else "PICK") else listOf("+$more", "FREE", if (more > 1) "GAMES" else "GAME")
                    words.forEachIndexed { row, word ->
                        gilt(word, told.place.x.coerceIn(200f, look.wide - 200), maxOf(told.place.y, 340f) - 110 * by + (row - 1) * 92, 96 * eased(by * 5), edge = if (extra > 0) Color(0xFF5B1A80) else Rust)
                    }
                }
            }
        }
        gilt("FREE GAMES: $games", 40f, 62f, 92f, edge = Rust, along = 0f)
        gilt("Pick ${minOf(bonus.popped.size + 1, bonus.picks)} of ${bonus.picks}", look.wide - 40, 62f, 92f, listOf(Color.White, Color(0xFFE8C8FF), Color(0xFFC88AFF)), Color(0xFF4A1A80), along = 1f)
    }
}
