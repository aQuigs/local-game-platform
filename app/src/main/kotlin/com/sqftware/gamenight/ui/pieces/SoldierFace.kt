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
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Soldier
import com.sqftware.gamenight.table.SoldierRole

/** A column for each role, and then for the back of any. The lower two rows are of the armies whose low numbers are best. */
private val BACK = SoldierRole.entries.size
private val sheet = PictureSheet(R.drawable.soldiers, columns = BACK + 1, rows = 4, room = 1.15f)

private val Soldier.row get() = (if (color == Dye.RED) 0 else 1) + (if (lowIsBest) 2 else 0)

/** As [Card.spoken][spoken]. */
fun Soldier.spoken(): String = listOf(color.title, role?.word?.lowercase() ?: "piece", mark).joinToString(" ").trim()

internal object SoldierLook : PieceLook(aspect = 1f, corner = 0.16f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val pick get() = R.string.table_pick_piece

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        // Every one is seen, if only from behind
        val soldier = piece as? Soldier ?: return
        val picture = sheet.read(LocalResources.current)

        Box(
            modifier
                .size(width)
                .drawBehind { with(sheet) { draw(picture, soldier.role?.ordinal ?: BACK, soldier.row) } }
                .clearAndSetSemantics { if (speaks) contentDescription = soldier.spoken() },
        )
    }
}
