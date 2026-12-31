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
import com.sqftware.gamenight.platform.PastGame
import com.sqftware.gamenight.platform.WayPlayed
import com.sqftware.gamenight.platform.shownBy
import com.sqftware.gamenight.platform.ways
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.toggled
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.FilterButton
import com.sqftware.gamenight.ui.FiltersOn
import com.sqftware.gamenight.ui.GamePicture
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

/** What a score says of itself that anyone would know without. */
private val Plain = Regex("^(Score|Points|Total) ")

/** The [past] games that ended on this phone, the last one first, narrowed at first to those that all of [with] were in. The [games] say how good their scores are. */
@Composable
fun HistoryScreen(past: List<PastGame>, games: List<Game<*>>, with: Set<String> = emptySet(), onBack: () -> Unit) {
    var filter by rememberSerializable(stateSerializer = HistoryFilter.serializer()) { mutableStateOf(HistoryFilter(players = with)) }
    var many by rememberSaveable(filter) { mutableIntStateOf(A_FEW) }
    val shown = remember(past, filter) { past.shownBy(filter, games) }
    val ways = remember(past, filter) { past.ways(filter, games) }.associateWith { it.said() }
    val way = filter.shown(ways.keys)

    Page(
        stringResource(R.string.history_title),
        onBack,
        beside = { if (past.isNotEmpty()) FilterButton(filter.isOn, shown.size, onClear = { filter = HistoryFilter() }) { Filters(past, games, ways, way, filter) { filter = it } } },
    ) {
        if (filter.isOn) On(filter, ways[way].takeIf { ways.size > 1 }) { filter = it }

        when {
            past.isEmpty() -> Caption(stringResource(R.string.history_empty))
            shown.isEmpty() -> Caption(stringResource(R.string.search_none))
            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                shown.take(many).forEachIndexed { index, game ->
                    key(game.match) {
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        Entry(game)
                    }
                }
                if (shown.size > many) TextButton(onClick = { many += A_FEW }, Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.history_more)) }
            }
        }
    }
}

/** Its house rules that were not the usual ones. */
@Composable
private fun WayPlayed.said(): String {
    if (!isKnown) return stringResource(R.string.history_unknown)

    val wording = LocalWording.current
    val rules = unusual.map { rule -> if (rule is HouseRule.Switch && rule.on) wording.of(rule.label) else stringResource(R.string.history_rule, wording.of(rule.label), rule.choice()) } +
        without.map { stringResource(R.string.history_without, wording.of(it)) } +
        another.map { (key, choice) -> stringResource(R.string.history_rule, key.substringAfterLast('.'), choice) }

    return rules.joinToString().ifEmpty { stringResource(R.string.history_usual) }
}

/** The [ways] are those that the game picked was played, each in words, of which [way] is shown. */
@Composable
private fun Filters(past: List<PastGame>, games: List<Game<*>>, ways: Map<WayPlayed, String>, way: WayPlayed?, filter: HistoryFilter, onFilter: (HistoryFilter) -> Unit) {
    val wording = LocalWording.current
    val any = stringResource(R.string.history_any)
    val anyRules = stringResource(R.string.history_any_rules)
    val played = remember(past) { listOf(null) + past.map { it.game }.distinct().sortedBy(wording::of) }
    // Whoever this phone's player plays with most comes first, and whoever is at the table can always be taken off
    val friends = remember(past) { (past.flatMap { it.others }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key } + filter.players).distinct() }
    val hasScores = ways.isNotEmpty() && past.any { it.game == filter.game && it.merit(games) != null }

    MenuRow(stringResource(R.string.history_game), "history.game", played, filter.game, { it?.let(wording::of) ?: any }) { onFilter(filter.of(it)) }
    MenuRow(stringResource(R.string.setup_house_rules), "history.rules", listOf(null) + ways.keys, way ?: ways.keys.singleOrNull(), { ways[it] ?: anyRules }, enabled = ways.size > 1, most = 140.dp) { onFilter(filter.playedIn(it)) }
    if (friends.isNotEmpty()) Picks(R.string.history_players, friends, filter.players, { it }) { onFilter(filter.copy(players = filter.players.toggled(it))) }
    SwitchRow(stringResource(R.string.history_best), filter.bestFirst, "history.best", enabled = hasScores) { onFilter(filter.copy(bestFirst = it)) }
}

/** What the [filter] narrows the games by, of house rules those [played], each to be taken off by a touch. */
@Composable
private fun On(filter: HistoryFilter, played: String?, onFilter: (HistoryFilter) -> Unit) = FiltersOn {
    filter.game?.let { On(LocalWording.current.of(it)) { onFilter(filter.of(null)) } }
    played?.let { On(it, most = 160.dp) { onFilter(filter.playedIn(null)) } }
    if (filter.bestFirst) On(stringResource(R.string.history_best)) { onFilter(filter.copy(bestFirst = false)) }
    for (player in filter.players) On(player) { onFilter(filter.copy(players = filter.players - player)) }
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
