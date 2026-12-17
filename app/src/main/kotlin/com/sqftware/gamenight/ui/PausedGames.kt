package com.sqftware.gamenight.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.KeptGame
import com.sqftware.gamenight.platform.Resumption
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.ui.table.allOf

/**
 * The first of these paused [games], to go on with in one tap, and a way to see them all if there are more. Each goes on as its resumption
 * says, which no one may be in the way of. They can be deleted only where there is an [onDelete].
 */
@Composable
fun PausedGames(games: Map<KeptGame, Resumption>, onResume: (KeptGame) -> Unit, onDelete: ((KeptGame) -> Unit)? = null) {
    val first = games.keys.firstOrNull() ?: return
    var isListed by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<KeptGame?>(null) }

    val delete: (@Composable (KeptGame) -> Unit)? = onDelete?.let {
        { kept ->
            IconButton(onClick = { deleting = kept }) {
                Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.paused_delete, LocalWording.current.of(kept.game.name)))
            }
        }
    }
    val all: @Composable (KeptGame) -> Unit = {
        val described = stringResource(R.string.paused_all_described, games.size)

        TextButton(onClick = { isListed = true }) { Text(stringResource(R.string.paused_all, games.size), Modifier.semantics { contentDescription = described }) }
    }

    PausedGame(first, stringResource(R.string.home_resume, LocalWording.current.of(first.game.name)), games.getValue(first), onResume, beside = if (games.size > 1) all else delete)

    if (isListed) {
        OverAll(onClose = { isListed = false }) { close ->
            Page(footer = { close() }) {
                PageTitle(stringResource(R.string.paused_title))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((kept, resumption) in games) {
                        PausedGame(kept, LocalWording.current.of(kept.game.name), resumption, onResume, lastPlayed(kept), delete)
                    }
                }
            }
        }
    }

    deleting?.let { kept ->
        LeaveDialog(
            title = stringResource(R.string.paused_delete_title),
            text = "${LocalWording.current.of(kept.game.name)}\n${whoPlays(kept)} · ${lastPlayed(kept)}",
            stay = stringResource(R.string.paused_keep),
            leave = stringResource(R.string.paused_delete_it),
            onStay = { deleting = null },
            onLeave = {
                deleting = null
                onDelete?.invoke(kept)
            },
        )
    }
}

@Composable
private fun PausedGame(
    kept: KeptGame,
    title: String,
    resumption: Resumption,
    onResume: (KeptGame) -> Unit,
    played: String? = null,
    beside: (@Composable (KeptGame) -> Unit)? = null,
) {
    val (_, watching, inTheWay) = resumption

    Card(onClick = { onResume(kept) }, Modifier.fillMaxWidth(), enabled = inTheWay.isEmpty()) {
        Row(
            Modifier.heightIn(min = 64.dp).padding(start = 12.dp, top = 8.dp, end = if (beside == null) 16.dp else 4.dp, bottom = 8.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            GamePicture(kept.game.name, Modifier.size(40.dp))

            Column(Modifier.weight(1f)) {
                FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    played?.let { Caption(it) }
                }
                Caption(
                    when {
                        inTheWay.isNotEmpty() -> stringResource(R.string.paused_in_the_way, allOf(inTheWay))
                        watching.isNotEmpty() -> stringResource(R.string.paused_watching, whoPlays(kept), allOf(watching))
                        else -> whoPlays(kept)
                    },
                )
            }

            beside?.invoke(kept)
        }
    }
}

@Composable
private fun whoPlays(kept: KeptGame): String {
    val players = playersOf(kept.players..kept.players)
    // More may have been named for a bigger game before it
    val names = seats(kept.players).mapNotNull(kept.names::get)

    return when {
        kept.guests.isNotEmpty() -> stringResource(R.string.paused_with, allOf(kept.guests))
        kept.players == 1 -> players
        names.size < kept.players -> stringResource(R.string.paused_here, players)
        else -> stringResource(R.string.paused_here, allOf(names))
    }
}

private fun lastPlayed(kept: KeptGame): String =
    DateUtils.getRelativeTimeSpanString(kept.lastPlayed.toEpochMilli(), System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS, DateUtils.FORMAT_ABBREV_MONTH).toString()
