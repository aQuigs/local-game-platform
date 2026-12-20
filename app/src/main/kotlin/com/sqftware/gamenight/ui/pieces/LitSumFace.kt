package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalResources
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.LitSum

// All of this is in `props.js` too

/** How tall a sign is at most, for its width, and how thick its frame is, for its height. */
private const val TALL = 0.25f
private const val EDGE = 0.07f

/** How large the bill is, for the width of the sign it takes away, how tall that is for its width, and how long its Whammy pulls each face. */
private const val BILL = 0.86f
private const val HIGH = 272 / 600f
private const val PULLS = 130

/** The faces on its sheet that it laughs with, over and over, and the one it is off with. */
private val Laughing = listOf(1, 2, 0)
private const val LEAVING = 2

private val bill = PictureSheet(R.drawable.whammybill, columns = 3)

private val Metal = listOf(Color(0xFFB9B2B4), Color(0xFF5B5557), Color(0xFF2B2829))
private val Unlit = Color(0xFF16331D)
private val Bulb = Color(0xFFFFF0B4)
private val Socket = Color(0xFF6B5A22)

/** [sum] after so many [millis] of its being taken, if it is. */
@Composable
internal fun LitSumFace(sum: LitSum, millis: () -> Float, modifier: Modifier) {
    val faces = bill.read(LocalResources.current)

    Canvas(modifier.clipToBounds()) {
        val sign = Size(size.width, minOf(size.height, size.width * TALL)).let { Rect(Offset(0f, (size.height - it.height) / 2), it) }
        val now = millis().toInt()

        sign(sign)
        if (!sum.isTaken || now < LitSum.COMES + LitSum.LAUGHS) bulbs(sum.shown, sign)
        if (sum.isTaken && now < sum.millis) {
            val wide = size.width * BILL
            val aside = when {
                now < LitSum.COMES -> now / LitSum.COMES.toFloat() - 1
                now < LitSum.COMES + LitSum.LAUGHS -> 0f
                else -> (now - LitSum.COMES - LitSum.LAUGHS) / LitSum.GOES.toFloat()
            }
            put(bill, faces, Rect(Offset(size.width / 2 + aside * (size.width + wide) / 2, size.height / 2) - Offset(wide, wide * HIGH) / 2f, Size(wide, wide * HIGH)), if (now < LitSum.COMES + LitSum.LAUGHS) Laughing[now / PULLS % Laughing.size] else LEAVING)
        }
    }
}

private fun DrawScope.sign(box: Rect) {
    val edge = box.height * EDGE

    drawRoundRect(Brush.verticalGradient(Metal, box.top, box.bottom), box.topLeft, box.size, CornerRadius(edge * 1.5f))
    drawRect(Unlit, box.topLeft + Offset(edge, edge), Size(box.width - 2 * edge, box.height - 2 * edge))
}

/** Each of [words] is as many bulbs across as [LitSum.BULBS] has it, with room for one between them. */
private fun DrawScope.bulbs(words: String, box: Rect) {
    val across = words.length * (LitSum.ACROSS + 1) - 1
    val step = minOf(box.width * 0.9f / across, box.height * 0.7f / LitSum.DOWN)
    val corner = box.center - Offset(across - 1f, LitSum.DOWN - 1f) * step / 2f

    words.forEachIndexed { index, letter ->
        LitSum.BULBS.getValue(letter).forEachIndexed { row, bulbs ->
            bulbs.forEachIndexed { column, bulb ->
                if (bulb != ' ') {
                    val at = corner + Offset((index * (LitSum.ACROSS + 1) + column).toFloat(), row.toFloat()) * step

                    drawCircle(Socket, step * 0.5f, at)
                    drawCircle(Bulb, step * 0.4f, at)
                }
            }
        }
    }
}
