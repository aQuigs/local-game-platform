package com.sqftware.gamenight.ui.table

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.view.Surface
import androidx.compose.foundation.AndroidEmbeddedExternalSurface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.IntSize
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.ContraptionPlan
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.withContext

/** The trap as the last of [sights] has it, in a picture so [large], which says when it is [fresh] and so has nothing on it. */
@Composable
internal fun Solids(sights: ReceiveChannel<SolidSight>, large: IntSize, modifier: Modifier, fresh: () -> Unit) {
    val resources = LocalResources.current

    AndroidEmbeddedExternalSurface(modifier, isOpaque = false, surfaceSize = large) {
        onSurface { surface, _, _ ->
            surface.onChanged { _, _ -> fresh() }
            fresh()
            draw(sights, resources, surface)
        }
    }
}

/** Draws each of the [sights] of the trap, or the newest once it is slower than those come, on a thread of its own, since only one may use what it draws with. */
private suspend fun draw(sights: ReceiveChannel<SolidSight>, resources: Resources, surface: Surface) = Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { alone ->
    withContext(alone) {
        val print = BitmapFactory.decodeResource(resources, R.drawable.mousetrap, BitmapFactory.Options().apply { inScaled = false })

        SurfaceScreen(print, surface).use { screen ->
            val picture = SolidPicture(ContraptionPlan.drawn.solid, ContraptionPlan.shapes, screen)

            for (sight in sights) picture.draw(sight)
        }
    }
}
