package com.sqftware.gamenight.ui.pieces

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.ui.theme.BlockSet
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** The colors of every set, in the order of their rows. */
private val SHEETED = listOf(PieceColor.WHITE, PieceColor.BLACK, PieceColor.GRAY)

private val sheet = sheet(R.drawable.blocks)
private val tallSheet = sheet(R.drawable.tallblocks)

private fun sheet(@DrawableRes id: Int) = PictureSheet(id, columns = BlockSet.entries.size, rows = SHEETED.size, room = 1.2f)

/** As [Card.spoken][spoken], whatever the colors of its set. */
fun Block.spoken(): String {
    val shade = when (color) {
        PieceColor.WHITE -> "light"
        PieceColor.BLACK -> "dark"
        else -> color.word.lowercase()
    }

    return "${if (isTall) "tall $shade" else shade} block${number?.let { " numbered $it" }.orEmpty()}".replaceFirstChar(Char::titlecase)
}

/** Seen from above its front, so that one on another leaves the front of that to be seen. */
internal object BlockLook : PieceLook(aspect = 1.2f, corner = 0.3f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val rise get() = 0.42f
    override val pick get() = R.string.table_pick_block

    // Every block is seen
    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        (piece as? Block)?.let { BlockFace(it, width, modifier, it.spoken().takeIf { speaks }) }
    }
}

/** Around a tall one, which stands on the same spot as any other and reaches over the top of its place. */
internal val Block.outline: Shape? get() = if (isTall) TallOutline else null

private val TallOutline = GenericShape { size, _ -> addRoundRect(RoundRect(0f, -size.width * BlockLook.rise, size.width, size.height, CornerRadius(size.width * BlockLook.corner))) }

@Composable
fun BlockFace(block: Block, width: Dp, modifier: Modifier = Modifier, said: String? = null) {
    val set = LocalTableColors.current.blocks
    val pictures = if (block.isTall) tallSheet else sheet
    val image = pictures.read(LocalResources.current)
    val text = rememberTextMeasurer()

    Box(
        modifier
            .size(width, width * BlockLook.aspect)
            .drawBehind {
                val above = if (block.isTall) size.width * BlockLook.rise else 0f

                block.color.plastic?.let { cube(it) } ?: put(pictures, image, Rect(0f, -above, size.width, size.height), column = set.ordinal, row = SHEETED.indexOf(block.color))
                block.number?.let { numbers("$it", text, if (block.color == PieceColor.WHITE && set != BlockSet.RUBY) Ink else Color.White, above) }
            }
            .clearAndSetSemantics { if (said != null) contentDescription = said },
    )
}

/** Prints [number] on its top, which starts so far [above] its place, and on its front, in the part that shows under another block. */
private fun DrawScope.numbers(number: String, text: TextMeasurer, color: Color, above: Float) {
    fun print(high: Float, middle: Float) {
        val drawn = text.measure(number, TextStyle(color, (size.width * high).toSp(), FontWeight.Bold))
        val at = Offset(size.width / 2, middle)

        // Either side of it is seen at a slant
        scale(1f, 0.85f, at) { drawText(drawn, topLeft = at - Offset(drawn.size.width / 2f, drawn.size.height / 2f)) }
    }

    print(high = 0.56f, middle = size.width * 0.43f - above)
    print(high = if (above > 0) 0.56f else 0.36f, middle = size.height - (size.width * BlockLook.rise + above) / 2)
}

/** What a cube of one color is made of, where it is no part of a set. */
internal val PieceColor.plastic: Color? get() = when (this) {
    PieceColor.RED -> Color(0xFFD3302F)
    PieceColor.YELLOW -> Color(0xFFF0C43C)
    PieceColor.WHITE, PieceColor.BLACK, PieceColor.GRAY, PieceColor.BLUE, PieceColor.GREEN -> null
}

/** Seen from above and in front, so that its top and one side of it show. */
private fun DrawScope.cube(color: Color) {
    val corner = CornerRadius(size.width * 0.16f)
    val top = Size(size.width, size.height * 0.72f)

    drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(size.width * 0.06f, size.height * 0.08f), size, corner)
    drawRoundRect(lerp(color, Color.Black, 0.3f), size = size, cornerRadius = corner)
    drawRoundRect(Brush.linearGradient(listOf(lerp(color, Color.White, 0.25f), color)), size = top, cornerRadius = corner)
}
