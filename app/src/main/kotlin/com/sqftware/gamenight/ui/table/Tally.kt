package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** How much larger it is for a moment as it changes. */
private const val BUMP = 1.5f

/** What a pile comes to, to the right of it. */
@Composable
fun Tally(tally: String, modifier: Modifier = Modifier) {
    val scale = remember { Animatable(1f) }

    LaunchedEffect(tally) {
        scale.snapTo(BUMP)
        scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
    }

    if (tally.isNotEmpty()) {
        // Beside the pile and no part of its width, so that the pieces stay where they are as it grows
        val beside = Modifier.offset(Gap * 2).width(0.dp).wrapContentWidth(Alignment.Start, unbounded = true)

        Text(
            tally,
            modifier.then(beside).graphicsLayer { scaleX = scale.value; scaleY = scale.value }.semantics { liveRegion = LiveRegionMode.Polite },
            color = LocalTableColors.current.playable,
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            softWrap = false,
        )
    }
}
