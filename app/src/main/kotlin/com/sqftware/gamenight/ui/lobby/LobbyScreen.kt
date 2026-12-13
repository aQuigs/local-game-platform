package com.sqftware.gamenight.ui.lobby

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.PublicAddress
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.Buttons
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.GameTitle
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.LeaveDialog
import com.sqftware.gamenight.ui.LinedUp
import com.sqftware.gamenight.ui.LineupScores
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.OverAll
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import com.sqftware.gamenight.ui.ReadingDialog
import com.sqftware.gamenight.ui.Tallies
import com.sqftware.gamenight.ui.chat.ChatButton
import com.sqftware.gamenight.ui.copy
import com.sqftware.gamenight.ui.qr.QrCode
import com.sqftware.gamenight.ui.share

fun playerTag(seat: Seat) = "player:${seat.index}"

const val PUBLIC_ADDRESS_TAG = "public address"

/**
 * How friends get to a host's table. [typed] is what one whose phone does not find it can type to reach it, and [pages] what one without the app
 * opens, the best first. [code] is the address a phone's camera is shown. [invitation] is how far the host has got with inviting friends who are not nearby.
 */
class WaysIn(
    val reachable: Boolean,
    val typed: List<String>,
    val pages: List<String>,
    val code: String?,
    val invitation: Invitation?,
    val onInvite: (PublicAddress?) -> Unit,
)

@Composable
fun HostLobby(
    place: Place,
    takes: IntRange,
    ways: WaysIn,
    onChangeGame: () -> Unit,
    onVote: () -> Unit,
    onLineUp: () -> Unit,
    onEndLineup: () -> Unit,
    onDeal: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    val game = LocalWording.current.of(place.game)
    val seated = place.players.size
    val full = seated >= takes.last
    val dealable = seated in takes
    var closing by rememberSaveable { mutableStateOf(false) }

    // A host sitting alone closes a table nobody else is at, which there is nothing to ask about
    val close = { if (seated == 1) onClose() else closing = true }

    val waitingFor = when {
        full -> stringResource(R.string.lobby_full)
        dealable -> pluralStringResource(R.plurals.lobby_takes, takes.last, game, takes.first, takes.last)
        else -> pluralStringResource(R.plurals.lobby_needs, takes.first, game, takes.first)
    }

    Lobby(
        place,
        stringResource(R.string.lobby_yours),
        onBack = close,
        onClear,
        onEndLineup,
        footer = {
            Buttons {
                OutlinedButton(onClick = onChangeGame) { Text(stringResource(R.string.change_game)) }
                OutlinedButton(onClick = onVote, enabled = seated > 1) { Text(stringResource(R.string.vote)) }
                if (place.lineup?.next == null) {
                    OutlinedButton(onClick = onLineUp) { Text(stringResource(R.string.lineup)) }
                }
            }
            Buttons(Modifier.fillMaxWidth(), Alignment.End) {
                OutlinedButton(onClick = close) { Text(stringResource(R.string.close_table)) }
                Button(onClick = onDeal, enabled = dealable) { Text(stringResource(R.string.deal)) }
            }
        },
    ) {
        place.lineup?.next?.takeIf { it != place.game }?.let {
            Caption(pluralStringResource(R.plurals.next_too_many, seated, LocalWording.current.of(it), seated), error = true)
        }
        Text(waitingFor, style = MaterialTheme.typography.bodyLarge)

        // A table with no seat left stops inviting
        if (!full) Joining(ways)
    }

    if (closing) {
        LeaveDialog(
            title = stringResource(R.string.close_title),
            text = stringResource(R.string.lobby_close_text),
            stay = stringResource(R.string.stay),
            leave = stringResource(R.string.close_table),
            onStay = { closing = false },
            onLeave = onClose,
        )
    }
}

/** Over a game under way, for its players to come back to it, as when a phone has changed networks. [own] has each player's own link, by name. */
@Composable
fun InviteBack(ways: WaysIn, own: List<Pair<String, String>>, onClose: () -> Unit) = OverAll(onClose) { close ->
    Page(footer = { close() }) {
        PageTitle(stringResource(R.string.invite_back))
        Text(stringResource(R.string.invite_back_text), style = MaterialTheme.typography.bodyLarge)
        Joining(ways)

        if (own.isNotEmpty()) {
            OwnLinks(own)
        } else if (ways.invitation == null) {
            Caption(stringResource(R.string.invite_own_how))
        }
    }
}

@Composable
private fun OwnLinks(links: List<Pair<String, String>>) {
    val context = LocalContext.current
    val message = stringResource(R.string.invite_own_message)

    Caption(stringResource(R.string.invite_own))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((player, link) in links) {
            CopyChip(player, link)
        }
    }
    OutlinedButton(onClick = { context.copy(links.joinToString("\n", "$message\n") { (player, link) -> "$player: $link" }) }) { Text(stringResource(R.string.invite_own_all)) }
}

@Composable
private fun CopyChip(label: String, copied: String) {
    val context = LocalContext.current

    AssistChip(
        onClick = { context.copy(copied) },
        label = { Text(label) },
        trailingIcon = { Icon(painterResource(R.drawable.ic_copy), stringResource(R.string.copy), Modifier.size(AssistChipDefaults.IconSize)) },
    )
}

@Composable
private fun Joining(ways: WaysIn) {
    if (ways.reachable) {
        Caption(stringResource(R.string.lobby_how_to_join))

        Addresses(stringResource(R.string.lobby_typed), ways.typed)
        Addresses(stringResource(R.string.lobby_pages), ways.pages)
        ways.code?.let { JoiningCode(it) }
    } else {
        Caption(stringResource(R.string.lobby_no_wifi), error = true)
    }

    FriendsElsewhere(ways.invitation, ways.onInvite)
}

/** The [addresses] to do with as [words] say, each touched to copy it. */
@Composable
private fun Addresses(words: String, addresses: List<String>) {
    if (addresses.isEmpty()) return

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Caption(words)

        for (address in addresses) {
            CopyChip(address, address)
        }
    }
}

/** A way to show [address] as a code for a phone's camera. It covers the lobby, which has no room for one large enough to scan across a table. */
@Composable
private fun JoiningCode(address: String) {
    var showing by rememberSaveable { mutableStateOf(false) }
    val close = { showing = false }

    OutlinedButton(onClick = { showing = true }) { Text(stringResource(R.string.lobby_code)) }

    if (showing) {
        AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.lobby_code_title)) },
            text = { QrCode(address, stringResource(R.string.lobby_code_described, address)) },
            confirmButton = { Button(onClick = close) { Text(stringResource(R.string.how_to_play_close)) } },
        )
    }
}

@Composable
private fun FriendsElsewhere(invitation: Invitation?, onInvite: (PublicAddress?) -> Unit) {
    val context = LocalContext.current
    var entering by rememberSaveable { mutableStateOf(false) }

    when (invitation) {
        null, Invitation.Failed -> {
            if (invitation != null) {
                Caption(stringResource(R.string.invite_failed), error = true)
            }

            OutlinedButton(onClick = { onInvite(null) }) { Text(stringResource(R.string.invite)) }
        }

        Invitation.Opening -> Caption(stringResource(R.string.invite_opening))

        is Invitation.Open -> OutlinedButton(onClick = { context.share(invitation.code) }) { Text(stringResource(R.string.invite_share)) }

        is Invitation.RouterShut -> {
            val why = if (invitation.noAddress) R.string.invite_no_address else R.string.invite_router_shut

            Caption(stringResource(why, invitation.port, invitation.device), error = true)
            invitation.relayDown?.let { Caption(stringResource(R.string.invite_relay_down, it), error = true) }

            Buttons {
                OutlinedButton(onClick = { onInvite(null) }) { Text(stringResource(R.string.invite_again)) }
                OutlinedButton(onClick = { entering = true }) { Text(stringResource(R.string.invite_by_hand)) }
            }
        }
    }

    if (entering) {
        ReadingDialog(
            stringResource(R.string.invite_by_hand),
            before = "",
            stringResource(R.string.invite_by_hand_help),
            stringResource(R.string.invite_by_hand_unread),
            stringResource(R.string.invite_by_hand_done),
            KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            PUBLIC_ADDRESS_TAG,
            read = PublicAddress::read,
            onRead = {
                entering = false
                onInvite(it)
            },
            onDismiss = { entering = false },
        )
    }
}

/** While [returning], the guest has no line to its host. In a vote on the next game, it is shown those in [favorites] first. */
@Composable
fun GuestLobby(place: Place, returning: Boolean, favorites: Set<String>, onVote: (String, Boolean) -> Unit, onLeave: () -> Unit) {
    val host = place.host
    val ballot = place.ballot
    var category by rememberSaveable { mutableStateOf(GameCategory.CARDS) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val leave = { leaving = true }

    @Composable
    fun Waiting(words: Int) {
        Text(if (returning) stringResource(R.string.reconnecting) else stringResource(words, host), style = MaterialTheme.typography.bodyLarge)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            OutlinedButton(onClick = leave) { Text(stringResource(R.string.leave)) }
        }
    }

    if (ballot == null) {
        Lobby(place, stringResource(R.string.table_of, host), onBack = leave, footer = { Waiting(R.string.lobby_waiting) })
    } else {
        Vote(place, ballot, favorites, category, onCategory = { category = it }, onVote, onBack = leave) { Waiting(R.string.vote_waiting) }
    }

    if (leaving) {
        LeaveDialog(
            title = stringResource(R.string.leave_title, host),
            text = null,
            stay = stringResource(R.string.stay),
            leave = stringResource(R.string.leave),
            onStay = { leaving = false },
            onLeave = onLeave,
        )
    }
}

@Composable
private fun Lobby(place: Place, whose: String, onBack: () -> Unit, onClear: (() -> Unit)? = null, onEndLineup: (() -> Unit)? = null, footer: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit = {}) {
    BackHandler(onBack = onBack)
    KeepScreenOn()

    Page(footer) {
        GameTitle(place.game, place.guide)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(whose, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChatButton()
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            place.players.forEachIndexed { index, name -> PlayerRow(Seat(index), name, here = index == place.seat.index) }
        }

        place.lineup?.let {
            Heading(R.string.lineup, R.string.lineup_end, onEndLineup)
            LinedUp(it)
            LineupScores(it)
        }

        content()

        if (place.standings.isNotEmpty()) {
            Heading(R.string.lobby_tonight, R.string.lobby_clear, onClear)
            Tallies(place.standings.map { it.player to it.tally })
        }
    }
}

/** What is under it, and a way to be done with that for the host. */
@Composable
private fun Heading(title: Int, done: Int, onDone: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        onDone?.let { TextButton(onClick = it) { Text(stringResource(done)) } }
    }
}

@Composable
private fun PlayerRow(seat: Seat, name: String, here: Boolean) {
    // Read out as one thing, so that "You" is heard with the name it marks
    Card(Modifier.fillMaxWidth().testTag(playerTag(seat)).semantics(mergeDescendants = true) {}) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)

            if (here) {
                Text(stringResource(R.string.lobby_you), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
