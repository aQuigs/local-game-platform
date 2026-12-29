package com.sqftware.gamenight.ui.pieces

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.table.BoardPictures
import com.sqftware.gamenight.table.Chessman
import com.sqftware.gamenight.table.Mark
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.Sign
import com.sqftware.gamenight.ui.Paints
import com.sqftware.gamenight.ui.picturesIn
import org.w3c.dom.Element

/** The width of a symbol, in which the rest here is measured. */
private const val SYMBOL = 100f

private const val FALL_MILLIS = 350
private const val FALL_LATER_MILLIS = 500

/** What a piece is carved from, with its [edge] and the [shine] on it. */
private class Material(body: Brush, edge: Color, shine: Color) {
    private val body = Paints(body, SolidColor(edge), width = 1.8f)
    private val shine = Paints(fill = null, SolidColor(shine), width = 4f)

    fun paints(path: Element) = if (path.getAttribute("class") == "shine") shine else body
}

/** Lit from the left all the way up, as what was turned on a lathe is. */
private fun turned(vararg colors: Long) = Brush.horizontalGradient(colors.map(::Color), startX = 20f, endX = 80f)

private fun slanted(vararg colors: Long) = Brush.linearGradient(colors.map(::Color), Offset.Zero, Offset(SYMBOL, SYMBOL))

private val ivory = Material(turned(0xFFC2AB7C, 0xFFF0E5CB, 0xFFFFFDF5, 0xFFEAD9B4, 0xFF8F7A4E), edge = Color(0xFF5C4A26), shine = Color(0xFF8F7A4E))
private val ebony = Material(turned(0xFF171415, 0xFF4A4443, 0xFF8A8280, 0xFF3A3535, 0xFF080707), edge = Color.Black, shine = Color(0xFFB5ADAA))
private val cherry = Material(turned(0xFF5A0D10, 0xFFA8323A, 0xFFDD7C7C, 0xFF982731, 0xFF45070B), edge = Color(0xFF350407), shine = Color(0xFFEBA9A4))
private val sapphire = Material(slanted(0xFF7FB2EA, 0xFF2F6FC0, 0xFF153F7C), edge = Color(0xFF0C2A55), shine = Color(0x88FFFFFF))
private val coral = Material(slanted(0xFFF29A8F, 0xFFC8372C, 0xFF7D130E), edge = Color(0xFF56100B), shine = Color(0x88FFFFFF))

internal val boardPictures by lazy { picturesIn(BoardPictures.carved) }

private fun drawing(name: String, material: Material) = boardPictures.getValue(name).drawnIn(material, material::paints)

private val PieceColor.wood get() = when (this) {
    PieceColor.WHITE -> ivory
    PieceColor.RED -> cherry
    else -> ebony
}

/** As [Card.spoken][spoken]. */
fun Chessman.spoken(): String = "${color.word} ${role.word.lowercase()}"

/** One chessman [width] wide, as [PlayingCard] is one card. Rather than dimmed it is laid [down], as a king is that has lost, once the move that did it has been seen. */
@Composable
fun ChessmanFace(man: Chessman, width: Dp, modifier: Modifier, said: String?, down: Boolean) {
    val turn by animateFloatAsState(if (down) 90f else 0f, tween(FALL_MILLIS, delayMillis = FALL_LATER_MILLIS, easing = FastOutLinearInEasing))

    CarvedFace(drawing("MAN_${man.role}", man.color.wood), width, modifier, said, Modifier.graphicsLayer { rotationZ = turn })
}

/** One mark [width] wide, as [PlayingCard] is one card. */
@Composable
fun MarkFace(mark: Mark, width: Dp, modifier: Modifier, said: String?, dimmed: Boolean) =
    CarvedFace(drawing("MARK_${mark.sign}", if (mark.sign == Sign.X) sapphire else coral), width, modifier, said, Modifier.alpha(if (dimmed) 0.45f else 1f))

/** A piece with any [content] drawn on it. */
@Composable
internal fun CarvedFace(drawing: ImageVector, width: Dp, modifier: Modifier, said: String?, looks: Modifier, content: @Composable () -> Unit = {}) {
    val painter = rememberVectorPainter(drawing)

    Box(modifier.size(width).then(looks).clearAndSetSemantics { if (said != null) contentDescription = said }, Alignment.Center) {
        // Its shadow, which falls away from the light
        Image(painter, contentDescription = null, Modifier.fillMaxSize().absoluteOffset(width * 0.02f, width * 0.045f), alpha = 0.45f, colorFilter = ColorFilter.tint(Color.Black))
        Image(painter, contentDescription = null, Modifier.fillMaxSize())
        content()
    }
}
