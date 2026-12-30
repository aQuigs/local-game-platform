package com.sqftware.gamenight.ui.setup

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.Screen
import com.sqftware.gamenight.platform.Examples
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.canSeatMore
import com.sqftware.gamenight.table.offered
import com.sqftware.gamenight.table.playedBy
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sharers
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.Choices
import com.sqftware.gamenight.ui.GuideButton
import com.sqftware.gamenight.ui.Heading
import com.sqftware.gamenight.ui.LocalExample
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.MenuRow
import com.sqftware.gamenight.ui.NameDialog
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Panel
import com.sqftware.gamenight.ui.SeatMore
import com.sqftware.gamenight.ui.SwitchRow
import com.sqftware.gamenight.ui.startOf

/** A game's house rules, and who plays it on this phone. [onTell] tells the player something in passing. */
@Composable
fun SetupScreen(setup: Screen.Setup, onChange: (Screen.Setup) -> Unit, onInvite: () -> Unit, onDeal: (Screen.Setup) -> Unit, onBack: () -> Unit, onTell: (String) -> Unit) {
    val game = setup.game
    val back = { if (setup.sharing) onChange(setup.copy(sharing = false)) else onBack() }

    GamePage(
        game,
        setup.rules,
        setup.sharers,
        back,
        { onChange(setup.copy(rules = it)) },
        onTell,
        footer = {
            if (setup.sharing) {
                Button(onClick = { onDeal(setup) }, Modifier.fillMaxWidth()) { Text(startOf(game)) }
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
        },
        sharing = setup.sharing,
    ) {
        if (setup.sharing) {
            Sharers(setup, onChange)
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

/**
 * The page of [setup]'s game, as played by so many [players] if that is known, maybe [sharing] this phone, from setting it up to waiting at its table: its picture, name and how to play it
 * at the head of it, then [content] over its house rules, which [onChange] changes, and its [footer]. [onTell] tells the player something in passing.
 */
@Composable
fun GamePage(
    game: Game<*>,
    rules: Rules,
    players: Int?,
    onBack: () -> Unit,
    onRules: (Rules) -> Unit,
    onTell: (String) -> Unit,
    footer: @Composable ColumnScope.() -> Unit,
    sharing: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val played = rules.playedBy(game, players, sharing)

    Page(
        LocalWording.current.of(game.name),
        onBack,
        game.name,
        beside = {
            CompositionLocalProvider(LocalExample provides remember(game, played, players) { suspend { Examples.of(game, played, players) } }) {
                GuideButton(game.name, remember(game, played) { game.guide(played) })
            }
        },
        footer = footer,
    ) {
        content()

        if (game.options.isNotEmpty()) {
            val offered = game.offered(played)
            // Too few to start say nothing of how many will play, so what is for more of them may be chosen
            val playing = players?.takeIf { it >= game.players.first }

            Panel(stringResource(R.string.setup_house_rules)) {
                Column {
                    game.options.forEachIndexed { index, option ->
                        if (index > 0) HorizontalDivider()
                        RuleChoice(option, rules, played, playing, sharing, enabled = option in offered, onTell, onRules)
                    }
                }
            }
        }
    }
}

/** Who plays on this phone, how many and what each is called. */
@Composable
private fun Sharers(setup: Screen.Setup, onChange: (Screen.Setup) -> Unit) {
    val game = setup.game

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading(stringResource(R.string.setup_players))
        Caption(stringResource(if (game.isPassedAround) R.string.setup_pass_text else R.string.setup_here_text))
        Choices("players", game.sharers(setup.seatsMore), setup.players) { onChange(setup.copy(players = it)) }
        if (game.canSeatMore) SeatMore(game, setup.seatsMore) { onChange(setup.copy(seatsMore = it)) }
        Names(setup, onChange)
    }
}

/** What the player in [seat] goes by on a phone they share. */
@Composable
fun Screen.Setup.nameOf(seat: Seat): String = names[seat] ?: seatName(seat)

@Composable
internal fun seatName(seat: Seat) = stringResource(R.string.player_name, seat.index + 1)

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

/** One of the [rules] chosen, as it is [played] by so many [players] if that is known, maybe [sharing] this phone. A choice that cannot be made is gray, and touching it says why. */
@Composable
private fun RuleChoice(option: RuleOption<*>, rules: Rules, played: Rules, players: Int?, sharing: Boolean, enabled: Boolean, onTell: (String) -> Unit, onRules: (Rules) -> Unit) {
    val resources = LocalResources.current

    fun <T : Any> RuleOption<T>.refusalByNumber(choice: T, said: String): String? = limit(choice, players)?.let { limit ->
        resources.getQuantityString(if (limit < players!!) R.plurals.setup_too_many else R.plurals.setup_too_few, limit, limit, label, said)
    }

    when (option) {
        is RuleOption.Switch -> {
            val isOn = played[option]
            val refusal = option.refusalByNumber(!isOn, resources.getString(if (isOn) R.string.how_to_play_off else R.string.how_to_play_on))

            SwitchRow(option.label, isOn, option.key, enabled = enabled, isGray = refusal != null) { refusal?.let(onTell) ?: onRules(rules.with(option, it)) }
        }

        is RuleOption.Pick -> {
            // Why it cannot be chosen, if it cannot
            fun refusal(choice: Int): String? {
                if (sharing && choice in option.apart) return resources.getString(R.string.setup_apart, option.label, option.said(choice))

                return option.refusalByNumber(choice, option.said(choice)) ?: option.part?.run {
                    needs(choice, played)?.let { resources.getString(R.string.setup_too_much, option.label, option.said(choice), whole.label, whole.said(it)) }
                }
            }

            MenuRow(option.label, option.key, option.choices, played[option], title = option::said, enabled = enabled, isGray = { refusal(it) != null }) { choice ->
                refusal(choice)?.let(onTell) ?: onRules(rules.with(option, choice))
            }
        }
    }
}
