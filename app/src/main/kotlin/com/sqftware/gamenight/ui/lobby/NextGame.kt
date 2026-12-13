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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.ui.Buttons
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.FrontTab
import com.sqftware.gamenight.ui.GameFace
import com.sqftware.gamenight.ui.GameList
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.MediumTabs
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import com.sqftware.gamenight.ui.chat.ChatButton

/** The [games] a host can have its table of so many [seated] play next, those of one [medium] at a time. */
@Composable
fun ChangeGameScreen(
    games: List<Game<*>>,
    favorites: Set<String>,
    medium: PieceKind,
    seated: Int,
    onMedium: (PieceKind) -> Unit,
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
        GameList(games, favorites, medium, onMedium, onPick, onFavorite, canPick = fits)
    }
}

/** A vote on the next game, those of one [medium] at a time. [onPlay] is told the winner's name, for the host to set up. */
@Composable
fun HostVote(
    place: Place,
    ballot: List<Candidate>,
    favorites: Set<String>,
    medium: PieceKind,
    onMedium: (PieceKind) -> Unit,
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

    Vote(place, ballot, favorites, medium, onMedium, onVote, onBack = onCancel) {
        Buttons(Modifier.fillMaxWidth(), Alignment.End) {
            OutlinedButton(onClick = onCancel) { Text(stringResource(R.string.vote_cancel)) }
            Button(onClick = { onPlay(leaders.random().game) }, enabled = leaders.isNotEmpty()) { Text(play) }
        }
    }
}

/** The [ballot], with what else can be done about the vote under it. */
@Composable
internal fun Vote(
    place: Place,
    ballot: List<Candidate>,
    favorites: Set<String>,
    medium: PieceKind,
    onMedium: (PieceKind) -> Unit,
    onVote: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    footer: @Composable ColumnScope.() -> Unit,
) {
    val voted = ballot.flatMap { it.votes }.distinct().size
    var showsVoted by rememberSaveable { mutableStateOf(false) }
    val votedTab = FrontTab(stringResource(R.string.vote_tab), ballot.filter { it.votes.isNotEmpty() }, showsVoted) { showsVoted = true }
    val openMedium = { kind: PieceKind ->
        showsVoted = false
        onMedium(kind)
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

        MediumTabs(ballot, favorites, { it.game }, { it.medium }, medium, openMedium, votedTab) { candidate, modifier ->
            CandidateTile(candidate, isFor = place.seat in candidate.votes, voters = candidate.votes.map { place.players[it.index] }, namesAll = showsVoted, modifier) { onVote(candidate.game, it) }
        }
        if (showsVoted && voted == 0) {
            Caption(stringResource(R.string.vote_none))
        }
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
