package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.ui.theme.BlockSet
import com.sqftware.gamenight.ui.theme.LocalTableColors

private val sheet = PictureSheet(R.drawable.blocks, columns = BlockSet.entries.size, rows = 2, room = 1.2f)

/** As [Card.spoken][spoken], whatever the colors of its set. */
fun Block.spoken(): String = when (color) {
    PieceColor.WHITE -> "Light block"
    PieceColor.BLACK -> "Dark block"
    else -> "${color.word} block"
}

/** Seen from above its front, so that one on another leaves the front of that to be seen. */
internal object BlockLook : PieceLook(R.string.board, aspect = 1.2f, corner = 0.3f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val pick get() = R.string.table_pick_block

    // Every block is seen
    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        (piece as? Block)?.let { BlockFace(it, width, modifier, it.spoken().takeIf { speaks }) }
    }
}

@Composable
fun BlockFace(block: Block, width: Dp, modifier: Modifier = Modifier, said: String? = null) {
    val set = LocalTableColors.current.blocks
    val picture = sheet.read(LocalResources.current)

    Box(
        modifier
            .size(width, width * BlockLook.aspect)
            .drawBehind { block.color.plastic?.let { cube(it) } ?: with(sheet) { draw(picture, column = set.ordinal, row = if (block.color == PieceColor.WHITE) 0 else 1) } }
            .clearAndSetSemantics { if (said != null) contentDescription = said },
    )
}

/** What a cube of one color is made of, where it is no part of a set. */
internal val PieceColor.plastic: Color? get() = when (this) {
    PieceColor.RED -> Color(0xFFD3302F)
    PieceColor.YELLOW -> Color(0xFFF0C43C)
    PieceColor.WHITE, PieceColor.BLACK -> null
}

/** Seen from above and in front, so that its top and one side of it show. */
private fun DrawScope.cube(color: Color) {
    val corner = CornerRadius(size.width * 0.16f)
    val top = Size(size.width, size.height * 0.72f)

    drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(size.width * 0.06f, size.height * 0.08f), size, corner)
    drawRoundRect(lerp(color, Color.Black, 0.3f), size = size, cornerRadius = corner)
    drawRoundRect(Brush.linearGradient(listOf(lerp(color, Color.White, 0.25f), color)), size = top, cornerRadius = corner)
}
