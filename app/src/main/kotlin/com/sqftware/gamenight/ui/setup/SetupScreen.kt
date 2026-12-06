package com.sqftware.gamenight.ui.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
    Page(spacing = 20.dp) {
        GameTitle(game.name, game.guide(rules))

        if (game.options.isNotEmpty()) {
            Text(stringResource(R.string.setup_house_rules), style = MaterialTheme.typography.titleLarge)
            for (option in game.options) {
                RuleChoice(option, rules, onRules)
            }
        }

        WayToPlay(stringResource(R.string.setup_nearby), stringResource(R.string.setup_nearby_text)) {
            if (unopened) {
                Text(stringResource(R.string.setup_unopened), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            Button(onClick = onInvite, Modifier.fillMaxWidth()) { Text(stringResource(R.string.setup_invite)) }
        }

        if (sharesOnePhone) {
            WayToPlay(stringResource(R.string.setup_here), stringResource(R.string.setup_here_text)) {
                Choice(stringResource(R.string.setup_players), "players", game.players.toList(), players, onPlayers)
                // Drawn in the stronger outline: on a card the usual one all but disappears, and the button reads as switched off
                OutlinedButton(onClick = onDeal, Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Text(stringResource(R.string.setup_deal))
                }
            }
        }

        TextButton(onClick = onBack) { Text(stringResource(R.string.setup_back)) }
    }
}

/** One of the ways to start the game, set apart so that what is chosen inside it plainly belongs to it alone. */
@Composable
private fun WayToPlay(title: String, text: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            content()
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
                    Text(choice.shown())
                }
            }
        }
    }
}

/** A choice as its button says it. A rule that is on or off is offered in those words, in the player's language. */
@Composable
private fun Any.shown(): String = when (this) {
    true -> stringResource(R.string.setup_on)
    false -> stringResource(R.string.setup_off)
    else -> toString()
}
