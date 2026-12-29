package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.PieceColor

/** What a checker is made of: its [body] and the [hollow] turned into it, each from where the light falls to where it does not, and the [cut] between them with its lit [lip]. */
private class Turned(val body: List<Color>, val hollow: List<Color>, val cut: Color, val lip: Color)

private val ivory = Turned(listOf(Color(0xFFFFFEF8), Color(0xFFEFE5CC), Color(0xFFB7A478)), listOf(Color(0xFFF9F2E0), Color(0xFFDCCDA8)), cut = Color(0xFF9C8B66), lip = Color(0xFFFFFDF6))
private val lacquer = Turned(listOf(Color(0xFFF0776A), Color(0xFFB8261F), Color(0xFF5A0D0B)), listOf(Color(0xFFC93A30), Color(0xFF8C1A15)), cut = Color(0xFF45090A), lip = Color(0xFFF6A79B))
private val amber = Turned(listOf(Color(0xFFFFF3B0), Color(0xFFF0BE1E), Color(0xFF9A6C04)), listOf(Color(0xFFF7CF45), Color(0xFFCB970F)), cut = Color(0xFF7A5403), lip = Color(0xFFFFF6CC))
private val ebony = Turned(listOf(Color(0xFF6E6866), Color(0xFF353133), Color(0xFF0B0A0B)), listOf(Color(0xFF423E3F), Color(0xFF1C191B)), cut = Color(0xFF050505), lip = Color(0xFFB9B2AE))

private val PieceColor.turned get() = when (this) {
    PieceColor.WHITE -> ivory
    // None is in the others
    PieceColor.BLACK, PieceColor.GRAY, PieceColor.BLUE, PieceColor.GREEN -> ebony
    PieceColor.RED -> lacquer
    PieceColor.YELLOW -> amber
}

/** How far from its middle a checker and its hollow reach, for its width. */
private const val BODY = 0.46f
private const val HOLLOW = 0.27f

/** How much of what is under a disc shows below it, for its width. */
private const val THICK = 0.045f

/** Gold, from where the light falls to where it does not. */
private val Gilt = listOf(Color(0xFFFFF0B8), Color(0xFFE2B347), Color(0xFF9A6B14))

/** The outline of a crown from its lower left, as far from the middle of a checker as these are of its width. */
private val Crown = listOf(-0.15f to 0.13f, -0.2f to -0.1f, -0.085f to 0f, 0f to -0.17f, 0.085f to 0f, 0.2f to -0.1f, 0.15f to 0.13f)

/** As [Card.spoken][spoken]. */
fun Checker.spoken(): String = "${color.word} ${if (crowned) "king" else if (under != null) "disc" else "checker"}"

/** One checker [width] wide, as [PlayingCard] is one card. */
@Composable
fun CheckerFace(checker: Checker, width: Dp, modifier: Modifier = Modifier, said: String? = checker.spoken(), dimmed: Boolean = false) {
    val turned = checker.color.turned

    Box(
        modifier
            .size(width)
            .alpha(if (dimmed) 0.45f else 1f)
            .drawWithCache {
                val across = size.width
                // Lit from the upper left, so that it falls on the far side of the hollow
                val rounded = Brush.radialGradient(turned.body, Offset(across * 0.36f, across * 0.28f), across * 0.72f)
                val flat = Brush.linearGradient(turned.hollow, Offset.Zero, Offset(across, across))
                val hollow = Brush.radialGradient(turned.hollow, Offset(across * 0.6f, across * 0.64f), across * 0.4f)
                val below = size.center + Offset(0f, across * 0.06f)
                val shadow = Brush.radialGradient(0.7f to Color.Black.copy(alpha = 0.6f), 1f to Color.Transparent, center = below, radius = across * 0.52f)

                val crown = Path().apply {
                    Crown.forEachIndexed { index, (x, y) -> (size.center + Offset(x, y) * across).let { if (index == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
                    close()
                }
                val gilt = Brush.linearGradient(Gilt, size.center - Offset(across, across) * 0.2f, size.center + Offset(across, across) * 0.2f)

                onDrawBehind {
                    drawCircle(shadow, across * 0.52f, below)
                    checker.under?.let { drawCircle(it.turned.body[1], across * BODY, size.center + Offset(0f, across * THICK)) }
                    drawCircle(if (checker.under == null) rounded else flat, across * BODY)
                    drawCircle(turned.lip, across * (BODY - 0.015f), style = Stroke(across * 0.02f), alpha = 0.5f)
                    if (checker.under == null) {
                        drawCircle(hollow, across * HOLLOW)
                        drawCircle(turned.cut, across * HOLLOW, style = Stroke(across * 0.035f))
                        drawCircle(turned.lip, across * (HOLLOW + 0.03f), style = Stroke(across * 0.02f), alpha = 0.8f)
                    }
                    if (checker.crowned) {
                        drawCircle(gilt, across * (BODY - 0.07f), style = Stroke(across * 0.03f))
                        translate(across * 0.015f, across * 0.025f) { drawPath(crown, Color.Black, alpha = 0.6f, style = Stroke(across * 0.05f, join = StrokeJoin.Round)) }
                        drawPath(crown, gilt, style = Stroke(across * 0.04f, join = StrokeJoin.Round))
                        drawPath(crown, gilt)
                    }
                }
            }
            .clearAndSetSemantics { if (said != null) contentDescription = said },
    )
}
