package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.ui.zIndex
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** The height it takes over a pile. */
internal val TallyRoom = 76.dp

private const val BUMP = 1.5f

/** Larger for a moment as it comes to say [words]. */
@Composable
fun Modifier.bumped(words: String): Modifier {
    val scale = remember { Animatable(1f) }

    LaunchedEffect(words) {
        scale.snapTo(BUMP)
        scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
    }

    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** What a pile comes to, to the right of it, or [above] it. */
@Composable
fun BoxScope.Tally(tally: String, above: Boolean) {
    if (tally.isEmpty()) return

    // No part of the pile's size, so that the pieces stay where they are as it grows, and under those that bounce
    val outside = if (above) {
        Modifier.align(Alignment.TopCenter).offset(y = -Gap * 4).height(0.dp).wrapContentSize(Alignment.BottomCenter, unbounded = true)
    } else {
        Modifier.align(Alignment.CenterEnd).offset(Gap * 2).width(0.dp).wrapContentSize(Alignment.CenterStart, unbounded = true)
    }

    Text(
        tally,
        Modifier.zIndex(-1f).then(outside).bumped(tally).semantics { liveRegion = LiveRegionMode.Polite },
        color = LocalTableColors.current.playable,
        style = MaterialTheme.typography.displayMedium,
        fontWeight = FontWeight.Bold,
        softWrap = false,
    )
}
