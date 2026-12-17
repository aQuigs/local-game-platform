package com.sqftware.gamenight.ui.lobby

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Candidate
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.leaders
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.ui.Buttons
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.CategoryTabs
import com.sqftware.gamenight.ui.GameFace
import com.sqftware.gamenight.ui.GameList
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.ListTab
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import com.sqftware.gamenight.ui.PlayersFilter
import com.sqftware.gamenight.ui.chat.ChatButton

/** The [games] a host can have its table of so many [seated] play next, those of one [category] at a time. */
@Composable
fun ChangeGameScreen(
    games: List<Game<*>>,
    favorites: Set<String>,
    category: GameCategory,
    seated: Int,
    onCategory: (GameCategory) -> Unit,
    onPick: (Game<*>) -> Unit,
    onFavorite: (Game<*>, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val fits = { game: Game<*> -> seated <= game.players.last }

    BackHandler(onBack = onBack)
    KeepScreenOn()

    Page(footer = { TextButton(onClick = onBack) { Text(stringResource(R.string.back)) } }) {
        PageTitle(stringResource(R.string.change_game))
        if (!games.all(fits)) {
            Caption(pluralStringResource(R.plurals.change_too_many, seated, seated))
        }
        GameList(games, favorites, category, onCategory, onPick, onFavorite, canPick = fits)
    }
}

/** A vote on the next game, those of one [category] at a time, and for as many players as [onFilter] is told, if any. [onPlay] is told the winner's name, for the host to set up. */
@Composable
fun HostVote(
    place: Place,
    ballot: List<Candidate>,
    favorites: Set<String>,
    category: GameCategory,
    onCategory: (GameCategory) -> Unit,
    onVote: (String, Boolean) -> Unit,
    onFilter: (Int?) -> Unit,
    onPlay: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val leaders = ballot.leaders
    val play = when (leaders.size) {
        0 -> stringResource(R.string.vote_play_winner)
        1 -> stringResource(R.string.vote_play, LocalWording.current.of(leaders.single().game))
        else -> stringResource(R.string.vote_break_tie)
    }

    Vote(place, ballot, favorites, category, onCategory, onVote, onBack = onCancel, filter = { PlayersFilter(place.ballotFor, onFilter) }) {
        Buttons(Modifier.fillMaxWidth(), Alignment.End) {
            OutlinedButton(onClick = onCancel) { Text(stringResource(R.string.vote_cancel)) }
            Button(onClick = { onPlay(leaders.random().game) }, enabled = leaders.isNotEmpty()) { Text(play) }
        }
    }
}

/** The [ballot], under any [filter] of it, with what else can be done about the vote under it. */
@Composable
internal fun Vote(
    place: Place,
    ballot: List<Candidate>,
    favorites: Set<String>,
    category: GameCategory,
    onCategory: (GameCategory) -> Unit,
    onVote: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    filter: @Composable () -> Unit = {},
    footer: @Composable ColumnScope.() -> Unit,
) {
    val voted = ballot.flatMap { it.votes }.distinct().size

    @Composable
    fun Tile(candidate: Candidate, namesAll: Boolean, modifier: Modifier) =
        CandidateTile(candidate, isFor = place.seat in candidate.votes, voters = candidate.votes.map { place.players[it.index] }, namesAll, modifier) { onVote(candidate.game, it) }

    val votedTab = ListTab(stringResource(R.string.vote_tab), ballot.filter { it.votes.isNotEmpty() }, none = stringResource(R.string.vote_none)) { candidate, modifier ->
        Tile(candidate, namesAll = true, modifier)
    }

    BackHandler(onBack = onBack)
    KeepScreenOn()

    Page(
        footer = {
            Text(stringResource(R.string.vote_count, voted, place.players.size), style = MaterialTheme.typography.bodyLarge)
            footer()
        },
    ) {
        PageTitle(stringResource(R.string.vote)) { ChatButton() }
        Caption(stringResource(R.string.vote_text))
        filter()

        CategoryTabs(ballot, favorites, { it.game }, { it.category }, category, onCategory, votedTab) { candidate, modifier -> Tile(candidate, namesAll = false, modifier) }
    }
}

/** As tall however many vote for it, so that nothing moves under a finger as votes come in, unless it [namesAll] of them. */
@Composable
private fun CandidateTile(candidate: Candidate, isFor: Boolean, voters: List<String>, namesAll: Boolean, modifier: Modifier, onVote: (Boolean) -> Unit) {
    Card(modifier.clip(MaterialTheme.shapes.medium).toggleable(isFor, role = Role.Checkbox, onValueChange = onVote)) {
        GameFace(candidate.game, detail = voters.joinToString(), detailLines = if (namesAll) Int.MAX_VALUE else 1) {
            if (voters.isNotEmpty()) {
                Text("${voters.size}", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
            }
            Checkbox(isFor, onCheckedChange = null, Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
    }
}
