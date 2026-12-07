package com.sqftware.gamenight.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.ui.GameTitle
import com.sqftware.gamenight.ui.Page

/**
 * Sets a game up before anyone is dealt in: the house rules, and where its players sit. It draws whatever options the
 * game declares, so a game gets its rule setup without a screen of its own. [players] counts only a game shared on this
 * phone, since a table opened to phones nearby is played by whoever joins it. [unopened] says such a table could not be
 * opened. Sharing this phone is offered only for a game that [sharesOnePhone].
 */
@Composable
fun SetupScreen(
    game: Game<*, *, *>,
    players: Int,
    rules: Rules,
    unopened: Boolean,
    sharesOnePhone: Boolean,
    onPlayers: (Int) -> Unit,
    onRules: (Rules) -> Unit,
    onInvite: () -> Unit,
    onDeal: () -> Unit,
    onBack: () -> Unit,
) {
    Page(
        footer = {
            Caption(stringResource(R.string.setup_nearby_text))
            if (unopened) {
                Text(stringResource(R.string.setup_unopened), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            Button(onClick = onInvite, Modifier.fillMaxWidth()) { Text(stringResource(R.string.setup_invite)) }

            if (sharesOnePhone) {
                Caption(stringResource(R.string.setup_here_text), Modifier.padding(top = 8.dp))
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.setup_players), style = MaterialTheme.typography.titleMedium)
                        Choices("players", game.players.toList(), players, onPlayers)
                    }
                    OutlinedButton(onClick = onDeal) { Text(stringResource(R.string.setup_deal)) }
                }
            }

            TextButton(onClick = onBack) { Text(stringResource(R.string.setup_back)) }
        },
    ) {
        GameTitle(game.name, game.guide(rules))

        if (game.options.isNotEmpty()) {
            Text(stringResource(R.string.setup_house_rules), style = MaterialTheme.typography.titleLarge)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (option in game.options) {
                    RuleChoice(option, rules, onRules)
                }
            }
        }
    }
}

@Composable
private fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Kept apart from [SetupScreen] so each option's own choice type is known while its choices are drawn. */
@Composable
private fun <T : Any> RuleChoice(option: RuleOption<T>, rules: Rules, onRules: (Rules) -> Unit) {
    val chosen = rules[option]
    val onChoose = { choice: T -> onRules(rules.with(option, choice)) }

    if (chosen is Boolean) {
        // Read out and touched as one thing, however far apart its words and its switch are
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(option.key)
                .toggleable(chosen, role = Role.Switch) { on -> onChoose(option.choices.first { it == on }) },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(option.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Switch(chosen, onCheckedChange = null)
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(option.label, style = MaterialTheme.typography.titleMedium)
            Choices(option.key, option.choices, chosen, onChoose)
        }
    }
}

@Composable
private fun <T : Any> Choices(tag: String, choices: List<T>, chosen: T, onChoose: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow {
        choices.forEachIndexed { position, choice ->
            SegmentedButton(
                selected = choice == chosen,
                onClick = { onChoose(choice) },
                shape = SegmentedButtonDefaults.itemShape(position, choices.size),
                modifier = Modifier.testTag("$tag:$choice"),
            ) {
                Text(choice.toString())
            }
        }
    }
}
