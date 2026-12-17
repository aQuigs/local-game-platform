package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Example
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.LocalFirstTime
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.chat.LocalChat
import com.sqftware.gamenight.ui.theme.Cloth
import com.sqftware.gamenight.ui.theme.insideRail

/** The screen an [Example] is drawn on, as a phone's held upright. */
private val Phone = DpSize(400.dp, 800.dp)

/** As much of the screen's height as it takes at most, for what is said under it to be in view with it. */
private const val MOST_OF_THE_HEIGHT = 0.6f

/** As a phone's screen is. */
private val Corners = RoundedCornerShape(16.dp)

/** [example] as the table draws it, scaled down to fit, where nothing moves, sounds or answers a touch. */
@Composable
fun StillTable(example: Example) {
    val described = stringResource(R.string.how_to_play_example)
    val tallest = LocalConfiguration.current.screenHeightDp.dp * MOST_OF_THE_HEIGHT
    val wording = LocalWording.current
    val named = remember(wording, example) { wording.copy(names = example.players) }
    val table = remember(example) { TableUi(example.view, example.players.mapIndexed { index, name -> SeatUi(Seat(index), name, toAct = false, here = index == 0) }, moves = emptyMap()) }

    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val scale = minOf(maxWidth / Phone.width, tallest / Phone.height)

        Box(Modifier.size(Phone * scale).clip(Corners).clearAndSetSemantics { contentDescription = described }) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .requiredSize(Phone)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                    // Its rail is its own, wherever the window's edges are
                    .consumeWindowInsets(WindowInsets.safeDrawing),
            ) {
                // Not this phone's chat, nor its tips, which would be spent on a picture
                CompositionLocalProvider(LocalWording provides named, LocalChat provides null, LocalFirstTime provides { false }) {
                    Cloth { GameTable(table, onMove = { _, _ -> }, Modifier.insideRail(), animated = false) }
                }
            }
            Box(Modifier.matchParentSize().pointerInput(Unit) {})
        }
    }
}
