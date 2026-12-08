package com.sqftware.gamenight.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.Screen
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.Choices
import com.sqftware.gamenight.ui.GameTitle
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.SwitchRow

/** The house rules, whatever the game declares, and where its players sit. */
@Composable
fun SetupScreen(setup: Screen.Setup, onChange: (Screen.Setup) -> Unit, onInvite: () -> Unit, onDeal: () -> Unit, onBack: () -> Unit) {
    val game = setup.game

    BackHandler(onBack = onBack)

    Page(
        footer = {
            Caption(stringResource(R.string.setup_nearby_text))
            if (setup.unopened) {
                Caption(stringResource(R.string.setup_unopened), error = true)
            }
            Button(onClick = onInvite, Modifier.fillMaxWidth()) { Text(stringResource(R.string.setup_invite)) }

            if (setup.sharesOnePhone) {
                Caption(stringResource(R.string.setup_here_text), Modifier.padding(top = 8.dp))
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.setup_players), style = MaterialTheme.typography.titleMedium)
                        Choices("players", game.players.toList(), setup.players) { onChange(setup.copy(players = it)) }
                    }
                    OutlinedButton(onClick = onDeal) { Text(stringResource(R.string.deal)) }
                }
            }

            TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
        },
    ) {
        GameTitle(game.name, game.guide(setup.rules))

        if (game.options.isNotEmpty()) {
            Text(stringResource(R.string.setup_house_rules), style = MaterialTheme.typography.titleLarge)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (option in game.options) {
                    RuleChoice(option, setup.rules) { onChange(setup.copy(rules = it)) }
                }
            }
        }
    }
}

@Composable
private fun RuleChoice(option: RuleOption<*>, rules: Rules, onRules: (Rules) -> Unit) = when (option) {
    is RuleOption.Switch -> SwitchRow(option.label, rules[option], option.key) { onRules(rules.with(option, it)) }

    is RuleOption.Pick -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(option.label, style = MaterialTheme.typography.titleMedium)
        Choices(option.key, option.choices, rules[option]) { onRules(rules.with(option, it)) }
    }
}
