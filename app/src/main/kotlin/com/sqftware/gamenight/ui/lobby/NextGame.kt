package com.sqftware.gamenight.ui.lobby

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Candidate
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.leaders
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.isFor
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.CategoryTabs
import com.sqftware.gamenight.ui.GameFace
import com.sqftware.gamenight.ui.GameList
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.ListTab
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PlayersFilter
import com.sqftware.gamenight.ui.Surprise
import com.sqftware.gamenight.ui.chat.ChatButton
import com.sqftware.gamenight.ui.checkable

/** The [games] a host can have its table play next, or first where it [hasGame] none yet, those of one [category] at a time and for as many players as its filter says, if it says. Any that takes fewer than are there is played by those the host says. */
@Composable
fun ChangeGameScreen(
    games: List<Game<*>>,
    favorites: Set<String>,
    category: GameCategory,
    onCategory: (GameCategory) -> Unit,
    onPick: (Game<*>) -> Unit,
    onFavorite: (Game<*>, Boolean) -> Unit,
    leftOut: Set<String>,
    onLeaveOut: (Game<*>, Boolean) -> Unit,
    hasGame: Boolean,
    onBack: () -> Unit,
) {
    var playing by rememberSaveable { mutableStateOf<Int?>(null) }
    val shown = remember(games, playing) { games.filter { it.isFor(playing) } }

    KeepScreenOn()

    Page(stringResource(if (hasGame) R.string.change_game else R.string.pick_game), onBack) {
        Surprise(games, playing, { playing = it }, leftOut, onLeaveOut, onPick, Modifier.fillMaxWidth())
        PlayersFilter(playing) { playing = it }
        GameList(shown, favorites, category, onCategory, onPick, onFavorite)
    }
}

/** A vote on the next game, those of one [category] at a time. [onPlay] is told the winner's name, to play it. */
@Composable
fun HostVote(
    place: Place,
    ballot: List<Candidate>,
    favorites: Set<String>,
    category: GameCategory,
    onCategory: (GameCategory) -> Unit,
    onVote: (String, Boolean) -> Unit,
    onPlay: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val leaders = ballot.leaders
    val play = when (leaders.size) {
        0 -> stringResource(R.string.vote_play_winner)
        1 -> stringResource(R.string.vote_play, LocalWording.current.of(leaders.single().game))
        else -> stringResource(R.string.vote_break_tie)
    }

    Vote(place, ballot, favorites, category, onCategory, onVote, onBack = onCancel) {
        Button(onClick = { onPlay(leaders.random().game) }, Modifier.fillMaxWidth(), enabled = leaders.isNotEmpty()) { Text(play) }
    }
}

/** The [ballot], of games for as many as this player says, with what else can be done about the vote under it, and [onBack] to call it off or leave. */
@Composable
internal fun Vote(
    place: Place,
    ballot: List<Candidate>,
    favorites: Set<String>,
    category: GameCategory,
    onCategory: (GameCategory) -> Unit,
    onVote: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    footer: @Composable ColumnScope.() -> Unit,
) {
    // As many as are seated, until the player says
    var hasChosen by rememberSaveable { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf<Int?>(null) }
    val playing = if (hasChosen) chosen else place.players.size
    val shown = remember(ballot, playing) { ballot.filter { it.isFor(playing) } }
    val voted = ballot.flatMap { it.votes }.distinct().size

    @Composable
    fun Tile(candidate: Candidate, namesAll: Boolean, modifier: Modifier) =
        CandidateTile(candidate, isFor = place.seat in candidate.votes, voters = candidate.votes.map { place.players[it.index] }, namesAll, modifier) { onVote(candidate.game, it) }

    val votedTab = ListTab(stringResource(R.string.vote_tab), ballot.filter { it.votes.isNotEmpty() }, none = stringResource(R.string.vote_none)) { candidate, modifier ->
        Tile(candidate, namesAll = true, modifier)
    }

    KeepScreenOn()

    Page(
        stringResource(R.string.vote),
        onBack,
        beside = { ChatButton() },
        footer = {
            Text(stringResource(R.string.vote_count, voted, place.players.size), style = MaterialTheme.typography.bodyLarge)
            footer()
        },
    ) {
        Caption(stringResource(R.string.vote_text))
        PlayersFilter(playing) {
            chosen = it
            hasChosen = true
        }

        CategoryTabs(shown, favorites, { it.game }, { it.category }, { it.isNiche }, category, onCategory, votedTab) { candidate, modifier -> Tile(candidate, namesAll = false, modifier) }
    }
}

/** As tall however many vote for it, so that nothing moves under a finger as votes come in, unless it [namesAll] of them. */
@Composable
private fun CandidateTile(candidate: Candidate, isFor: Boolean, voters: List<String>, namesAll: Boolean, modifier: Modifier, onVote: (Boolean) -> Unit) {
    Card(modifier.checkable(isFor, MaterialTheme.shapes.medium, onCheck = onVote)) {
        GameFace(candidate.game, detail = voters.joinToString(), detailLines = if (namesAll) Int.MAX_VALUE else 1) {
            if (voters.isNotEmpty()) {
                Text("${voters.size}", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
            }
            Checkbox(isFor, onCheckedChange = null, Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
    }
}
