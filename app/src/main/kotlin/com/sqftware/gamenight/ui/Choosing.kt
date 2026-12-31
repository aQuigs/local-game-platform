package com.sqftware.gamenight.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.CueSettings
import com.sqftware.gamenight.table.Game
import kotlin.math.roundToInt

private const val GRAY = 0.38f

const val SEAT_MORE_TAG = "seat more"

/** Something to turn on or off, read out and touched as one thing, however far apart its words and its switch are. One that [isGray] can still be touched, to be told why. */
@Composable
fun SwitchRow(label: String, on: Boolean, tag: String, enabled: Boolean = true, isGray: Boolean = false, onSwitch: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().switching(on, tag, enabled, onSwitch), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).alpha(if (enabled) 1f else GRAY), style = MaterialTheme.typography.titleMedium)
        Switch(on, onCheckedChange = null, enabled = enabled && !isGray)
    }
}

/** For whoever sets up [game] to have more play than it is meant for. */
@Composable
fun SeatMore(game: Game<*>, on: Boolean, onSwitch: (Boolean) -> Unit) = SwitchRow(stringResource(R.string.setup_seat_more, game.players.last), on, SEAT_MORE_TAG, onSwitch = onSwitch)

/** Switched [on] or off by a touch anywhere on it, and read out as a switch, tagged [tag]. */
private fun Modifier.switching(on: Boolean, tag: String, enabled: Boolean = true, onSwitch: (Boolean) -> Unit) =
    heightIn(min = 48.dp).testTag(tag).toggleable(on, enabled, Role.Switch, onValueChange = onSwitch)

/** A card that is checked as a whole, with a checkbox on it that shows whether it [isChecked]. */
fun Modifier.checkable(isChecked: Boolean, shape: Shape, enabled: Boolean = true, onCheck: (Boolean) -> Unit) =
    clip(shape).toggleable(isChecked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheck)

/** A [ChoiceMenu] beside its [label], which has room for as long as what is chosen is no wider than [most]. */
@Composable
fun <T> MenuRow(label: String, tag: String, choices: List<T>, chosen: T, title: (T) -> String, enabled: Boolean = true, isGray: (T) -> Boolean = { false }, most: Dp = Dp.Unspecified, onChoose: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).alpha(if (enabled) 1f else GRAY), style = MaterialTheme.typography.titleMedium)
        ChoiceMenu(tag, choices, chosen, title, enabled, isGray, most, onChoose)
    }
}

/** One of a few [choices] to pick from a menu, which shows the one [chosen]. One that [isGray] can still be touched, to be told why. */
@Composable
fun <T> ChoiceMenu(tag: String, choices: List<T>, chosen: T, title: (T) -> String, enabled: Boolean = true, isGray: (T) -> Boolean = { false }, most: Dp = Dp.Unspecified, onChoose: (T) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val gray = MenuDefaults.itemColors(textColor = MaterialTheme.colorScheme.onSurface.copy(alpha = GRAY))

    Box {
        TextButton(onClick = { isOpen = true }, Modifier.testTag(tag), enabled = enabled) {
            Text(title(chosen), Modifier.widthIn(max = most), overflow = TextOverflow.Ellipsis, maxLines = 2)
            ExposedDropdownMenuDefaults.TrailingIcon(expanded = isOpen)
        }
        DropdownMenu(isOpen, onDismissRequest = { isOpen = false }) {
            for (choice in choices) {
                DropdownMenuItem(
                    text = { Text(title(choice)) },
                    onClick = {
                        isOpen = false
                        onChoose(choice)
                    },
                    Modifier.testTag("$tag:$choice"),
                    colors = if (isGray(choice)) gray else MenuDefaults.itemColors(),
                )
            }
        }
    }
}

/** Something heard, switched [on] or off, and how loud it is while on, as [VolumeSlider] has it, on one row. The switch is tagged [tag]. */
@Composable
fun VolumeRow(label: String, loudness: String, on: Boolean, volume: Float, tag: String, onSwitch: (Boolean) -> Unit, onVolume: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        // Its words switch it as a SwitchRow's do, and are read out as the switch, once: around the slider too, they would take it in
        Box(Modifier.weight(2f).switching(on, tag, onSwitch = onSwitch), contentAlignment = Alignment.CenterStart) {
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
        VolumeSlider(loudness, on, volume, tag, Modifier.weight(3f), onVolume)
        Switch(on, onSwitch, Modifier.clearAndSetSemantics {})
    }
}

/** How loud something is, of [CueSettings.volumes] in steps of a tenth, to choose while it is [on]. It is read out as [loudness], and tagged after its [tag]. */
@Composable
fun VolumeSlider(loudness: String, on: Boolean, volume: Float, tag: String, modifier: Modifier, onVolume: (Float) -> Unit) {
    val touches = remember { MutableInteractionSource() }
    val state = remember { SliderState(volume, steps = 8, trackRange = CueSettings.volumes) }
    state.value = volume

    Slider(
        state,
        onVolume,
        modifier.systemGestureExclusion().testTag("${tag}Volume").semantics {
            contentDescription = loudness
            // Or the lowest is read out as 0%, which it is not
            stateDescription = "${(volume * 100).roundToInt()}%"
        },
        on,
        interactionSource = touches,
        // Material's own is so thin that at its loudest half of a finger on it is past the slider
        thumb = { SliderDefaults.Thumb(touches, enabled = on, thumbSize = DpSize(20.dp, 20.dp)) },
    )
}

/** More than this many side by side leave a phone's width too little room for each. */
private const val MOST_IN_A_ROW = 7

/** With more than this many, three digits and a check mark are wider than one of them on a small phone. */
private const val MOST_WITH_CHECK = 4

/** A few short [choices] side by side, in as many rows as they need, of which one is [chosen]. */
@Composable
fun <T> Choices(
    tag: String,
    choices: List<T>,
    chosen: T,
    modifier: Modifier = Modifier,
    title: @Composable (T) -> String = { it.toString() },
    onChoose: (T) -> Unit,
) {
    val rows = choices.chunked(MOST_IN_A_ROW)
    val isCrowded = choices.size > MOST_WITH_CHECK

    // All in a row are as tall as the tallest. The room Material keeps around each to touch it is kept around the rows instead, or they would fill it
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Column(modifier.then(if (rows.size > 1) Modifier.fillMaxWidth() else Modifier.width(IntrinsicSize.Min)).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in rows) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    row.forEachIndexed { position, choice ->
                        SegmentedButton(
                            selected = choice == chosen,
                            onClick = { onChoose(choice) },
                            shape = SegmentedButtonDefaults.itemShape(position, row.size),
                            modifier = Modifier.fillMaxHeight().testTag("$tag:$choice"),
                            contentPadding = if (isCrowded) PaddingValues(horizontal = 4.dp, vertical = 8.dp) else SegmentedButtonDefaults.ContentPadding,
                            icon = { if (!isCrowded) SegmentedButtonDefaults.Icon(choice == chosen) },
                        ) {
                            // The row is as narrow as its words allow, so they ask for one line
                            Text(title(choice), Modifier.width(IntrinsicSize.Max))
                        }
                    }
                    // A shorter last row keeps to the columns above it
                    repeat(rows.first().size - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
