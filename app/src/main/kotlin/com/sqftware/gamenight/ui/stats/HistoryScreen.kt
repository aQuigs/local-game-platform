package com.sqftware.gamenight.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.HistoryFilter
import com.sqftware.gamenight.platform.HouseRule
import com.sqftware.gamenight.platform.NO_CHOICE
import com.sqftware.gamenight.platform.Narrowed
import com.sqftware.gamenight.platform.PastGame
import com.sqftware.gamenight.platform.houseRule
import com.sqftware.gamenight.platform.narrowed
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.toggled
import com.sqftware.gamenight.table.written
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.FilterButton
import com.sqftware.gamenight.ui.FiltersOn
import com.sqftware.gamenight.ui.GamePicture
import com.sqftware.gamenight.ui.Heading
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.MenuRow
import com.sqftware.gamenight.ui.On
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Picks
import com.sqftware.gamenight.ui.SwitchRow
import com.sqftware.gamenight.ui.choice
import com.sqftware.gamenight.ui.phone.phone
import com.sqftware.gamenight.ui.setup.seatName
import com.sqftware.gamenight.ui.table.nth

/** As many as are drawn at once, since a page draws all it has. */
private const val A_FEW = 20

/** How many friends there are to pick from at first. */
private const val CLOSEST = 12

/** What a score says of itself that anyone would know without. */
private val Plain = Regex("^(Score|Points|Total) ")

/** The [past] games that ended on this phone, the last one first, narrowed at first to those that all of [with] were in. The [games] say how good their scores are. */
@Composable
fun HistoryScreen(past: List<PastGame>, games: List<Game<*>>, with: Set<String> = emptySet(), onBack: () -> Unit) {
    var asked by rememberSerializable(stateSerializer = HistoryFilter.serializer()) { mutableStateOf(HistoryFilter(players = with)) }
    var many by rememberSaveable(asked) { mutableIntStateOf(A_FEW) }
    val left = remember(past, asked) { past.narrowed(asked, games) }
    val shown = left.shown
    // What was asked for and no game has is given up, or it would come back by itself
    val filter = left.filter
    val game = games.firstOrNull { it.name == filter.game }

    Page(
        stringResource(R.string.history_title),
        onBack,
        beside = { if (past.isNotEmpty()) FilterButton(filter.isOn, shown.size, onClear = { asked = HistoryFilter() }) { Filters(past, game, left, with) { asked = it } } },
    ) {
        if (filter.isOn) On(filter, game) { asked = it }
        // Which the filters say one by one, however many there are
        if (filter.bestFirst && left.isPart) Caption(game.said(left.rules), mostLines = 3)

        when {
            past.isEmpty() -> Caption(stringResource(R.string.history_empty))
            shown.isEmpty() -> Caption(stringResource(R.string.search_none))
            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                shown.take(many).forEachIndexed { index, past ->
                    key(past.match) {
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        Entry(past)
                    }
                }
                if (shown.size > many) TextButton(onClick = { many += A_FEW }, Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.history_more)) }
            }
        }
    }
}

/** Those of the [rules] that a game was played by that are not the usual ones. */
@Composable
private fun Game<*>?.said(rules: Map<String, String>): String {
    if (rules.isEmpty()) return stringResource(R.string.history_unknown)

    val usual = this?.options?.written(Rules.DEFAULT).orEmpty()

    return rules.filter { (rule, choice) -> usual[rule] != choice }.map { (rule, choice) -> said(rule, choice) }.joinToString().ifEmpty { stringResource(R.string.history_usual) }
}

@Composable
private fun Game<*>?.said(rule: String, choice: String): String {
    val told = houseRule(rule, choice)
    val label = LocalWording.current.of(told.label)

    return if (told is HouseRule.Switch && told.on) label else stringResource(R.string.history_rule, label, choiceSaid(rule, choice))
}

@Composable
private fun Game<*>?.choiceSaid(rule: String, choice: String): String = if (choice == NO_CHOICE) stringResource(R.string.history_no_choice) else houseRule(rule, choice).choice()

/** What the [past] games can be narrowed by, of which so many are [left], at a table [with] these. The house rules are of the [game] picked, and only those that it was not always played by. */
@Composable
private fun Filters(past: List<PastGame>, game: Game<*>?, left: Narrowed, with: Set<String>, onFilter: (HistoryFilter) -> Unit) {
    val filter = left.filter
    val wording = LocalWording.current
    val any = stringResource(R.string.history_any)
    val played = remember(past) { listOf(null) + past.map { it.game }.distinct().sortedBy(wording::of) }
    // Whoever is at the table comes first, then whom this phone's player plays with most
    val friends = remember(past) { (with + past.flatMap { it.others }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }).distinct() }

    MenuRow(stringResource(R.string.history_game), "history.game", played, filter.game, { it?.let(wording::of) ?: any }) { onFilter(filter.of(it)) }
    if (friends.isNotEmpty()) Column {
        var many by rememberSaveable { mutableIntStateOf(maxOf(CLOSEST, with.size)) }

        Picks(R.string.history_players, friends.take(many), filter.players, { it }) { onFilter(filter.copy(players = filter.players.toggled(it))) }
        if (friends.size > many) TextButton(onClick = { many += CLOSEST }) { Text(stringResource(R.string.history_more)) }
    }
    SwitchRow(stringResource(R.string.history_best), filter.bestFirst, "history.best", enabled = left.isScored || filter.bestFirst) { onFilter(filter.copy(bestFirst = it)) }
    if (left.choices.isNotEmpty()) Column {
        Heading(stringResource(R.string.setup_house_rules))
        for ((rule, choices) in left.choices) RuleFilter(game, rule, choices, left.rules[rule], filter, onFilter)
    }
}

/** Which of the [choices] of a [rule] games were played by, of which this one is [chosen] if any. The best scores are always of one, or of games where it made no difference. */
@Composable
private fun RuleFilter(game: Game<*>?, rule: String, choices: List<String>, chosen: String?, filter: HistoryFilter, onFilter: (HistoryFilter) -> Unit) {
    val none = stringResource(if (filter.bestFirst) R.string.history_no_difference else R.string.history_any_choice)
    val titles = choices.associateWith { game.choiceSaid(rule, it) }

    MenuRow(LocalWording.current.of(game.houseRule(rule, choices.first()).label), rule, if (filter.bestFirst) choices else listOf(null) + choices, chosen, { titles[it] ?: none }) {
        onFilter(filter.playedBy(rule, it))
    }
}

/** What the [filter] narrows the games by, each to be taken off by a touch. */
@Composable
private fun On(filter: HistoryFilter, game: Game<*>?, onFilter: (HistoryFilter) -> Unit) = FiltersOn {
    filter.game?.let { On(LocalWording.current.of(it)) { onFilter(filter.of(null)) } }
    if (filter.bestFirst) On(stringResource(R.string.history_best)) { onFilter(filter.copy(bestFirst = false)) }
    for (player in filter.players) On(player) { onFilter(filter.copy(players = filter.players - player)) }
    for ((rule, choice) in filter.rules) On(game.said(rule, choice)) { onFilter(filter.playedBy(rule, null)) }
}

/** What was played, when, and who came in which place with what score, as the result of it had them. */
@Composable
private fun Entry(past: PastGame) = Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp)) {
    val names = past.players.mapIndexed { index, name -> name.ifEmpty { seatName(Seat(index)) } }
    val places = past.outcome.places
    // As wide as any place is at the size of its text, for the names to line up
    val wide = with(LocalDensity.current) { MaterialTheme.typography.bodyMedium.fontSize.toDp() } * 2.2f

    GamePicture(past.game, Modifier.size(32.dp))

    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(LocalWording.current.of(past.game), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Caption(phone().dayOf(past.at))
        }

        places.forEachIndexed { place, seats ->
            val weight = if (places.size > 1 && past.own in seats) FontWeight.Bold else FontWeight.Normal
            val isSide = places.size > 1 && place !in past.outcome.tied

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // One place for all is a draw, or a game that they won or lost together
                if (places.size > 1) Text(nth(place), Modifier.widthIn(min = wide), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                Text(seats.sortedBy { it.index }.joinToString(if (isSide) " & " else ", ") { names[it.index] }, Modifier.weight(1f), fontWeight = weight, style = MaterialTheme.typography.bodyMedium)
                past.scores.getOrNull(place)?.let { Text(it.replace(Plain, ""), fontWeight = weight, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}
