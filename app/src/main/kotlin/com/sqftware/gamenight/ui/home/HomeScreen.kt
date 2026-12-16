package com.sqftware.gamenight.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.KeptGame
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.PlayerName
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.ui.GameList
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.NameDialog
import com.sqftware.gamenight.ui.OfferDialog
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import com.sqftware.gamenight.ui.PausedGames
import com.sqftware.gamenight.ui.ReadingDialog
import com.sqftware.gamenight.ui.copiedText
import com.sqftware.gamenight.wordsFor

const val INVITE_TAG = "invite"

// So many or more are one choice, since every game for more takes six as well
private const val MANY = 6

/**
 * Where a night starts: who this phone's player is, a table to join, and the [games] to host one of, those of one [category] at
 * a time, and only those for as many as are [playing] if that is said. A [rejoinable] table may be holding a seat for them, and games of
 * their own may be [paused]. A table [opened] nearby is offered to them.
 */
@Composable
fun HomeScreen(
    games: List<Game<*>>,
    favorites: Set<String>,
    category: GameCategory,
    playing: Int?,
    player: PlayerName,
    asksName: Boolean,
    offersUpdate: Boolean,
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
    invitedTo: (String) -> OpenTable?,
    considered: OpenTable?,
    onAccept: (OpenTable) -> Unit,
    onConsidered: () -> Unit,
    opened: OpenTable?,
    onPutOff: (OpenTable) -> Unit,
    onStats: () -> Unit,
    onLook: () -> Unit,
    onSound: () -> Unit,
    onUpdate: () -> Unit,
    onPutOffUpdate: () -> Unit,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    var pasting by rememberSaveable { mutableStateOf(false) }

    Page {
        PageTitle(stringResource(R.string.app_name))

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

        PausedGames(paused, onResume, onDelete = onDelete)
        if (rejoinable == null) {
            Button(onClick = onJoin, Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_join)) }
        } else {
            Button(onClick = { onAccept(rejoinable) }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_rejoin, LocalResources.current.wordsFor(rejoinable).table), textAlign = TextAlign.Center)
            }
            OutlinedButton(onClick = onJoin, Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_join)) }
        }
        OutlinedButton(onClick = { pasting = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_invite)) }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((title, onOpen) in listOf(R.string.stats_title to onStats, R.string.look_title to onLook, R.string.sound_title to onSound)) {
                OutlinedButton(onClick = onOpen, Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                    Text(stringResource(title), maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, MaterialTheme.typography.labelLarge.fontSize))
                }
            }
        }

        Text(stringResource(R.string.home_heading), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.setup_players), style = MaterialTheme.typography.titleSmall)
            for (many in 1..MANY) {
                val isChosen = many == playing

                FilterChip(isChosen, onClick = { onPlaying(many.takeUnless { isChosen }) }, label = { Text(if (many == MANY) stringResource(R.string.home_or_more, many) else "$many") })
            }
        }

        GameList(games.filter { playing == null || playing in it.players }, favorites, category, onCategory, onPick, onFavorite)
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

    if (pasting) {
        val context = LocalContext.current
        // An invite the player has just copied is already in hand
        val copied = remember { context.copiedText().takeIf { invitedTo(it) != null }.orEmpty() }

        ReadingDialog(
            stringResource(R.string.home_invite),
            copied,
            stringResource(R.string.invite_help),
            stringResource(R.string.invite_unread),
            stringResource(R.string.address_join),
            KeyboardOptions(imeAction = ImeAction.Go),
            INVITE_TAG,
            read = invitedTo,
            onRead = {
                pasting = false
                onAccept(it)
            },
            onDismiss = { pasting = false },
        )
    }

    if (asksName) {
        NameDialog(stringResource(R.string.name_ask), "", stringResource(R.string.name_help), stringResource(R.string.name_skip), onSave = onRename, onDismiss = { onRename("") })
    }

    // Offers come a moment after the app opens, when the player may be typing already
    val isFree = !renaming && !pasting && !asksName

    when {
        considered != null -> JoinOffer(considered, onAccept, onDismiss = onConsidered)
        !isFree -> {}
        opened != null -> JoinOffer(opened, onAccept, onDismiss = { onPutOff(opened) })
        offersUpdate -> OfferDialog(stringResource(R.string.update_title), stringResource(R.string.update_text), stringResource(R.string.update), onUpdate, onPutOffUpdate)
    }
}

@Composable
private fun JoinOffer(table: OpenTable, onAccept: (OpenTable) -> Unit, onDismiss: () -> Unit) = OfferDialog(
    stringResource(R.string.invite_consider, LocalResources.current.wordsFor(table).table),
    LocalWording.current.of(table.sign?.game.orEmpty()),
    stringResource(R.string.address_join),
    onAccept = { onAccept(table) },
    onDismiss = onDismiss,
)
