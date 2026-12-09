package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

private const val GRAY = 0.38f

/** Something to turn on or off, read out and touched as one thing, however far apart its words and its switch are. */
@Composable
fun SwitchRow(label: String, on: Boolean, tag: String, enabled: Boolean = true, onSwitch: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(tag)
            .toggleable(on, enabled, Role.Switch, onValueChange = onSwitch),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f).alpha(if (enabled) 1f else GRAY), style = MaterialTheme.typography.titleMedium)
        Switch(on, onCheckedChange = null, enabled = enabled)
    }
}

/** A few short [choices] side by side, of which one is [chosen]. One that [isGray] can still be touched, to be told why. */
@Composable
fun <T> Choices(
    tag: String,
    choices: List<T>,
    chosen: T,
    modifier: Modifier = Modifier,
    title: @Composable (T) -> String = { it.toString() },
    isGray: (T) -> Boolean = { false },
    onChoose: (T) -> Unit,
) {
    val plain = SegmentedButtonDefaults.colors()
    val gray = plain.copy(inactiveContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = GRAY))

    SingleChoiceSegmentedButtonRow(modifier) {
        choices.forEachIndexed { position, choice ->
            SegmentedButton(
                selected = choice == chosen,
                onClick = { onChoose(choice) },
                shape = SegmentedButtonDefaults.itemShape(position, choices.size),
                modifier = Modifier.testTag("$tag:$choice"),
                colors = if (isGray(choice)) gray else plain,
            ) {
                Text(title(choice))
            }
        }
    }
}
