package com.sqftware.gamenight.ui.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.KeptGame
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.PlayerName
import com.sqftware.gamenight.platform.Resumption
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.ui.GameList
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Named
import com.sqftware.gamenight.ui.NameDialog
import com.sqftware.gamenight.ui.OfferDialog
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import com.sqftware.gamenight.ui.PausedGames
import com.sqftware.gamenight.ui.PlayersFilter
import com.sqftware.gamenight.wordsFor

/**
 * Where a night starts: who this phone's player is, a table to join, and the [games] to host one of, those of one [category] at
 * a time, and only those for as many as are [playing] if that is said. A [rejoinable] table may be holding a seat for them, and games of
 * their own may be [paused]. A table [opened] nearby is offered to them, but only after any update, so not while [offersUpdate] is unknown.
 */
@Composable
fun HomeScreen(
    games: List<Game<*>>,
    favorites: Set<String>,
    category: GameCategory,
    playing: Int?,
    player: PlayerName,
    asksName: Boolean,
    offersUpdate: Boolean?,
    onRename: (String) -> Unit,
    onCategory: (GameCategory) -> Unit,
    onPlaying: (Int?) -> Unit,
    onPick: (Game<*>) -> Unit,
    onFavorite: (Game<*>, Boolean) -> Unit,
    rejoinable: OpenTable?,
    paused: List<KeptGame>,
    onResume: (KeptGame) -> Unit,
    onDelete: (KeptGame) -> Unit,
    onJoin: () -> Unit,
    considered: OpenTable?,
    onAccept: (OpenTable) -> Unit,
    onConsidered: () -> Unit,
    opened: OpenTable?,
    onPutOff: (OpenTable) -> Unit,
    onCloseOffer: (OpenTable) -> Unit,
    onStats: () -> Unit,
    onLook: () -> Unit,
    onSound: () -> Unit,
    onUpdate: () -> Unit,
    onPutOffUpdate: () -> Unit,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }

    Page {
        PageTitle(stringResource(R.string.app_name)) {
            Row {
                PageButton(R.string.stats_title, R.drawable.ic_stats, onStats)
                PageButton(R.string.look_title, R.drawable.ic_palette, onLook)
                PageButton(R.string.sound_title, R.drawable.ic_settings, onSound)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.home_playing_as, player.name),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = { renaming = true }) { Text(stringResource(R.string.home_rename)) }
        }

        PausedGames(paused.associateWith { Resumption() }, onResume, onDelete = onDelete)
        if (rejoinable == null) {
            Button(onClick = onJoin, Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_join)) }
        } else {
            Button(onClick = { onAccept(rejoinable) }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_rejoin, LocalResources.current.wordsFor(rejoinable).table), textAlign = TextAlign.Center)
            }
            OutlinedButton(onClick = onJoin, Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_join)) }
        }

        Text(stringResource(R.string.home_heading), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        PlayersFilter(playing, onPlaying)

        GameList(remember(games, playing) { games.filter { playing == null || playing in it.players } }, favorites, category, onCategory, onPick, onFavorite)
    }

    if (renaming) {
        NameDialog(
            stringResource(R.string.name_title),
            // The phone's own name is nothing to edit
            if (player.isChosen) player.name else "",
            stringResource(R.string.name_help),
            stringResource(R.string.cancel),
            onSave = {
                renaming = false
                onRename(it)
            },
            onDismiss = { renaming = false },
        )
    }

    if (asksName) {
        NameDialog(stringResource(R.string.name_ask), "", stringResource(R.string.name_help), stringResource(R.string.name_skip), onSave = onRename, onDismiss = { onRename("") })
    }

    // Offers come a moment after the app opens, when the player may be typing already
    val isFree = !renaming && !asksName

    when {
        offersUpdate == null -> {}
        offersUpdate && isFree -> OfferDialog(stringResource(R.string.update_title), stringResource(R.string.update_text), stringResource(R.string.update), onUpdate, onPutOffUpdate)
        considered != null -> JoinOffer(considered, onAccept, onDismiss = onConsidered)
        !isFree -> {}
        opened != null -> JoinOffer(opened, onAccept, onDismiss = { onPutOff(opened) }, onClose = { onCloseOffer(opened) })
    }
}

@Composable
private fun JoinOffer(table: OpenTable, onAccept: (OpenTable) -> Unit, onDismiss: () -> Unit, onClose: () -> Unit = onDismiss) = OfferDialog(
    stringResource(R.string.invite_consider, LocalResources.current.wordsFor(table).table),
    LocalWording.current.of(table.sign?.game.orEmpty()),
    stringResource(R.string.address_join),
    onAccept = { onAccept(table) },
    onDismiss = onDismiss,
    onClose = onClose,
)

/** Opens the page called [title] by its [icon] alone. */
@Composable
private fun PageButton(@StringRes title: Int, @DrawableRes icon: Int, onOpen: () -> Unit) {
    val name = stringResource(title)

    Named(name) { IconButton(onClick = onOpen) { Icon(painterResource(icon), name) } }
}
