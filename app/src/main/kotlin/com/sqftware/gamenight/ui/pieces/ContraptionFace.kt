package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
import kotlin.math.roundToInt

/** Every part of the trap that is seen by itself. */
internal val TrapSprites = PictureSheet(R.drawable.mousetrapsprites)

/** How many centimeters wide the board is that the trap stands on. */
private const val WIDE = 50

/** The [trap] as it is on its board, from straight above: the parts it has, and once it has been handled, those that lie loose where they come down. As in the page's `contraption.js`. */
@Composable
internal fun ContraptionFace(trap: Contraption, modifier: Modifier) {
    val sprites = TrapSprites.read(LocalResources.current)
    val above = ContraptionPlan.drawn.above
    val cuts = remember(trap.built, trap.lies.keys, trap.told > 0) {
        val fallen = if (trap.told == 0) emptySet() else ContraptionPlan.drawn.loose.filterKeys { it !in trap.lies }.map { (_, loose) -> loose.number }.toSet()

        above.parts.take(trap.built).mapIndexed { index, part -> above.fallen[index + 1]?.takeIf { index + 1 in fallen } ?: part }.sortedBy { it.high }
    }

    Canvas(modifier) {
        scale(size.width / (WIDE * above.fine), Offset.Zero) {
            for (part in cuts) {
                val (right, near) = part.at.map { (it * above.fine).roundToInt() }
                val (x, y, wide, high) = part.cut

                drawImage(sprites, IntOffset(x, y), IntSize(wide, high), IntOffset(right, near))
            }
        }
    }
}
