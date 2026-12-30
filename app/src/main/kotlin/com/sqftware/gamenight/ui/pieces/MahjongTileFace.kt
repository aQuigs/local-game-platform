package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.MahjongSuit
import com.sqftware.gamenight.table.MahjongTile
import com.sqftware.gamenight.table.Piece

private val White = Color(0xFFFBFAF5)
private val Side = Color(0xFFD9D4C4)
private val Green = Color(0xFF1E8A55)
private val DarkGreen = Color(0xFF0F5C36)

private val sheet = PictureSheet(R.raw.mahjong, columns = 9, rows = MahjongSuit.entries.size)

/** The colors of a hand that is sorted by its suits, as its button has them. */
private val Inks = listOf(Color(0xFF1D1D1F), Color(0xFFC8141E), Color(0xFF1767B8), Color(0xFFF07A12))

/** White on a green back, with what it is carved in it. */
internal object MahjongTileLook : PieceLook(aspect = 4 / 3f, corner = 0.1f, R.plurals.tiles_described) {
    override val isAllFace get() = true
    override val isSorted get() = true
    override val rack get() = Color(0xFF0D4A2C)
    override val rise get() = 0.14f
    override val sortedBy get() = Inks
    override val tiers get() = 2
    override val abreast get() = 7
    override val pick get() = R.string.table_pick_tile

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val tile = piece as? MahjongTile
        val pictures = sheet.read(LocalResources.current)
        val said = tile?.toString()?.replaceFirstChar(Char::titlecase) ?: "Hidden tile"

        CardFrame(isBack = false, width, modifier, said.takeIf { speaks }, dimmed, aspect, corner) {
            Canvas(Modifier.matchParentSize()) {
                val thick = size.width * 0.05f
                val round = CornerRadius(size.width * corner)

                // As seen from a little to this side of it: its upper half, the edge of that, and the lower half
                val (upper, edge, lower) = if (tile == null) Triple(Green, DarkGreen, Side) else Triple(White, Side, Green)

                drawRect(lower)
                drawRoundRect(edge, size = Size(size.width, size.height - thick), cornerRadius = round)
                drawRoundRect(upper, size = Size(size.width, size.height - thick * 2), cornerRadius = round)
                if (tile != null) inset(thick, thick, thick, thick * 3) { with(sheet) { draw(pictures, tile.number - 1, tile.suit.ordinal) } }
            }
        }
    }
}
