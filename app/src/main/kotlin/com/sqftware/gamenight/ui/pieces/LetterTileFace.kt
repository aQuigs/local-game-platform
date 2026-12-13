package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.LetterTile
import com.sqftware.gamenight.table.Piece

/** One or another, by its letter, as no two pieces of wood are alike. */
private val Woods = listOf(Color(0xFFE6D0A8), Color(0xFFDFC89E), Color(0xFFE2CBA2), Color(0xFFDBC399))
private val Grain = Color(0xFF8A6238)
private val Edge = Color(0xFF9C7A4E)
private val Print = Color(0xFF1B1B1D)

/** How faint the letter is that a blank stands for. */
private const val UNPRINTED = 0.5f

/** As [Card.spoken][spoken]. */
fun LetterTile?.spoken(): String = if (this == null) "Hidden tile" else if (letter == null) "Blank tile" else "$letter for $points"

internal object LetterTileLook : PieceLook(aspect = 1f, corner = 0.06f, R.plurals.tiles_described) {
    override val isAllFace get() = true
    override val isShuffled get() = true
    override val rack get() = Color(0xFF8F5A2B)
    override val pick get() = R.string.table_pick_tile

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val tile = piece as? LetterTile

        CardFrame(isBack = false, width, modifier, tile.spoken().takeIf { speaks }, dimmed, aspect, corner) {
            Canvas(Modifier.matchParentSize()) { drawWood(Woods[(tile?.letter?.code ?: 0) % Woods.size]) }

            val letter = tile?.letter ?: return@CardFrame
            val style = TextStyle(Print.copy(alpha = if (tile.points == 0) UNPRINTED else 1f), fontWeight = FontWeight.Medium)

            PrintedLine("$letter", width * 0.68f, style, Modifier.align(Alignment.Center).padding(bottom = width * 0.08f, end = width * 0.06f))
            if (tile.points > 0) PrintedLine("${tile.points}", width * 0.25f, style, Modifier.align(Alignment.BottomEnd).padding(end = width * 0.07f, bottom = width * 0.05f))
        }
    }
}

private val Ivory = Brush.linearGradient(listOf(Color(0xFFFDF0DA), Color(0xFFF7E3C5), Color(0xFFEFD5B0)))
private val IvoryEdge = Color(0xFFC4A075)

/** Of plastic, rounded at its edges. */
internal object IvoryTileLook : PieceLook(aspect = 1f, corner = 0.08f, R.plurals.tiles_described) {
    override val isAllFace get() = true
    override val isShuffled get() = true

    /** They lie on the table, only shaded to show where one goes back to. */
    override val rack get() = Color.Transparent
    override val pick get() = R.string.table_pick_tile

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val letter = (piece as? LetterTile)?.letter

        CardFrame(isBack = false, width, modifier, (letter?.toString() ?: "Hidden tile").takeIf { speaks }, dimmed, aspect, corner) {
            Canvas(Modifier.matchParentSize()) {
                val edge = size.width * 0.06f

                drawRect(IvoryEdge)
                drawRoundRect(Ivory, size = Size(size.width - edge / 2, size.height - edge), cornerRadius = CornerRadius(size.width * corner))
            }
            letter?.let { PrintedLine("$it", width * 0.72f, TextStyle(Print, fontWeight = FontWeight.Medium), Modifier.align(Alignment.Center)) }
        }
    }
}

private fun DrawScope.drawWood(wood: Color) {
    drawRect(wood)
    // Cut across the tree
    for (ring in 1..9) drawCircle(Grain, size.width * ring / 6f, Offset(size.width * 0.3f, size.height * 1.4f), alpha = 0.14f, style = Stroke(size.width * 0.02f))
    drawRect(Color.White, alpha = 0.5f, style = Stroke(size.width * 0.04f))
    drawLine(Edge, Offset(0f, size.height), Offset(size.width, size.height), size.width * 0.12f)
    drawLine(Edge, Offset(size.width, 0f), Offset(size.width, size.height), size.width * 0.06f)
}
