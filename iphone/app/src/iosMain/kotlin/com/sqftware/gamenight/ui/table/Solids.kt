package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.IntSize
import com.sqftware.gamenight.iphone.InSight
import com.sqftware.gamenight.table.ContraptionPlan
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.withContext
import platform.gles3.glFinish

/** The trap as the last of [sights] has it, in a picture so [large], which says when it is [fresh] and so has nothing on it. */
@OptIn(DelicateCoroutinesApi::class, ExperimentalForeignApi::class, ExperimentalCoroutinesApi::class)
@Composable
internal fun Solids(sights: ReceiveChannel<SolidSight>, large: IntSize, modifier: Modifier, fresh: () -> Unit) {
    var shown by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(sights, large) {
        if (large.width == 0 || large.height == 0) return@LaunchedEffect
        fresh()

        // On a thread of its own, since only one may use what it draws with
        newSingleThreadContext("trap").use { alone ->
            withContext(alone) {
                val screen = InSight.only { FrameScreen(large) { shown = it } }

                screen.use {
                    val picture = InSight.only { SolidPicture(ContraptionPlan.drawn.solid, ContraptionPlan.shapes, screen).also { glFinish() } }

                    for (sight in sights) InSight.only { picture.draw(sight) }
                }
            }
        }
    }

    Canvas(modifier) { shown?.let { scale(1f, -1f) { drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt())) } } }
}
