package com.sqftware.gamenight.ui.lobby

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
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
    BackHandler(onBack = onBack)
    KeepScreenOn()

    Page(footer = { TextButton(onClick = onBack) { Text(stringResource(R.string.back)) } }) {
        PageTitle(stringResource(R.string.change_game))
        TooMany(games, seated)
        GameList(games, favorites, category, onCategory, onPick, onFavorite, canPick = { it.fits(seated) })
    }
}

/** Whether it takes as many as are [seated], or more. */
internal fun Game<*>.fits(seated: Int) = seated <= players.last

/** Why some of [games] are grayed out, if they are. */
@Composable
internal fun TooMany(games: List<Game<*>>, seated: Int) {
    if (!games.all { it.fits(seated) }) {
        Caption(pluralStringResource(R.plurals.change_too_many, seated, seated))
    }
}

/** A vote on the next game, those of one [category] at a time. [onPlay] is told the winner's name, for the host to set up. */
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
    category: GameCategory,
    onCategory: (GameCategory) -> Unit,
    onVote: (String, Boolean) -> Unit,
    onBack: () -> Unit,
    footer: @Composable ColumnScope.() -> Unit,
) {
    val voted = ballot.flatMap { it.votes }.distinct().size

    @Composable
    fun Tile(candidate: Candidate, namesAll: Boolean, modifier: Modifier) =
        CheckedTile(
            candidate.game,
            isChecked = place.seat in candidate.votes,
            modifier,
            badge = candidate.votes.size,
            detail = candidate.votes.joinToString { place.players[it.index] },
            detailLines = if (namesAll) Int.MAX_VALUE else 1,
        ) { onVote(candidate.game, it) }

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

        CategoryTabs(ballot, favorites, { it.game }, { it.category }, category, onCategory, votedTab) { candidate, modifier -> Tile(candidate, namesAll = false, modifier) }
    }
}

/**
 * A [game] to check, with a number for a [badge] unless that is 0. With one of [detailLines], it is as tall whatever its [detail], so that nothing
 * moves under a finger as that changes.
 */
@Composable
internal fun CheckedTile(game: String, isChecked: Boolean, modifier: Modifier, badge: Int, detail: String = "", detailLines: Int = 1, enabled: Boolean = true, onCheck: (Boolean) -> Unit) {
    val checkbox = Modifier.semantics {
        role = Role.Checkbox
        toggleableState = ToggleableState(isChecked)
    }

    Card(onClick = { onCheck(!isChecked) }, modifier.then(checkbox), enabled) {
        GameFace(game, detail, detailLines) {
            if (badge > 0) {
                Text("$badge", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
            }
            Checkbox(isChecked, onCheckedChange = null, Modifier.align(Alignment.TopEnd).padding(6.dp), enabled)
        }
    }
}
