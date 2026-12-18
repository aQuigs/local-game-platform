package com.sqftware.gamenight.ui.setup

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.Screen
import com.sqftware.gamenight.platform.Examples
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.Choices
import com.sqftware.gamenight.ui.GameTitle
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.LocalExample
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.MenuRow
import com.sqftware.gamenight.ui.NameDialog
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Panel
import com.sqftware.gamenight.ui.SwitchRow
import com.sqftware.gamenight.ui.startOf

/** A game's house rules, and where its players sit. [onTell] tells the player something in passing. */
@Composable
fun SetupScreen(setup: Screen.Setup, onChange: (Screen.Setup) -> Unit, onInvite: () -> Unit, onDeal: (Screen.Setup) -> Unit, onBack: () -> Unit, onTell: (String) -> Unit) {
    val game = setup.game
    val back = { if (setup.sharing) onChange(setup.copy(sharing = false)) else onBack() }

    HouseRulesPage(setup, setup.sharers, onChange, back, onTell) {
        if (setup.sharing) {
            Sharing(setup, onChange, onDeal = { onDeal(setup) })
        } else {
            if (setup.unopened) {
                Caption(stringResource(R.string.setup_unopened), error = true)
            }

            // Equally tall, however many lines each one's words take
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WayToPlay(R.drawable.ic_phones, R.string.setup_invite, isMain = true, onClick = onInvite)

                if (game.takesTurns) {
                    WayToPlay(R.drawable.ic_pass_phone, R.string.setup_share) { onChange(setup.copy(sharing = true)) }
                }
                if (1 in game.players) {
                    WayToPlay(R.drawable.ic_person, R.string.setup_alone) { onDeal(setup.copy(players = 1)) }
                }
            }
        }
    }
}

/** One of the ways a game can be played, side by side with the others, as a [picture] over a few [words]. */
@Composable
private fun RowScope.WayToPlay(@DrawableRes picture: Int, @StringRes words: Int, isMain: Boolean = false, onClick: () -> Unit) {
    Card(
        onClick,
        Modifier.weight(1f).fillMaxHeight(),
        colors = if (isMain) CardDefaults.cardColors(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary) else CardDefaults.outlinedCardColors(),
        border = CardDefaults.outlinedCardBorder().takeUnless { isMain },
    ) {
        Column(Modifier.fillMaxSize().padding(8.dp), Arrangement.spacedBy(4.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Icon(painterResource(picture), contentDescription = null, Modifier.size(32.dp))
            Text(stringResource(words), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

/** As [SetupScreen], for the next game at a table that is already open, where so many are [seated]. */
@Composable
fun NextSetupScreen(setup: Screen.Setup, seated: Int, onChange: (Screen.Setup) -> Unit, onDeal: () -> Unit, onWait: () -> Unit, onBack: () -> Unit, onTell: (String) -> Unit) {
    val takes = setup.game.players

    KeepScreenOn()

    HouseRulesPage(setup, seated, onChange, onBack, onTell) {
        if (seated in takes) {
            Button(onClick = onDeal, Modifier.fillMaxWidth()) { Text(pluralStringResource(if (setup.game.deals) R.plurals.next_deal else R.plurals.next_start, seated, seated)) }
        }
        if (seated < takes.last) {
            OutlinedButton(onClick = onWait, Modifier.fillMaxWidth()) { Text(stringResource(R.string.next_wait)) }
        }
        // Someone may sit down while the rules are set
        if (seated > takes.last) {
            Caption(pluralStringResource(R.plurals.next_too_many, seated, LocalWording.current.of(setup.game.name), seated), error = true)
        }
    }
}

/** The house rules, whatever the game declares, for so many [players] if that is known, over what can be done [next]. */
@Composable
private fun HouseRulesPage(setup: Screen.Setup, players: Int?, onChange: (Screen.Setup) -> Unit, onBack: () -> Unit, onTell: (String) -> Unit, next: @Composable ColumnScope.() -> Unit) {
    val game = setup.game
    val played = setup.playedBy(players)

    BackHandler(onBack = onBack)

    Page(
        footer = {
            next()
            TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
        },
    ) {
        CompositionLocalProvider(LocalExample provides remember(game, played, players) { suspend { Examples.of(game, played, players) } }) {
            GameTitle(game.name, game.guide(played))
        }

        if (game.options.isNotEmpty()) {
            Panel(stringResource(R.string.setup_house_rules)) {
                Column {
                    game.options.forEachIndexed { index, option ->
                        if (index > 0) HorizontalDivider()
                        RuleChoice(option, setup.rules, played, players, onTell) { onChange(setup.copy(rules = it)) }
                    }
                }
            }
        }
    }
}

/** Who plays on this phone, asked apart from the house rules to leave those the room. */
@Composable
private fun Sharing(setup: Screen.Setup, onChange: (Screen.Setup) -> Unit, onDeal: () -> Unit) {
    val game = setup.game

    Caption(stringResource(if (game.isPassedAround) R.string.setup_pass_text else R.string.setup_here_text))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.setup_players), style = MaterialTheme.typography.titleMedium)
        Choices("players", game.players.filter { it > 1 }, setup.players) { onChange(setup.copy(players = it)) }
    }
    Names(setup, onChange)
    Button(onClick = onDeal, Modifier.fillMaxWidth()) { Text(startOf(game)) }
}

/** What the player in [seat] goes by on a phone they share. */
@Composable
fun Screen.Setup.nameOf(seat: Seat): String = names[seat] ?: seatName(seat)

@Composable
private fun seatName(seat: Seat) = stringResource(R.string.player_name, seat.index + 1)

/** Who shares this phone, each touched to change what they are called. */
@Composable
private fun Names(setup: Screen.Setup, onChange: (Screen.Setup) -> Unit) {
    var naming by rememberSaveable { mutableStateOf<Int?>(null) }

    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (seat in seats(setup.players)) {
            AssistChip(onClick = { naming = seat.index }, label = { Text(setup.nameOf(seat)) })
        }
    }

    naming?.let(::Seat)?.let { seat ->
        NameDialog(
            stringResource(R.string.name_seat, seatName(seat)),
            setup.names[seat].orEmpty(),
            stringResource(R.string.name_seat_help, seatName(seat)),
            stringResource(R.string.cancel),
            onSave = { typed ->
                val name = typed.trim()

                naming = null
                onChange(setup.copy(names = if (name.isEmpty()) setup.names - seat else setup.names + (seat to name)))
            },
            onDismiss = { naming = null },
        )
    }
}

/** One of the [rules] chosen, as it is [played] by so many [players] if that is known. A choice not enough for them is gray, and touching it says why. */
@Composable
private fun RuleChoice(option: RuleOption<*>, rules: Rules, played: Rules, players: Int?, onTell: (String) -> Unit, onRules: (Rules) -> Unit) {
    val resources = LocalResources.current
    fun <T : Any> RuleOption<T>.most(choice: T) = players?.let { limit(choice, it) }
    fun <T : Any> RuleOption<T>.chosen(choice: T, said: String) = when (val most = most(choice)) {
        null -> onRules(rules.with(this, choice))
        else -> onTell(resources.getQuantityString(R.plurals.setup_too_many, most, most, label, said))
    }

    when (option) {
        is RuleOption.Switch -> SwitchRow(option.label, played[option], option.key, isGray = option.most(true) != null) {
            option.chosen(it, resources.getString(if (it) R.string.how_to_play_on else R.string.how_to_play_off))
        }

        is RuleOption.Pick -> MenuRow(option.label, option.key, option.choices, played[option], title = option::said, isGray = { option.most(it) != null }) { option.chosen(it, option.said(it)) }
    }
}
