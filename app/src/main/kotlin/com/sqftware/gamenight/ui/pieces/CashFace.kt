package com.sqftware.gamenight.ui.pieces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.ReelSpin
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

// All of this is in `cashface.js` too: a change to one is a change to both. Lengths are in pixels of a sharp film of a Cash Machine's glass, squared up, times in
// milliseconds, and places on a reel in its symbols

private const val CASH_WIDE = 1_160f
private const val CASH_HIGH = 586f

/** How many places of its ring a symbol takes up. */
private const val FINE = 4

/** Where the frames are drawn, and the middle of the window in each, the second of which is a shield with these corners about its own. */
private val FRAMES = Rect(Offset(25f, 8f), Size(1_110f, 444f))
private val WINDOWS = listOf(Offset(229.3f, 248f), Offset(580f, 248f), Offset(930.7f, 248f))
private val SHIELD = outline(
    listOf(
        -108 to -150, -112 to -146, -118 to -125, -132 to -111, -133 to -105, -118 to -75, -109 to -44, -104 to -10, -105 to 32, -115 to 76, -125 to 102, -138 to 126, -138 to 133, -110 to 152,
        -100 to 147, -8 to 166, 6 to 166, 94 to 147, 108 to 152, 133 to 137, 137 to 132, 137 to 128, 121 to 97, 111 to 69, 102 to 19, 102 to -7, 108 to -47, 118 to -79, 131 to -104, 131 to -110,
        115 to -128, 111 to -146, 102 to -152, 15 to -151, 0 to -162, -5 to -161, -16 to -151,
    ).map { (across, down) -> WINDOWS[1] + Offset(across.toFloat(), down.toFloat()) },
)
private val SHAPES = WINDOWS.mapIndexed { reel, middle -> if (reel == 1) SHIELD else Path().apply { addOval(Rect(middle.x - 129, middle.y - 154, middle.x + 129, middle.y + 154)) } }

/** What is in a column each of cashdigits.webp, so wide and high, with its middle so far down: as it looks in white, green and red light. */
private const val SYMBOLS = "125T0Z-"
private const val SYMBOL_WIDE = 320f
private const val SYMBOL_HIGH = 275f
private const val SYMBOL_MIDDLE = 122f

/** What red light makes of the colors of one that turns, off the same film. */
private val Turning = ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(0.69f, 0.53f, 0.56f, 1f) })

/** How far apart symbols are, how many go by in a second, how long a reel takes to set off, after which it is a blur, and how it springs as it stops. */
private const val SYMBOLS_APART = 249f
private const val SPEED = 12
private const val STARTS = 150f
private const val BLURS = 90
private const val SPRINGS = 130f

/** How long after a stop the lights go red, and after the last stop they are green again. */
private const val REDDENS = 1_180
private const val RED_ENDS = 550

/** What the paper on the reels is like from its top to its foot in each light, off a film that is not burnt out. */
private enum class CashLight(val row: Int, vararg colors: Long) {
    WHITE(0, 0xeca0d4, 0xcca0de, 0xa3b8e8, 0xbacbee, 0xc3d2f0, 0xc2d3f2, 0xc2d2f2, 0xc2d2f3, 0xc0d0ed, 0xbfd0ee, 0xc0d1ee, 0xc2d3ee, 0xbbd1ee, 0xaec7f1, 0x9fd2f9, 0x8ffaf8, 0x9cfcfa),
    GREEN(1, 0x93f23b, 0x27e935, 0x12cd2c, 0x06c125, 0x08b523, 0x0ea922, 0x0b9c20, 0x0e9020, 0x10851e, 0x138820, 0x159321, 0x119720, 0x129a20, 0x1ba620, 0x15e231, 0x22ff41, 0x26fe41),
    RED(2, 0xfff983, 0xfc7435, 0xff2d27, 0xff2924, 0xfc2624, 0xea2022, 0xd51d20, 0xb71b1e, 0xa6181b, 0xac1b1e, 0xbd1c20, 0xca1e20, 0xd0201f, 0xe4241f, 0xff7645, 0xfdddea, 0xfffaff),
    OFF(0, 0x2c383f, 0x35424a, 0x2c383f),
    ;

    val paper = Brush.verticalGradient(colors.map { Color(0xFF000000 or it) }, startY = WINDOWS[0].y - 152, endY = WINDOWS[0].y + 160)
}

private val digits = PictureSheet(R.drawable.cashdigits, SYMBOLS.length, 3)
private val frames = PictureSheet(R.drawable.cashframes)
private val redFrames = PictureSheet(R.drawable.cashframesred)
private val meters = PictureSheet(R.drawable.cashmeters)
private val numbers = PictureSheet(R.drawable.cashnumbers, 10)

/** Under the frames. Each digit of a number is a picture so wide and high with room around it, so far apart, back from where that ends. */
private val METERS = Rect(Offset(0f, 440f), Size(CASH_WIDE, 146f))
private val NUMBER = Size(56f, 76f)
private const val NUMBERS_APART = 32f
private const val NUMBERS_AT = 487f
private const val CREDITS_END = 368f
private const val PAID_END = 882f
private const val BET_END = 1_092f

internal val cashLook = MoneyLook(CASH_WIDE, CASH_HIGH, listOf(digits, frames, redFrames, meters, numbers)) { reels, millis ->
    val isRed = reels.isRed(millis)
    for (reel in WINDOWS.indices) reel(reels, reel, millis, isRed)

    put(if (isRed) redFrames else frames, FRAMES)
    put(meters, METERS)
    val paid = reels.counted(millis)
    number(reels.credits + paid, CREDITS_END)
    number(paid, PAID_END)
    number(reels.bet, BET_END)
}

/** From a while after the stop that led to a spin in red light until a while after that one, or for good where its reels are yet to go. */
private fun MoneyReels.isRed(millis: Float): Boolean {
    val at = spins.indexOfFirst { it.isRed }

    return at >= 0 && millis >= (if (at == 0) 0 else spins[at - 1].rests + REDDENS) && (millis < rests + RED_ENDS || spins[at].stops.all { it == ReelSpin.STANDS })
}

private fun FilmPen.reel(reels: MoneyReels, reel: Int, millis: Float, isRed: Boolean) {
    val (at, spin) = reels.under(millis)
    val stop = spin.stops[reel]
    val isTurning = millis < stop
    val end = spin.at[reel] / FINE.toFloat()
    val since = millis - spin.from
    // It goes by whole symbols, though not all the way around: those in sight as it sets off, from this one up, are so many further along its ring than where it stood
    var before = Int.MAX_VALUE
    var further = 0
    val place = when {
        isTurning -> {
            // It sets off a little slowly, and stops at once
            val apart = (if (at == 0) reels.from else reels.spins[at - 1].at)[reel] / FINE.toFloat() - end
            val long = (stop - spin.from).toFloat()
            further = (long * SPEED / 1_000 - 0.5f - apart).roundToInt()
            val goes = further + apart
            before = floor(end + goes).toInt() - 1
            val gone = if (since < STARTS) since * since / (2 * STARTS) else since - STARTS / 2

            end + goes * (1 - gone / (long - STARTS / 2))
        }
        millis - stop < SPRINGS && stop > 0 -> end - 0.035f * sin(PI.toFloat() * (millis - stop) / SPRINGS) * (1 - (millis - stop) / 200)
        else -> end
    }
    val light = when {
        reel >= reels.played -> CashLight.OFF
        isRed -> CashLight.RED
        reels.counts(spin, reel, millis) -> CashLight.GREEN
        else -> CashLight.WHITE
    }

    scope.clipPath(SHAPES[reel]) {
        drawPath(SHAPES[reel], light.paper)
        if (light == CashLight.OFF) {
            symbol(reel, '-', light.row, 0f, 0.16f)
        } else {
            val isBlurred = isTurning && since > BLURS
            val colorFilter = if (isBlurred && isRed) Turning else null
            val ghosts = if (isBlurred) listOf(0f to 0.62f, 0.09f to 0.4f, -0.09f to 0.4f) else listOf(0f to 1f)

            for ((ahead, alpha) in ghosts) {
                val middle = floor(place + ahead).toInt()
                for (each in middle - 1..middle + 2) symbol(reel, reels.letter(reel, (if (each >= before) each - further else each) * FINE), light.row, each - place - ahead, alpha, colorFilter)
            }
        }
    }
}

/** What a [letter] stands for, so many symbols [down] from the middle of a window. */
private fun FilmPen.symbol(reel: Int, letter: Char, row: Int, down: Float, alpha: Float, colorFilter: ColorFilter? = null) {
    val middle = WINDOWS[reel] + Offset(0f, down * SYMBOLS_APART)

    put(digits, Rect(middle - Offset(SYMBOL_WIDE / 2, SYMBOL_MIDDLE), Size(SYMBOL_WIDE, SYMBOL_HIGH)), SYMBOLS.indexOf(letter), row, alpha, colorFilter = colorFilter)
}

private fun FilmPen.number(number: Int, end: Float) = "$number".reversed().forEachIndexed { place, digit ->
    put(numbers, Rect(Offset(end - NUMBERS_APART * (place + 1) - 12, NUMBERS_AT), NUMBER), digit.digitToInt())
}
