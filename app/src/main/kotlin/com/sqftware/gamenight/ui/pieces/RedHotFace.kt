package com.sqftware.gamenight.ui.pieces

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.MoneyReels.Companion.BONUS
import com.sqftware.gamenight.table.MoneyReels.Companion.LINE_EVERY
import com.sqftware.gamenight.table.MoneyReels.Companion.ROWS
import com.sqftware.gamenight.table.MoneyReels.Companion.WILD
import com.sqftware.gamenight.table.ReelSpin
import com.sqftware.gamenight.table.SlotScreen.LineWin
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.grouped
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

// All of this is in `redhotface.js` too: a change to one is a change to both. Lengths are in pixels of a film of the machine's screen, squared up, or on its reels of IGT's
// pictures of those, and times in milliseconds

private const val RED_WIDE = 1_920f
private const val RED_HIGH = 1_200f

/** Where the reels are, how much larger than in IGT's pictures, how large all of them are, how wide each is and how far apart, and how high a place on it. */
private val REELS_AT = Offset(79f, 190f)
private const val LARGER = 1.1f
private val REELS = Size(1_602f, 624f)
private const val REEL = 500f
private const val APART = 552f
private const val CELL = 156f

/** How many places go by in a second, how long a reel takes to settle once it stops and by how much, and how long a bonus that lands is lively. */
private const val SPEED = 21
private const val SETTLES = 200
private const val OVERSHOOTS = 0.13f
private const val LANDS = 900

/** How long after it is won the fire of the free games comes, and how long that takes. */
private const val COMES = 1_600
private const val COMES_FOR = 500

/** In a free game, how long after its reels set off the fire turns to its color, how long that takes, and when how much it pays bursts out. */
private const val TURNS = 500
private const val TURNS_FOR = 650
private const val BURSTS = 150

/** How long a picture of anything that burns lasts, and how many a burst has, the last of which are over and over. */
private const val FRAME = 66
private const val BURST = 24
private const val BURNS = 12

/** Colors what is in shades of gray from the color of its edges, [dark], to that of its middle, [light]. */
private fun heat(dark: Color, light: Color) = ColorFilter.lighting(Color(light.red - dark.red, light.green - dark.green, light.blue - dark.blue), dark)

/** The colors of a free game: of the [fire] around the reels, as in films of the machine in casinos, of the [burst], and of the [panel] from its [flames] down. */
private class FreeLook(val fire: ColorFilter, val burst: ColorFilter, val panel: List<Color>) {
    val flames = heat(Color.Black, panel.first())
}

/** By how many times as much it pays. */
private val LOOKS = mapOf(
    2 to FreeLook(heat(Color(0xFF0A5C78), Color(0xFF4FE6EE)), heat(Color(0xFF00CFDE), Color.White), listOf(Color(0xFF38DCD6), Color(0xFF96F8F0))),
    3 to FreeLook(heat(Color(0xFF1A6A10), Color(0xFF3CF024)), heat(Color(0xFF00DA00), Color(0xFFF8FF7B)), listOf(Color(0xFF2FD42A), Color(0xFFB8F84C))),
    4 to FreeLook(heat(Color(0xFFEC8C1E), Color(0xFFFFFA5C)), heat(Color(0xFFFAD509), Color(0xFFFFFF95)), listOf(Color(0xFFFFC23A), Color(0xFFFFF486))),
    5 to FreeLook(heat(Color(0xFFC01A10), Color(0xFFFF6E30)), heat(Color(0xFFE74900), Color(0xFFFFCF35)), listOf(Color(0xFFFF5A2A), Color(0xFFFFAC68))),
    6 to FreeLook(heat(Color(0xFF70106A), Color(0xFFF81CC0)), heat(Color(0xFFE70055), Color(0xFFFFBB55)), listOf(Color(0xFFD414B8), Color(0xFFFF4EA4))),
    7 to FreeLook(heat(Color(0xFF6A0400), Color(0xFFF22016)), heat(Color(0xFFDA0001), Color(0xFFFFD606)), listOf(Color(0xFFF0201C), Color(0xFFFF3A22))),
)

/** Twice as light, for all colors at once. */
private val Lighter = ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(2f, 2f, 2f, 1f) })

/** Where the fire is around the reels, and where the flames along its top are again over the panel, down to where that only glows. */
private val FIRE_AT = box(-146.5f, -43.2f, 2_201f, 1_043f)
private val FLAMES_AT = box(-90f, 914f, 2_100f, 653f)
private const val GLOWS = 1_046f
private const val GLOWS_TO = 1_188f
private val PANEL = box(0f, 900f, RED_WIDE, 300f)
private val BURNING_PANEL = box(0f, 896f, RED_WIDE, 300f)
private val FLAMING = box(0f, 896f, RED_WIDE, 168f)
private val GLOWING = box(0f, GLOWS, RED_WIDE, 150f)
private val BURST_AT = box(505f, 764f, 1_030f, 713f)

private const val ORDER = "T321bw*"

/** What it says over the reels, in the order of redhotheads.webp. */
private enum class Banner { PAID, FREE, WON, MORE }
private val SAYS_AT = box(500f, 0f, 1_400f, 150f)
private val OVER = box(REELS_AT.x + 8, REELS_AT.y + 6, REELS.width * LARGER - 16, REELS.height * LARGER - 12)

private val RedGold = listOf(Color(0xFFFFF6A8), Color(0xFFFFD21F), Color(0xFFF79A10), Color(0xFFE8640A))
private val RedGoldEdge = Color(0xFF5C1600)
private val PlainWhite = listOf(Color.White, Color.White)
private val Lit = listOf(Color(0xFFFF4A3A), Color(0xFFFF4A3A))
private val Unlit = Color(0xFF070205)

private val glass = PictureSheet(R.drawable.redhotglass)
private val logo = PictureSheet(R.drawable.redhotlogo)
private val symbols = PictureSheet(R.drawable.redhotsymbols, ORDER.length)
private val panel = PictureSheet(R.drawable.redhotpanel, 1, 2)
private val heads = PictureSheet(R.drawable.redhotheads, 1, Banner.entries.size)
private val sign = PictureSheet(R.drawable.redhotsign)
private val turns = PictureSheet(R.drawable.redhotturns, 12, 5)
private val wild = PictureSheet(R.drawable.redhotwild, 8, 2)
private val bonus = PictureSheet(R.drawable.redhotbonus, 9, 3)
private val blaze = PictureSheet(R.drawable.redhotblaze, 6, 2)
private val ribbon = PictureSheet(R.drawable.redhotribbon)
private val ring = PictureSheet(R.drawable.redhotring, 11, 2)
private val fires = PictureSheet(R.drawable.redhotfire, 4, 3)
private val spitfire = PictureSheet(R.drawable.redhotburst, 8, 3)
private val times = PictureSheet(R.drawable.redhottimes, 3, 2)
private val colors = PictureSheet(R.drawable.redhotcolors)

private fun box(x: Float, y: Float, wide: Float, high: Float) = Rect(Offset(x, y), Size(wide, high))

/** The outline of the panel so far within its edge, with a step up in the middle of it. */
private fun outline(inset: Float) = Path().apply {
    val left = 14 + inset
    val right = 1_906 - inset
    val top = 940 + inset
    val foot = 1_188 - inset
    val step = 906 + inset
    val corner = 26f

    moveTo(left + corner, top)
    for ((x, y) in listOf(690f to top, 716f to step, 1_164f to step, 1_190f to top, right - corner to top)) lineTo(x, y)
    quadraticTo(right - corner, top + corner, right, top + corner)
    lineTo(right, foot - corner)
    quadraticTo(right - corner, foot - corner, right - corner, foot)
    lineTo(left + corner, foot)
    quadraticTo(left + corner, foot - corner, left, foot - corner)
    lineTo(left, top + corner)
    quadraticTo(left + corner, top + corner, left + corner, top)
    close()
}

private val EDGE = outline(0f)
private val LINES = listOf(Triple(outline(4f), 9f, Color(0xFFFF2A22)), Triple(outline(12f), 5f, Color(0xFF39C8F0)))

/**
 * The fire of a free game that pays so many [times] as much: how much it shows, how far it has [turned] to the color of that, and for how long that has been bursting out, if at all, or for good
 * once it only burns on, as in one whose reels were stopped.
 */
private class Fire(val times: Int, val alpha: Float = 1f, val turned: Float = 0f, val burst: Float = -1f) {
    // Whatever another device says that it pays
    val look get() = LOOKS[times] ?: LOOKS.getValue(2)
}

private fun MoneyReels.fire(millis: Float): Fire? {
    val free = free

    return when {
        free == null || free.isOver && millis.isInfinite() -> null
        free.isOver -> Fire(free.times)
        free.played == 0 -> if (millis > COMES) Fire(free.times, alpha = minOf((millis - COMES) / COMES_FOR, 1f)) else null
        else -> (if (rests > 0) millis - spins[0].from else Float.POSITIVE_INFINITY).let { Fire(free.times, turned = ((it - TURNS) / TURNS_FOR).coerceIn(0f, 1f), burst = it - BURSTS) }
    }
}

/** A symbol of [which] is seen more than the reel that it is on, as its left and middle are at a place on the reels, [since] so long. */
private class Lively(val which: Char, val at: Offset, val since: Float)

/** A line that won, as it is shown, [since] so long, or null where nothing on it moves. */
private class Shown(val win: LineWin, val since: Float?)

private fun MoneyReels.shown(millis: Float): Shown? {
    val since = millis - rests - waits

    return when {
        since < 0 || lines.isEmpty() -> null
        millis.isInfinite() -> Shown(lines.first(), null)
        else -> Shown(lines[(since / LINE_EVERY).toInt() % lines.size], since % LINE_EVERY)
    }
}

internal val redHotLook = MoneyLook(
    RED_WIDE,
    RED_HIGH,
    listOf(glass, logo, symbols, panel, heads, sign, turns, wild, bonus, blaze, ribbon, ring, fires, spitfire, times, colors),
) { reels, millis ->
    val free = reels.free
    val shown = reels.shown(millis)
    val fire = reels.fire(millis)
    val lively = mutableListOf<Lively>()

    onReels {
        scope.clipRect(0f, 0f, REELS.width, REELS.height) {
            drawRect(Color.White, size = REELS)
            for (reel in reels.from.indices) lively += reel(reels, reel, millis, shown)
        }
    }
    put(glass, box(0f, 0f, RED_WIDE, RED_HIGH))
    onReels {
        if (shown != null) across(shown.win.rows)
        lively.forEach { lively(it) }
        awaited(reels, millis)
    }

    if (fire != null) burns(FIRE_AT, fire.turned, { fire(FIRE_AT, fire.look.fire) }) { inEveryColor(FIRE_AT, fire.alpha) }
    put(logo, box(6f, 2f, 418f, 250f))
    put(heads, SAYS_AT, row = reels.banner(millis, fire != null).ordinal)
    panel(reels, millis, fire, shown?.win)

    if (free?.played == 0 && millis.isInfinite()) put(sign, OVER)
    if (free?.isOver == true && millis.isFinite()) {
        scope.drawRoundRect(Color(0x9E040218), OVER.topLeft, OVER.size, CornerRadius(20f))
        gilt(reels.counted(millis).grouped, RED_WIDE / 2, OVER.center.y, 440f, RedGold, RedGoldEdge, most = 1_700f)
    }
}

/** Has this drawn on the reels, in what IGT's pictures of them are measured in. */
private fun FilmPen.onReels(paint: () -> Unit) = scope.withTransform({
    translate(REELS_AT.x, REELS_AT.y)
    scale(LARGER, LARGER, Offset.Zero)
}) { paint() }

private fun MoneyReels.banner(millis: Float, isBurning: Boolean): Banner {
    val free = free

    return when {
        isTelling && free?.played != 0 -> Banner.MORE
        free?.played == 0 || free == null && isBonus && millis >= rests + waits -> Banner.WON
        else -> if (isBurning) Banner.FREE else Banner.PAID
    }
}

private fun FilmPen.symbol(which: Char, at: Offset, alpha: Float = 1f) {
    if (which in ORDER) put(symbols, place(at), column = ORDER.indexOf(which), alpha = alpha)
}

/** Where a symbol is drawn whose left and middle are [at] a place, which is two cells high. */
private fun place(at: Offset) = box(at.x, at.y - CELL, REEL, CELL * 2)

/** Draws what shows on a reel, but for what is lively, which goes over its glass. */
private fun FilmPen.reel(reels: MoneyReels, reel: Int, millis: Float, shown: Shown?): List<Lively> {
    val (_, spin) = reels.under(millis)
    val stop = spin.stops[reel]
    val isTurned = stop != ReelSpin.STANDS
    val goes = if (isTurned) ((stop - spin.from) * SPEED / 1_000f).roundToInt() else 0
    val past = if (isTurned) millis - stop else Float.POSITIVE_INFINITY
    val ahead = when {
        past < 0 -> goes * minOf(-past / (stop - spin.from), 1f)
        // It settles as it stops
        past < SETTLES -> -OVERSHOOTS * sin(past / SETTLES * 2 * PI.toFloat()) * (1 - past / SETTLES)
        else -> 0f
    }
    val isTelling = reels.isTelling && millis.isFinite()

    return (-2..5).mapNotNull { row ->
        val at = floor(ahead).toInt() + row
        val place = Offset(APART * reel, CELL * (at - ahead + 1))
        val which = if (at < goes) reels.letter(reel, spin.at[reel] + at) else reels.letter(reel, reels.from[reel] + at - goes)
        val isSeen = at in 0 until ROWS && past >= 0

        when {
            isSeen && which == BONUS && (isTelling || past < LANDS) -> Lively(which, place, if (isTelling) millis else past)
            isSeen && shown?.since != null && shown.win.rows[reel].digitToInt() == at && which in ORDER -> Lively(which, place, shown.since)
            else -> {
                if (ahead > 0.6f && ahead < goes) for (by in listOf(-0.34f, 0f, 0.34f)) symbol(which, place + Offset(0f, by * CELL), alpha = 0.42f) else symbol(which, place)
                null
            }
        }
    }
}

/** One that wins turns in its fire, and a bonus splashes. */
private fun FilmPen.lively(it: Lively) {
    val frame = (it.since / FRAME).toInt()
    val isRed = it.which in "321"

    when (it.which) {
        WILD -> nth(wild, box(it.at.x - 125, it.at.y - 234, 750f, 468f), minOf(frame, 15))
        BONUS -> nth(bonus, box(it.at.x, it.at.y - CELL, 625f, 391f), frame)
        else -> {
            if (isRed) nth(blaze, place(it.at), frame)
            put(turns, place(it.at), minOf((it.since / 60).toInt(), 11), ORDER.indexOf(it.which) - 1)
            if (isRed) put(ribbon, place(it.at))
        }
    }
}

/** One of its five lines, across the glass. */
private fun FilmPen.across(rows: String) {
    fun y(row: Char) = CELL * (row.digitToInt() + 1)
    val path = Path().apply {
        moveTo(-20f, y(rows.first()))
        rows.forEachIndexed { reel, row -> lineTo(APART * reel + REEL / 2, y(row)) }
        lineTo(REELS.width + 20, y(rows.last()))
    }

    for ((width, color) in listOf(13f to Color(0xFF050A3C), 7f to Color(0xFF4F8DFF), 2.5f to Color(0xFFD8E8FF))) scope.drawPath(path, color, style = Stroke(width, join = StrokeJoin.Round))
}

/** A ring of fire around the last reel while it is awaited behind two bonuses. */
private fun FilmPen.awaited(reels: MoneyReels, millis: Float) {
    val stops = reels.under(millis).value.stops

    if (reels.isHeld && millis > stops[1] + SETTLES && millis < stops[2]) nth(ring, box(APART * 2 - 70, -78f, 645f, 765f), (millis / FRAME).toInt())
}

/** The fire as it is now, [at] a place. */
private fun FilmPen.fire(at: Rect, colored: ColorFilter, blendMode: BlendMode = BlendMode.SrcOver) = nth(fires, at, (now / FRAME).toInt(), blendMode = blendMode, colorFilter = colored)

/** All colors at once, which move down over a [box], over and over, each time a little over the last for no seam to show. */
private fun FilmPen.everyColor(box: Rect) {
    val tall = box.height * 0.8f
    val by = now / 1_000 * box.height * 0.55f % tall

    for (top in listOf(by - tall, by, by + tall)) put(colors, box(box.left, box.top + top, box.width, tall + 6))
}

/** The fire [at] a place, or only what of it is [within] another, in every color at once. */
private fun FilmPen.inEveryColor(at: Rect, alpha: Float = 1f, within: Rect = at) {
    // Not up to its edge, where the colors would show through
    val shown = at.deflate(3f).intersect(within)

    scope.clipRect(shown.left, shown.top, shown.right, shown.bottom) {
        with(drawContext.canvas) {
            saveLayer(shown, Paint().apply { this.alpha = alpha })
            everyColor(at)
            fire(at, Lighter, BlendMode.Modulate)
            restore()
        }
    }
}

/** What burns in a [box]: in its own color as far up as that has [risen], and above that in every color. */
private fun FilmPen.burns(box: Rect, risen: Float, inItsOwn: () -> Unit, inEvery: () -> Unit) {
    val from = box.bottom - box.height * risen

    if (risen < 1) scope.clipRect(box.left, box.top, box.right, from) { inEvery() }
    if (risen > 0) scope.clipRect(box.left, from, box.right, box.bottom) { inItsOwn() }
}

/** What the machine says on its panel. */
private fun MoneyReels.says(millis: Float): String {
    val free = free

    return when {
        free?.isOver == true -> "GAME OVER"
        free?.played == 0 -> if (millis.isFinite()) "BONUS TRIGGERED!" else "PRESS START"
        free != null -> "FREE GAME ${free.played} OF ${free.of}"
        spins.isEmpty() -> "PLAY $bet CREDITS"
        millis < rests + waits -> "GOOD LUCK!"
        else -> if (isBonus) "BONUS TRIGGERED!" else "GAME OVER"
    }
}

/** The panel under the reels, on [fire] in a free game, with how much that pays bursting out of it. */
private fun FilmPen.panel(reels: MoneyReels, millis: Float, fire: Fire?, line: LineWin?) {
    if (fire != null) burningPanel(fire)
    put(panel, PANEL, row = if (fire == null) 0 else 1)

    val free = reels.free
    val paid = reels.counted(millis)
    val isOver = free?.isOver == true
    val isPaid = if (free == null) !reels.isBonus else isOver && millis.isInfinite()

    listOf(5, reels.bet / 5, reels.bet).forEachIndexed { at, much -> gilt("$much", 150f + 190 * at, 1_047f, 50f, Lit, Unlit) }
    gilt((reels.credits + if (isPaid) paid else 0).dollars, 1_330f, 1_047f, 50f, Lit, Unlit, most = 232f)
    gilt(reels.says(millis), 340f, 1_132f, 54f, PlainWhite, Color.Black, most = 610f, isSlanted = true)
    gilt((if (isOver) reels.pays else reels.won + paid).grouped, 1_682f, 1_088f, 132f, RedGold, RedGoldEdge, most = 360f)
    if (reels.pays > 0 && reels.spins.isNotEmpty() && millis >= reels.rests + reels.waits) {
        listOfNotNull("GAME PAYS ${reels.pays.grouped}", line?.let { "LINE ${it.line} PAYS ${it.pays.grouped}" }).forEachIndexed { row, words -> gilt(words, 1_330f, 1_108f + 40 * row, 34f, PlainWhite, Color.Black, most = 270f) }
    }
}

private fun FilmPen.burningPanel(fire: Fire) {
    scope.clipPath(EDGE) {
        drawRect(Color(0xFF3A0A78), PANEL.topLeft, PANEL.size)
        burns(
            BURNING_PANEL,
            minOf(fire.turned * 2, 1f),
            {
                drawRect(Brush.verticalGradient(fire.look.panel, GLOWS, GLOWS_TO), GLOWING.topLeft, GLOWING.size)
                clipRect(FLAMING.left, FLAMING.top, FLAMING.right, FLAMING.bottom) { fire(FLAMES_AT, fire.look.flames) }
            },
        ) {
            clipRect(GLOWING.left, GLOWING.top, GLOWING.right, GLOWING.bottom) { everyColor(BURNING_PANEL) }
            inEveryColor(FLAMES_AT, within = FLAMING)
        }
    }
    for ((path, width, color) in LINES) scope.drawPath(path, color, style = Stroke(width))

    if (fire.burst < 0) return
    val frame = (fire.burst / FRAME).toInt()
    // The number bursts out with it
    val out = ((fire.burst - 120) / 380).coerceIn(0f, 1f)
    val size = if (out < 1) out * (1 + 0.35f * sin(out * PI.toFloat())) else 1 + 0.025f * sin(now / 160)
    nth(spitfire, BURST_AT, if (frame < BURST) frame else BURNS + (now / FRAME).toInt() % BURNS, colorFilter = fire.look.burst)
    nth(times, box(944 - 268 * size, 1_048 - 145 * size, 536 * size, 290 * size), fire.times - 2)
}
