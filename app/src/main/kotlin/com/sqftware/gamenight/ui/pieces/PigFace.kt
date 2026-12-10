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
import androidx.compose.ui.unit.LayoutDirection
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Pig
import com.sqftware.gamenight.table.PigPose

/** How the pictures of it lie on their sheet: a column for each pose, with a row for each way it heads, and then two rows of it tumbling. */
private val COLUMNS = PigPose.entries.size
private const val HEADINGS = 2
private val TUMBLING = COLUMNS * 2
private val sheet = PictureSheet(R.drawable.pigs, COLUMNS, rows = HEADINGS + 2, room = 1.16f)

/** How far from its place one lies that touches another. */
private const val NEARER = 0.3f

/** As [Card.spoken][spoken]. */
fun Pig.spoken(): String = "Pig: ${pose.word}"

internal object PigLook : PieceLook(R.string.dice, aspect = 1f, corner = 0.5f, R.plurals.pigs_described) {
    override val isAllFace get() = true

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        // Every pig is seen
        val pig = piece as? Pig ?: return
        val picture = sheet.read(LocalResources.current)
        // Two do not tumble alike
        val index = if (step > 0) COLUMNS * HEADINGS + (if (pig.isTurned) step + COLUMNS else step) % TUMBLING else pig.pose.ordinal + if (pig.isTurned) COLUMNS else 0

        Box(
            modifier
                .size(width)
                .drawBehind {
                    // Not before it is at rest, which would give it away
                    val nearer = if (!pig.isTouching || step > 0) 0f else if (pig.isTurned == (layoutDirection == LayoutDirection.Ltr)) -NEARER else NEARER

                    with(sheet) { draw(picture, index % COLUMNS, index / COLUMNS, nearer) }
                }
                .clearAndSetSemantics { if (speaks) contentDescription = pig.spoken() },
        )
    }
}
