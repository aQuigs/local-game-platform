package com.sqftware.gamenight.ui.pieces

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.MoneyReels.Companion.BLANK
import com.sqftware.gamenight.table.MoneyReels.Companion.GROWS_EVERY
import com.sqftware.gamenight.table.MoneyReels.Companion.ROWS
import com.sqftware.gamenight.table.MoneyReels.Companion.WORTHS
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.grouped
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

// All of this is in `greenface.js` too: a change to one is a change to both. Lengths are in pixels of a film of a Green Machine's screen, squared up, with its meters
// closer under its reels, and times in milliseconds

private const val GREEN_WIDE = 1_840f
private const val GREEN_HIGH = 944f

/** The middle of the first cell, how far it is to the next across and down, and how wide one is. */
private val FIRST = Offset(291f, 224f)
private const val ACROSS = 315f
private const val DOWN = 212f
private const val CELL = 294f

/** What each picture of greenbills.webp is of, along its rows, and how large they are. */
private const val BILLS = "125TWFHDM"
private const val BILLS_ACROSS = 3
private val BILL = Size(240f, 120f)

/** How many cells of a reel go by in a second: half of one each time the machine draws its screen. */
private const val SPEED = 30

/** How long a bill takes to grow and go back, and by how much it does. */
private const val GROWS_FOR = 750
private const val GROWS = 0.32f

/** What a reel that is not played is dimmed by. */
private val Dim = Color(0xFF7F9A80)

private val screen = PictureSheet(R.drawable.greenscreen)
private val cell = PictureSheet(R.drawable.greencell)
private val bills = PictureSheet(R.drawable.greenbills, BILLS_ACROSS, 3)

/** The line of the meters, where each of them is along it, and the end of what the machine says over that. */
private const val METERS = 906f
private val AT = listOf(325f, 900f, 1_150f, 1_500f)
private val SAYS = Offset(1_618f, 800f)

/** A [bill] on a reel, so many rows down. */
private class Bill(val reel: Int, val row: Int, val bill: Char)

internal val greenLook = MoneyLook(GREEN_WIDE, GREEN_HIGH, listOf(screen, cell, bills)) { reels, millis ->
    put(screen, Rect(0f, 0f, GREEN_WIDE, GREEN_HIGH))
    val growing = reels.growing(millis)
    for (reel in reels.from.indices) reel(reels, reel, millis, growing?.first)

    growing?.let { (bill, beat) ->
        val middle = FIRST + Offset(ACROSS * bill.reel, DOWN * bill.row)
        // A light goes over its paper as it does
        scope.drawRect(Brush.radialGradient(0f to Color.White.copy(alpha = 0.7f * beat), 1f to Color.White.copy(alpha = 0f), center = middle, radius = 130f), middle - Offset(CELL, DOWN) / 2f, Size(CELL, DOWN))
        bill(bill.bill, middle, 1 + GROWS * beat)
    }

    val paid = reels.counted(millis)
    val meters = listOf("${(reels.credits + paid).dollars}.00", "${reels.played}", "${reels.bet}", paid.grouped)
    for ((at, words) in AT zip meters) words(words, Offset(at, METERS), 44f, along = 0.5f)
    words(reels.says(millis), SAYS, 36f, along = 1f, FontFamily.Monospace)
}

private fun MoneyReels.says(millis: Float) = when {
    spins.isEmpty() -> "Play $played ${if (played == 1) "Credit" else "Credits"}"
    millis < done -> ""
    else -> "Game Over"
}

/** The bill that grows by then, if any, the largest first, and how far it has, from 0 to 1. */
private fun MoneyReels.growing(at: Float): Pair<Bill, Float>? {
    val since = at - rests
    if (since < 0 || at >= millis || since % GROWS_EVERY > GROWS_FOR) return null

    val all = spins.last().at.take(played).flatMapIndexed { reel, at -> column(reel, at).mapIndexed { row, bill -> Bill(reel, row, bill) } }.filter { it.bill != BLANK }.sortedByDescending { WORTHS.getValue(it.bill) }

    return all[(since / GROWS_EVERY).toInt() % all.size] to sin(PI.toFloat() * (since % GROWS_EVERY) / GROWS_FOR)
}

private fun FilmPen.reel(reels: MoneyReels, reel: Int, millis: Float, growing: Bill?) {
    val (_, spin) = reels.under(millis)
    val stop = spin.stops[reel].coerceAtLeast(0)
    val goes = (stop * SPEED / 1_000f).roundToInt()
    // Half a cell at a time, as the machine itself draws it
    val ahead = minOf(ceil((stop - millis).coerceAtLeast(0f) * SPEED / 500) / 2, goes.toFloat())
    val x = FIRST.x + ACROSS * reel
    val top = FIRST.y - DOWN / 2

    scope.clipRect(x - CELL / 2 - 1, top, x + CELL / 2 + 1, top + DOWN * ROWS) {
        // What a phone shows while they spin is two of its places at once, as in the films
        for ((by, alpha) in if (ahead > 0 && ahead < goes) listOf(0f to 1f, 0.5f to 0.36f) else listOf(0f to 1f)) {
            val place = ahead + by

            for (row in -1..ROWS) {
                val at = floor(place).toInt() + row
                val y = FIRST.y + DOWN * (at - place)
                val bill = reels.letter(reel, if (at < goes) spin.at[reel] + at else reels.from[reel] + at - goes)

                put(cell, Rect(Offset(x - CELL / 2, y - DOWN / 2), Size(CELL, DOWN + 0.5f)), alpha = alpha)
                if (bill != BLANK && !(growing?.reel == reel && growing.row == at)) bill(bill, Offset(x, y), alpha = alpha)
            }
        }
        if (reel >= reels.played) drawRect(Dim, Offset(x - CELL / 2 - 1, top), Size(CELL + 2, DOWN * ROWS), blendMode = BlendMode.Multiply)
    }
}

private fun FilmPen.bill(bill: Char, middle: Offset, size: Float = 1f, alpha: Float = 1f) {
    val at = BILLS.indexOf(bill)
    val half = Offset(BILL.width, BILL.height) * (size / 2)

    put(bills, Rect(middle - half, middle + half), at % BILLS_ACROSS, at / BILLS_ACROSS, alpha, BlendMode.Multiply)
}

/** White words about the middle of a line at [at], so far [along] them. */
private fun FilmPen.words(words: String, at: Offset, size: Float, along: Float, family: FontFamily = Lettering) = with(scope) {
    val (layout, middle) = measured(words, TextStyle(color = Color.White, fontWeight = FontWeight.Black, fontFamily = family), along)

    scale(size / MEASURED, at) { drawText(layout, topLeft = at - middle) }
}
