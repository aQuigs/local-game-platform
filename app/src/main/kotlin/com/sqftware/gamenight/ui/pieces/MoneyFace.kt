package com.sqftware.gamenight.ui.pieces

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.rememberTextMeasurer
import com.sqftware.gamenight.table.MoneyReels
import com.sqftware.gamenight.table.PrintedBoard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking

/** How the reels of a cabinet are [drawn][draw] after so many milliseconds, in pixels of a film that is so [wide] and [high], from these [sheets]. */
internal class MoneyLook(val wide: Float, val high: Float, val sheets: List<PictureSheet>, val draw: FilmPen.(reels: MoneyReels, millis: Float) -> Unit)

private val looks = mapOf(PrintedBoard.CASH_MACHINE to cashLook, PrintedBoard.GREEN_MACHINE to greenLook, PrintedBoard.TRIPLE_RED_HOT to redHotLook)

/** How often what goes on by itself is drawn anew. */
private const val STEP = 33

/** The [reels] of a slot machine, with so much of the time [left] that what they do takes, from 1 to 0. While it has free games, their fire burns all the while. */
@Composable
internal fun MoneyFace(reels: MoneyReels, left: () -> Float, modifier: Modifier) {
    val look = looks.getValue(reels.cabinet)
    val resources = LocalResources.current
    // Side by side, since the table waits for them
    val images = remember(look) { runBlocking(Dispatchers.Default) { look.sheets.map { async { it to it.read(resources) } }.awaitAll() }.toMap() }
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val isStillWanted = isStillWanted
    val isAlive = reels.free?.isOver == false && !reels.isAside && !isStillWanted
    var now by remember { mutableIntStateOf(0) }
    if (isAlive) LaunchedEffect(Unit) {
        val since = withInfiniteAnimationFrameMillis { it }

        while (true) now = withInfiniteAnimationFrameMillis { (it - since).toInt() / STEP * STEP }
    }

    // A layer of its own, or the whole board would be drawn again with each frame
    Canvas(modifier.graphicsLayer { clip = true }) {
        val still = left()
        val millis = when {
            still <= 0f -> Float.POSITIVE_INFINITY
            // Where nothing is to move, what is only said is said as it ends
            isStillWanted && reels.spins.isEmpty() -> reels.millis.toFloat()
            else -> reels.millis * (1 - still)
        }
        val goesOnAt = if (isAlive) now.toFloat() else if (millis.isInfinite()) 0f else millis

        scale(size.width / look.wide, size.height / look.high, Offset.Zero) {
            look.draw(FilmPen(this, size.width / look.wide, images, measurer, goesOnAt), reels, millis)
        }
    }
}
