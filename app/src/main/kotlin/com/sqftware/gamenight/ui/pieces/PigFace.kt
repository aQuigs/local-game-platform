package com.sqftware.gamenight.ui.pieces

import android.content.res.Resources
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Pig
import com.sqftware.gamenight.table.PigPose
import kotlin.math.roundToInt

/** How the pictures of it lie on their sheet: a column for each pose, with a row for each way it heads, and then two rows of it tumbling. */
private val COLUMNS = PigPose.entries.size
private const val HEADINGS = 2
private val TUMBLING = COLUMNS * 2

/** How much wider than its place a picture is, which has room in it for a shadow, and how far from there one lies that touches another. */
private const val ROOM = 1.35f
private const val NEARER = 0.2f

private const val DIM = 0.65f

/** As [Card.spoken][spoken]. */
fun Pig.spoken(): String = "Pig: ${pose.word}"

internal object PigLook : PieceLook(R.string.dice, aspect = 1f, corner = 0.5f, R.plurals.pigs_described) {
    override val isAllFace get() = true

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        // Every pig is seen
        val pig = piece as? Pig ?: return
        val sheet = sheet(LocalResources.current)
        val index = if (step > 0) COLUMNS * HEADINGS + step % TUMBLING else pig.pose.ordinal + if (pig.isTurned) COLUMNS else 0

        Box(
            modifier
                .size(width)
                .drawBehind {
                    val picture = sheet.width / COLUMNS
                    val side = size.width * ROOM
                    val edge = (size.width - side) / 2
                    // Not before it is at rest, which would give it away
                    val nearer = if (!pig.isTouching || step > 0) 0f else if (pig.isTurned == (layoutDirection == LayoutDirection.Ltr)) -NEARER else NEARER

                    drawImage(
                        sheet,
                        IntOffset(index % COLUMNS, index / COLUMNS) * picture.toFloat(),
                        IntSize(picture, picture),
                        IntOffset((edge + size.width * nearer).roundToInt(), edge.roundToInt()),
                        IntSize(side.roundToInt(), side.roundToInt()),
                        alpha = if (dimmed) DIM else 1f,
                        filterQuality = FilterQuality.Medium,
                    )
                }
                .clearAndSetSemantics { if (speaks) contentDescription = pig.spoken() },
        )
    }

    private var sheet: ImageBitmap? = null

    /** Read only once, since a pig on its way would stop for it. */
    private fun sheet(resources: Resources): ImageBitmap = sheet ?: ImageBitmap.imageResource(resources, R.drawable.pigs).also { sheet = it }
}
