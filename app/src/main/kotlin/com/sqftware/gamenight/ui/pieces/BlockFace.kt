package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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
fun Block.spoken(): String = if (color == PieceColor.WHITE) "Light block" else "Dark block"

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
            .drawBehind { with(sheet) { draw(picture, column = set.ordinal, row = if (block.color == PieceColor.WHITE) 0 else 1) } }
            .clearAndSetSemantics { if (said != null) contentDescription = said },
    )
}
