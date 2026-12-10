package com.sqftware.gamenight.ui.lobby

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Candidate
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.leaders
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.GameList
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.MediumTabs
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle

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

/** A vote on the next game, which the host ends by playing the winner: [onPlay] is told its name. */
@Composable
fun HostVote(place: Place, ballot: List<Candidate>, favorites: Set<String>, onVote: (String, Boolean) -> Unit, onPlay: (String) -> Unit, onCancel: () -> Unit) {
    val leaders = ballot.leaders
    val play = when (leaders.size) {
        0 -> stringResource(R.string.vote_play_winner)
        1 -> stringResource(R.string.vote_play, LocalWording.current.of(leaders.single().game))
        else -> stringResource(R.string.vote_break_tie)
    }

    Vote(place, ballot, favorites, onVote, onBack = onCancel) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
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
    onVote: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    footer: @Composable ColumnScope.() -> Unit,
) {
    val voted = ballot.flatMap { it.votes }.distinct().size
    var medium by rememberSaveable { mutableStateOf(PieceKind.CARD) }

    BackHandler(onBack = onBack)
    KeepScreenOn()

    Page(
        footer = {
            Text(stringResource(R.string.vote_count, voted, place.players.size), style = MaterialTheme.typography.bodyLarge)
            footer()
        },
    ) {
        PageTitle(stringResource(R.string.vote))
        Caption(stringResource(R.string.vote_text))

        MediumTabs(ballot, favorites, { it.game }, { it.medium }, medium, onMedium = { medium = it }) { candidate ->
            CandidateRow(candidate, isFor = place.seat in candidate.votes, voters = candidate.votes.map { place.players[it.index] }) { onVote(candidate.game, it) }
        }
    }
}

/** As tall however many vote for it, so that nothing moves under a finger as votes come in. */
@Composable
private fun CandidateRow(candidate: Candidate, isFor: Boolean, voters: List<String>, onVote: (Boolean) -> Unit) {
    Card(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).toggleable(isFor, role = Role.Checkbox, onValueChange = onVote)) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(isFor, onCheckedChange = null)
            // Beside a long name the voters' names give way, and the count never does
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(LocalWording.current.of(candidate.game), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    voters.joinToString(),
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (voters.isNotEmpty()) {
                Text("${voters.size}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
