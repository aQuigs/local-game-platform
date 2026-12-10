package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** How far spots are from the middle of theirs, and how large, for its width. More than a die has lie farther out and are smaller. */
private const val SPREAD = 0.26f
private const val SPOT = 0.095f
private const val MANY = 6
private const val MANY_SPREAD = 0.3f
private const val MANY_SPOT = 0.072f

/** A piece of the host's set of dice, or of dominoes to match, with what [draw] puts on it. */
@Composable
internal fun SpottedPiece(width: Dp, look: PieceLook, modifier: Modifier, said: String?, dimmed: Boolean, draw: DrawScope.() -> Unit, content: @Composable () -> Unit = {}) {
    val colors = LocalTableColors.current
    val shape = RoundedCornerShape(width * look.corner)

    Box(
        modifier
            .size(width, width * look.aspect)
            .clip(shape)
            .background(Brush.linearGradient(listOf(colors.dice.light, colors.dice.dark)))
            .border(width * 0.03f, colors.dice.edge, shape)
            .drawBehind(draw)
            .clearAndSetSemantics { if (said != null) contentDescription = said },
        Alignment.Center,
    ) {
        content()
        if (dimmed) {
            Box(Modifier.fillMaxSize().background(colors.dimmed))
        }
    }
}

internal fun DrawScope.drawSpots(count: Int, middle: Offset, color: Color) =
    spots(count).forEach { drawCircle(color, size.width * if (count > MANY) MANY_SPOT else SPOT, middle + it * (size.width * if (count > MANY) MANY_SPREAD else SPREAD)) }

/** Which way each lies from the middle, in three columns: of three rows up to nine, and then of four. */
private fun spots(count: Int): List<Offset> = buildList {
    fun pair(x: Float, y: Float) = addAll(listOf(Offset(x, y), Offset(-x, -y)))

    if (count % 2 == 1) add(Offset.Zero)
    if (count >= 2) pair(1f, -1f)
    if (count >= 4) pair(1f, 1f)
    if (count in 6..9) pair(1f, 0f)
    if (count in 8..9) pair(0f, 1f)
    if (count >= 10) listOf(1f, -1f).forEach { pair(it, 1f / 3) }
    if (count in 10..11) pair(0f, 2f / 3)
    if (count == 12) listOf(1f, 1f / 3).forEach { pair(0f, it) }
}
