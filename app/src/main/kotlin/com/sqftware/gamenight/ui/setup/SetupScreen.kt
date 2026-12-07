package com.sqftware.gamenight.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules

/**
 * Sets a table up before the deal: how many play, and the house rules. It draws whatever options the game declares, so a
 * game gets its rule setup without a screen of its own.
 */
@Composable
fun SetupScreen(
    game: Game<*, *, *>,
    players: Int,
    rules: Rules,
    onPlayers: (Int) -> Unit,
    onRules: (Rules) -> Unit,
    onDeal: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(game.name, style = MaterialTheme.typography.displaySmall)

        Choice(stringResource(R.string.setup_players), "players", game.players.toList(), players, onPlayers)

        if (game.options.isNotEmpty()) {
            Text(stringResource(R.string.setup_house_rules), style = MaterialTheme.typography.titleLarge)
            for (option in game.options) {
                RuleChoice(option, rules, onRules)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
            OutlinedButton(onClick = onBack) { Text(stringResource(R.string.setup_back)) }
            Button(onClick = onDeal) { Text(stringResource(R.string.setup_deal)) }
        }
    }
}

/** Kept apart from [SetupScreen] so each option's own choice type is known while its buttons are drawn. */
@Composable
private fun <T : Any> RuleChoice(option: RuleOption<T>, rules: Rules, onRules: (Rules) -> Unit) {
    Choice(option.label, option.key, option.choices, rules[option]) { onRules(rules.with(option, it)) }
}

@Composable
private fun <T : Any> Choice(label: String, tag: String, choices: List<T>, chosen: T, onChoose: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium)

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
}
