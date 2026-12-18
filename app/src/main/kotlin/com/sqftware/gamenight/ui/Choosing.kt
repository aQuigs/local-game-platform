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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.platform.CueSettings
import java.text.NumberFormat

private const val GRAY = 0.38f

/** Something to turn on or off, read out and touched as one thing, however far apart its words and its switch are. One that [isGray] can still be touched, to be told why. */
@Composable
fun SwitchRow(label: String, on: Boolean, tag: String, enabled: Boolean = true, isGray: Boolean = false, onSwitch: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(tag)
            .toggleable(on, enabled, Role.Switch, onValueChange = onSwitch),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f).alpha(if (enabled && !isGray) 1f else GRAY), style = MaterialTheme.typography.titleMedium)
        Switch(on, onCheckedChange = null, enabled = enabled && !isGray)
    }
}

/** One of a few [choices] to pick from a menu, which shows beside its [label] the one [chosen]. One that [isGray] can still be touched, to be told why. */
@Composable
fun <T> MenuRow(label: String, tag: String, choices: List<T>, chosen: T, title: (T) -> String, isGray: (T) -> Boolean = { false }, onChoose: (T) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val gray = MenuDefaults.itemColors(textColor = MaterialTheme.colorScheme.onSurface.copy(alpha = GRAY))

    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)

        Box {
            TextButton(onClick = { isOpen = true }, Modifier.testTag(tag)) {
                Text(title(chosen))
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
}

/** How loud something is to be, of [CueSettings.volumes] in steps of a tenth. */
@Composable
fun VolumeRow(label: String, volume: Float, tag: String, enabled: Boolean, onChange: (Float) -> Unit) {
    val touches = remember { MutableInteractionSource() }
    val state = remember { SliderState(volume, steps = 8, trackRange = CueSettings.volumes) }
    state.value = volume

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(2f).alpha(if (enabled) 1f else GRAY), style = MaterialTheme.typography.titleMedium)
        Slider(
            state,
            onChange,
            Modifier.weight(3f).systemGestureExclusion().testTag(tag).semantics {
                contentDescription = label
                // Or the lowest is read out as 0%, which it is not
                stateDescription = NumberFormat.getPercentInstance().format(volume)
            },
            enabled,
            interactionSource = touches,
            // Material's own is so thin that at its loudest half of a finger on it is past the slider
            thumb = { SliderDefaults.Thumb(touches, enabled = enabled, thumbSize = DpSize(20.dp, 20.dp)) },
        )
    }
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
