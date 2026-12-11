package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Timer
import kotlinx.coroutines.delay

private const val TICK_MILLIS = 250L

private const val WIDE = 14f
private const val HIGH = 61f

/** How wide a sand timer is, for its height. */
internal const val SAND_ASPECT = WIDE / HIGH

private val Sand = Color(0xFFEDE6D8)
private val Glass = Color(0x40BFE6F2)

/** With so much of its sand yet to run through as there is time left, and [caps] of that color. */
@Composable
internal fun SandTimer(timer: Timer?, caps: Color, modifier: Modifier) {
    // All of it has run through one that has not been turned over
    val left by produceState(initialValue = 0f, timer) {
        do {
            val seconds = timer?.run { -end.elapsedNow() / lasts }?.toFloat() ?: 0f
            value = seconds.coerceIn(0f, 1f)
            delay(TICK_MILLIS)
        } while (seconds > 0)
    }
    val seconds = timer?.let { (it.lasts * left.toDouble()).inWholeSeconds } ?: 0
    val read = stringResource(R.string.time_left, seconds / 60, seconds % 60)

    Box(modifier.clearAndSetSemantics { contentDescription = read }.drawBehind { scale(size.width / WIDE, Offset.Zero) { sandTimer(left, caps) } })
}

/** The outline of the glass. */
private val Bulbs by lazy { PathParser().parsePathString("M3 5H11C11 22 10 26 7.4 30.5C10 35 11 39 11 56H3C3 39 4 35 6.6 30.5C4 26 3 22 3 5Z").toPath() }

private fun DrawScope.sandTimer(left: Float, caps: Color) {
    drawRect(Glass, Offset(2f, 4f), Size(10f, 53f))
    drawPath(Bulbs, Color(0x59FFFFFF))
    clipPath(Bulbs) {
        drawRect(Sand, Offset(0f, 30.5f - 20 * left), Size(WIDE, 20 * left))
        drawRect(Sand, Offset(0f, 56f - 20 * (1 - left)), Size(WIDE, 20f))
        if (left > 0) drawLine(Sand, Offset(7f, 30f), Offset(7f, 56f), 0.6f)
    }
    for (cap in listOf(0f, 57f)) drawRoundRect(caps, Offset(0f, cap), Size(WIDE, 4f), CornerRadius(1f))
}
