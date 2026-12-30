package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.MarbleMake
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.ui.theme.LocalTableColors

internal val OrbSheet = PictureSheet(R.drawable.orbs, columns = Dye.IVORY.ordinal, rows = 5, room = 1.3f)

/** How large one is that only marks a place. */
private const val MARK = 0.4f

/** The row of marbles that are all made so, and none for those that each game has its own of. */
internal val MarbleMake.row get() = when (this) {
    MarbleMake.CLASSIC -> null
    MarbleMake.SOLID -> 2
    MarbleMake.CATS_EYE -> 3
    MarbleMake.SWIRL -> 4
}

/** Pieces each called a [noun], from this [row] of their pictures, unless each [isMarble] and the host likes those of another make. */
internal class OrbLook(private val row: Int, private val noun: String, private val isMarble: Boolean = false) : PieceLook(aspect = 1f, corner = 0.5f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val pick get() = R.string.table_pick_piece

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val orb = piece as? Orb
        val picture = OrbSheet.read(LocalResources.current)
        val row = LocalTableColors.current.marbles.row?.takeIf { isMarble } ?: row

        Box(
            modifier
                .size(width)
                // Not in a layer of its own, which would cut off its shadow
                .graphicsLayer(alpha = if (dimmed) 0.45f else 1f, compositingStrategy = CompositingStrategy.ModulateAlpha)
                .scale(if (orb?.isMark == true) MARK else 1f)
                .drawBehind { if (orb != null) with(OrbSheet) { draw(picture, orb.color.ordinal, row) } }
                .clearAndSetSemantics { if (speaks && orb != null) contentDescription = "${orb.color.title} ${if (orb.isMark) "mark" else noun}" },
        )
    }
}
