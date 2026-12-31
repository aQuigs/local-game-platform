package com.sqftware.gamenight.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.GameFilter
import com.sqftware.gamenight.platform.KeptGame
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Resumption
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.ui.GameList
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.NameDialog
import com.sqftware.gamenight.ui.OfferDialog
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageButton
import com.sqftware.gamenight.ui.PausedGames
import com.sqftware.gamenight.ui.RejoinButton
import com.sqftware.gamenight.ui.Setting
import com.sqftware.gamenight.ui.SettingButton
import com.sqftware.gamenight.ui.Surprise
import com.sqftware.gamenight.wordsFor

/**
 * Where a night starts: a table to join, one to host before its game is picked, and the [games] to host one of, those of one [category] at
 * a time, and only those for as many as are [playing] if that is said. A [rejoinable] table may be holding a seat for them, to go
 * back to while it [isLive], and games of their own may be [paused]. A table [opened] nearby is offered to them, but only after any update,
 * so not while [offersUpdate] is unknown. [onTell] tells the player something in passing.
 */
@Composable
fun HomeScreen(
    games: List<Game<*>>,
    favorites: Set<String>,
    category: GameCategory,
    filter: GameFilter,
    asksName: Boolean,
    offersUpdate: Boolean?,
    onRename: (String) -> Unit,
    onCategory: (GameCategory) -> Unit,
    onFilter: (GameFilter) -> Unit,
    onPick: (Game<*>) -> Unit,
    onFavorite: (Game<*>, Boolean) -> Unit,
    leftOut: Set<String>,
    onLeaveOut: (Game<*>, Boolean) -> Unit,
    rejoinable: OpenTable?,
    isLive: Boolean,
    paused: List<KeptGame>,
    onResume: (KeptGame) -> Unit,
    onDelete: (KeptGame) -> Unit,
    onJoin: () -> Unit,
    onHost: () -> Unit,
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
    onTell: (String) -> Unit,
) {
    Page(
        stringResource(R.string.app_name),
        beside = {
            Row {
                PageButton(R.string.stats_title, R.drawable.ic_stats, onStats)
                SettingButton(Setting.LOOK, onLook)
                SettingButton(Setting.SOUND, onSound)
            }
        },
    ) {
        PausedGames(paused.associateWith { Resumption() }, onResume, onDelete = onDelete)
        BoxWithConstraints {
            val isOneLine = rejoinable == null && maxWidth >= ThreeAbreast * LocalDensity.current.fontScale
            val others: @Composable RowScope.() -> Unit = {
                Button(onClick = onHost, Modifier.weight(1f)) { Text(stringResource(R.string.home_host), textAlign = TextAlign.Center) }
                Surprise(games, filter, onFilter, leftOut, onLeaveOut, onPick, Modifier.weight(1f))
            }

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (rejoinable == null) {
                        Button(onClick = onJoin, Modifier.weight(1f)) { Text(stringResource(R.string.home_join)) }
                    } else {
                        OutlinedButton(onClick = onJoin) { Text(stringResource(R.string.home_join)) }
                        val label = stringResource(R.string.home_rejoin, LocalResources.current.wordsFor(rejoinable).table)
                        RejoinButton(label, rejoinable, isLive, onRejoin = { onAccept(rejoinable) }, onTell, Modifier.weight(1f))
                    }
                    if (isOneLine) others()
                }
                if (!isOneLine) Row(horizontalArrangement = Arrangement.spacedBy(12.dp), content = others)
            }
        }

        GameList(games, filter, onFilter, favorites, category, onCategory, onPick, onFavorite)
    }

    if (asksName) {
        NameDialog(stringResource(R.string.name_ask), "", stringResource(R.string.name_help), stringResource(R.string.name_skip), onSave = onRename, onDismiss = { onRename("") })
    }

    when {
        offersUpdate == null -> {}
        offersUpdate && !asksName -> OfferDialog(stringResource(R.string.update_title), stringResource(R.string.update_text), stringResource(R.string.update), onUpdate, onPutOffUpdate)
        considered != null -> JoinOffer(considered, onAccept, onDismiss = onConsidered)
        // Offers come a moment after the app opens, when the player may be typing already
        asksName -> {}
        opened != null -> JoinOffer(opened, onAccept, onDismiss = { onPutOff(opened) }, onClose = { onCloseOffer(opened) })
    }
}

/** How wide a line has room for three buttons, as on a phone on its side or in a car, where the games would otherwise start out of view. */
private val ThreeAbreast = 480.dp

@Composable
private fun JoinOffer(table: OpenTable, onAccept: (OpenTable) -> Unit, onDismiss: () -> Unit, onClose: () -> Unit = onDismiss) = OfferDialog(
    stringResource(R.string.invite_consider, LocalResources.current.wordsFor(table).table),
    table.sign?.game?.let(LocalWording.current::of),
    stringResource(R.string.address_join),
    onAccept = { onAccept(table) },
    onDismiss = onDismiss,
    onClose = onClose,
)
