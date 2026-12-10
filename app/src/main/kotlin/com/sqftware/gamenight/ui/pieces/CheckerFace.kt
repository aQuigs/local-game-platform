package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.CheckerColor

/** What a checker is made of: its [body] and the [hollow] turned into it, each from where the light falls to where it does not, and the [cut] between them with its lit [lip]. */
private class Turned(val body: List<Color>, val hollow: List<Color>, val cut: Color, val lip: Color)

private val ivory = Turned(listOf(Color(0xFFFFFEF8), Color(0xFFEFE5CC), Color(0xFFB7A478)), listOf(Color(0xFFF9F2E0), Color(0xFFDCCDA8)), cut = Color(0xFF9C8B66), lip = Color(0xFFFFFDF6))
private val ebony = Turned(listOf(Color(0xFF6E6866), Color(0xFF353133), Color(0xFF0B0A0B)), listOf(Color(0xFF423E3F), Color(0xFF1C191B)), cut = Color(0xFF050505), lip = Color(0xFF7E797A))

/** How far from its middle a checker and its hollow reach, for its width. */
private const val BODY = 0.46f
private const val HOLLOW = 0.27f

/** As [Card.spoken][spoken]. */
fun Checker.spoken(): String = "${color.word} checker"

/** One checker [width] wide, as [PlayingCard] is one card. */
@Composable
fun CheckerFace(checker: Checker, width: Dp, modifier: Modifier = Modifier, said: String? = checker.spoken()) {
    val turned = when (checker.color) {
        CheckerColor.WHITE -> ivory
        CheckerColor.BLACK -> ebony
    }

    Box(
        modifier
            .size(width)
            .drawWithCache {
                val across = size.width
                // Lit from the upper left, so that it falls on the far side of the hollow
                val body = Brush.radialGradient(turned.body, Offset(across * 0.36f, across * 0.28f), across * 0.72f)
                val hollow = Brush.radialGradient(turned.hollow, Offset(across * 0.6f, across * 0.64f), across * 0.4f)
                val below = size.center + Offset(0f, across * 0.06f)
                val shadow = Brush.radialGradient(0.7f to Color.Black.copy(alpha = 0.6f), 1f to Color.Transparent, center = below, radius = across * 0.52f)

                onDrawBehind {
                    drawCircle(shadow, across * 0.52f, below)
                    drawCircle(body, across * BODY)
                    drawCircle(turned.lip, across * (BODY - 0.015f), style = Stroke(across * 0.02f), alpha = 0.5f)
                    drawCircle(hollow, across * HOLLOW)
                    drawCircle(turned.cut, across * HOLLOW, style = Stroke(across * 0.035f))
                    drawCircle(turned.lip, across * (HOLLOW + 0.03f), style = Stroke(across * 0.02f), alpha = 0.8f)
                }
            }
            .clearAndSetSemantics { if (said != null) contentDescription = said },
    )
}
