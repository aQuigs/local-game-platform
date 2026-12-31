package com.sqftware.gamenight.ui.table

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Example
import com.sqftware.gamenight.platform.restAfter
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.LocalFirstTime
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.chat.LocalChat
import com.sqftware.gamenight.ui.phone.screenHeight
import com.sqftware.gamenight.ui.pieces.LocalInLesson
import com.sqftware.gamenight.ui.pieces.isStillWanted
import com.sqftware.gamenight.ui.theme.Cloth
import com.sqftware.gamenight.ui.theme.insideRail
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** The screen an [Example] is drawn on, as a phone's held upright. */
private val Phone = DpSize(400.dp, 800.dp)

/** The smallest that a table is drawn for, where its pieces are the largest beside it. */
private val SmallestPhone = DpSize(360.dp, 640.dp)

/** As much of the screen's height as it takes at most, for what is said under it to be in view with it. */
private const val MOST_OF_THE_HEIGHT = 0.6f

/** As much as it takes in a pop-up, which has a name over it and a button under it too. */
private const val LESS_OF_THE_HEIGHT = 0.45f

/** How long the last of a glimpse stays before it starts over. */
private val BETWEEN_ROUNDS = 1_500.milliseconds

/** As a phone's screen is. */
private val Corners = RoundedCornerShape(16.dp)

/** A [phone] scaled down to fit, and to take up no more than [most] of the screen's height, with a table on it as [described], laid out as [table] is told, and what goes [over] that. */
@Composable
private fun SmallPhone(phone: DpSize, most: Float, described: String, over: @Composable BoxScope.() -> Unit = {}, table: @Composable (Modifier) -> Unit) {
    val tallest = screenHeight() * most
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val scale = minOf(maxWidth / phone.width, tallest / phone.height)

        Box(Modifier.size(phone * scale).clip(Corners)) {
            // Not by a layer: a piece flies between places as they are on screen, which one would scale again
            CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
                // Its rail is its own, wherever the window's edges are
                table(Modifier.clearAndSetSemantics { contentDescription = described }.fillMaxSize().consumeWindowInsets(WindowInsets.safeDrawing))
            }
        }
        // Which may be wider than a phone scaled down to a low screen
        over()
    }
}

/** [example] as the table draws it, scaled down to fit, where nothing moves, sounds or answers a touch, with a way to [watch][onWatch] its game where it has steps. */
@Composable
fun StillTable(example: Example, onWatch: () -> Unit) = SmallPhone(
    Phone,
    MOST_OF_THE_HEIGHT,
    stringResource(R.string.how_to_play_example),
    over = {
        if (example.steps.isNotEmpty()) {
            FilledTonalButton(onWatch, Modifier.align(Alignment.Center), contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
                Icon(painterResource(R.drawable.ic_play), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
                Text(stringResource(R.string.how_to_play_watch), Modifier.padding(start = ButtonDefaults.IconSpacing))
            }
        }
    },
) { ExampleTable(example, example.still, animated = false, it) }

/**
 * The few moves of a [glimpse] on a small table, over and over, or only where they start on a phone that shows no animations. The table is bare
 * until they are there.
 */
@Composable
fun GlimpseTable(glimpse: Example?) = SmallPhone(SmallestPhone, LESS_OF_THE_HEIGHT, stringResource(R.string.overview_example)) { modifier ->
    if (glimpse == null) return@SmallPhone Box(modifier) { Cloth {} }

    var round by remember { mutableIntStateOf(0) }
    val isStill = isStillWanted

    // The next starts afresh, or everything played would fly back
    Crossfade(round) {
        var shown by remember { mutableIntStateOf(glimpse.still) }

        LaunchedEffect(it) {
            if (isStill) return@LaunchedEffect

            while (shown < glimpse.steps.size) {
                delay(glimpse.steps[shown].after.milliseconds)
                shown++
            }
            delay(BETWEEN_ROUNDS)
            round++
        }
        ExampleTable(glimpse, shown, animated = true, modifier)
    }
}

/**
 * [example]'s game played on its table from the deal, a step at a time, each after as long as it says, and paused at the end. Under it, a bar
 * says what each move does, and that it is played [byUsualRules] where the table's are others, and pauses, steps or [closes][onClose] it.
 */
@Composable
fun Replay(example: Example, byUsualRules: Boolean, onClose: () -> Unit) {
    val steps = example.steps
    val said = remember(example) { listOf(example.said.orEmpty()) + steps.map { it.said.orEmpty() } }
    var shown by rememberSaveable(example) { mutableIntStateOf(0) }
    var playing by rememberSaveable(example) { mutableStateOf(true) }
    val isOver = shown == steps.size

    LaunchedEffect(shown, playing) {
        if (playing && !isOver) {
            delay(steps[shown].after.milliseconds)
            shown++
        }
    }

    Column(Modifier.fillMaxSize()) {
        // The bar is what lies over the foot of the screen
        ExampleTable(example, shown, animated = true, Modifier.weight(1f).consumeWindowInsets(WindowInsets.navigationBars))
        ReplayBar(said[shown], said, { shown / steps.size.toFloat() }, byUsualRules) {
            IconButton({ if (isOver) shown = 0.also { playing = true } else playing = !playing }) {
                val (icon, label) = when {
                    isOver -> R.drawable.ic_replay to R.string.example_replay
                    playing -> R.drawable.ic_pause to R.string.example_pause
                    else -> R.drawable.ic_play to R.string.example_play
                }
                Icon(painterResource(icon), stringResource(label))
            }
            IconButton({ playing = false; shown = example.restAfter(shown) }, enabled = !isOver) { Icon(painterResource(R.drawable.ic_step), stringResource(R.string.example_step)) }
            IconButton(onClose) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.how_to_play_close)) }
        }
    }
}

/**
 * The bar under a replay, as a device that watches has: how far it has [come], what is [said] there, in room kept for the longest of [all]
 * that is said in it so that the table never moves, that it is played [byUsualRules], and its [controls].
 */
@Composable
internal fun ReplayBar(said: String, all: List<String>, come: () -> Float, byUsualRules: Boolean, controls: @Composable RowScope.() -> Unit) {
    TableBar(Modifier, padding = 16.dp, top = { LinearProgressIndicator(come, Modifier.fillMaxWidth()) }) {
        Column(Modifier.weight(1f).padding(top = 8.dp)) {
            AmongTheCards {
                val wording = LocalWording.current
                val style = MaterialTheme.typography.bodyLarge
                val measurer = rememberTextMeasurer()
                // By the width it is given, which changes only as the screen does
                val lines = remember(all, wording) { all.distinct().map(wording::of) }
                val tallest = remember(lines, style, measurer) { mutableMapOf<Int, Int>() }

                Text(
                    wording.of(said),
                    Modifier.layout { measurable, constraints ->
                        val height = tallest.getOrPut(constraints.maxWidth) { lines.maxOf { measurer.measure(it, style, constraints = Constraints(maxWidth = constraints.maxWidth)).size.height } }
                        val placeable = measurable.measure(constraints.copy(minHeight = height.coerceIn(constraints.minHeight, constraints.maxHeight)))

                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    },
                    style = style,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (byUsualRules) AmongTheCards { Text(stringResource(R.string.example_usual_rules), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge) }
                }
                controls()
            }
        }
    }
}

/** The table of [example] after so many [steps], where nothing answers a touch: its picture and its replay are both drawn with it. */
@Composable
private fun ExampleTable(example: Example, steps: Int, animated: Boolean, modifier: Modifier) {
    val players = example.players
    val wording = LocalWording.current
    val named = remember(wording, players) { wording.copy(names = players) }
    val table = remember(example, steps) { TableUi(example.views[steps], players.mapIndexed { index, name -> SeatUi(Seat(index), name, toAct = false, here = index == 0) }, moves = emptyMap(), drawings = Drawings(mutableStateOf(example.drawn[steps])), isExample = true) }

    Box(modifier) {
        // Not this phone's chat, nor its tips, which would be spent on an example
        CompositionLocalProvider(LocalWording provides named, LocalChat provides null, LocalFirstTime provides { false }, LocalInLesson provides !animated) {
            Cloth { GameTable(table, onMove = { _, _ -> }, Modifier.insideRail(), animated = animated) }
        }
        Box(Modifier.matchParentSize().pointerInput(Unit) {})
    }
}
