package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.rememberTextMeasurer
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.PrintedBoard

/** How the reels of a cabinet are [drawn][draw] after so many milliseconds, in pixels of a film that is so [wide] and [high], from these [sheets]. */
internal class MoneyLook(val wide: Float, val high: Float, val sheets: List<PictureSheet>, val draw: FilmPen.(reels: MoneyReels, millis: Float) -> Unit)

private val looks = mapOf(PrintedBoard.CASH_MACHINE to cashLook, PrintedBoard.GREEN_MACHINE to greenLook)

/** The [reels] of a slot machine, with so much of the time [left] that what they do takes, from 1 to 0. */
@Composable
internal fun MoneyFace(reels: MoneyReels, left: () -> Float, modifier: Modifier) {
    val look = looks.getValue(reels.cabinet)
    val images = look.sheets.associateWith { it.read(LocalResources.current) }
    val measurer = rememberTextMeasurer(cacheSize = 16)

    // A layer of its own, or the whole board would be drawn again with each frame
    Canvas(modifier.graphicsLayer { clip = true }) {
        val still = left()

        scale(size.width / look.wide, size.height / look.high, Offset.Zero) {
            look.draw(FilmPen(this, size.width / look.wide, images, measurer), reels, if (still <= 0f) Float.POSITIVE_INFINITY else reels.millis * (1 - still))
        }
    }
}
