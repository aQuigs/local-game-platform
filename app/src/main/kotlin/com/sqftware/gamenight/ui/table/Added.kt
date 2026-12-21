package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.ui.pieces.CARD_ASPECT
import kotlin.math.PI
import kotlin.math.sin

/** How long what a card adds to a die takes to get there, which is when that is heard to be turned. As in the page's `fly.js`. */
internal const val ADDED_MILLIS = 500

/** How much larger it looks halfway there, and from where on it goes into the die. */
private const val LARGER = 0.6f
private val GoingIn = 0.85f..1f

fun addedTag(to: PileId) = "added:$to"

/** What a card says it adds, such as "+1", on its way from there into the die that it is added to. */
class Added(private val adding: Adding) : Passing {
    private val progress = Animatable(0f)

    override suspend fun run() {
        progress.animateTo(1f, tween(ADDED_MILLIS, easing = LinearEasing))
    }

    @Composable
    override fun Draw(drawn: Drawn) {
        val high = drawn.piles[adding.from]?.high ?: return

        Box(
            Modifier.graphicsLayer {
                val (from, to) = (drawn.piles[adding.from] ?: return@graphicsLayer) to (drawn.piles[adding.to] ?: return@graphicsLayer)
                val part = FastOutSlowInEasing.transform(progress.value)

                centerOn(from.toward(to, part).middle - drawn.corner)
                scaleX = 1 + LARGER * sin(PI.toFloat() * part)
                scaleY = scaleX
                alpha = 1 - GoingIn.part(progress.value)
            }.testTag(addedTag(adding.to)),
        ) { FootTally(adding.words, with(LocalDensity.current) { (high / CARD_ASPECT).toDp() }, Modifier) }
    }
}
