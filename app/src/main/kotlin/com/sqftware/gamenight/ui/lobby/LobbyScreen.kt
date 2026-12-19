package com.sqftware.gamenight.ui.lobby

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.HouseRule
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.KeptGame
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.PublicAddress
import com.sqftware.gamenight.platform.Resumption
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.Buttons
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.Folding
import com.sqftware.gamenight.ui.GameTitle
import com.sqftware.gamenight.ui.Goal
import com.sqftware.gamenight.ui.Heading
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.LeaveDialog
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.NightScores
import com.sqftware.gamenight.ui.OverAll
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import com.sqftware.gamenight.ui.Panel
import com.sqftware.gamenight.ui.PausedGames
import com.sqftware.gamenight.ui.ReadingDialog
import com.sqftware.gamenight.ui.RuleRow
import com.sqftware.gamenight.ui.Tallies
import com.sqftware.gamenight.ui.chat.ChatButton
import com.sqftware.gamenight.ui.copy
import com.sqftware.gamenight.ui.playersOf
import com.sqftware.gamenight.ui.qr.QrCode
import com.sqftware.gamenight.ui.saying
import com.sqftware.gamenight.ui.share
import com.sqftware.gamenight.ui.startOf
import com.sqftware.gamenight.ui.table.allOf
import com.sqftware.gamenight.ui.text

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

/** The lobby of a host, who sits at [game] with its guests and checks which of them play it, as [onSitOut] is told. */
@Composable
fun HostLobby(
    place: Place,
    game: Game<*>,
    ways: WaysIn,
    paused: Map<KeptGame, Resumption>,
    onResume: (KeptGame) -> Unit,
    onRules: () -> Unit,
    onChangeGame: () -> Unit,
    onVote: () -> Unit,
    onNight: () -> Unit,
    onDeal: () -> Unit,
    onSitOut: (String, Boolean) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    val named = LocalWording.current.of(place.game)
    val takes = game.players
    val seated = place.players.size
    val full = seated >= takes.last
    val dealable = seated in takes
    var closing by rememberSaveable { mutableStateOf(false) }
    var showsWaysIn by rememberSaveable { mutableStateOf(true) }

    // A host sitting alone closes a table nobody else is at, which there is nothing to ask about
    val close = { if (seated == 1) onClose() else closing = true }

    val waitingFor = when {
        place.waiting.isNotEmpty() -> pluralStringResource(R.plurals.lobby_change_to_seat, takes.last, named, takes.last, allOf(place.waiting))
        full -> stringResource(R.string.lobby_full)
        else -> stringResource(R.string.lobby_for, named, playersOf(takes))
    }

    Lobby(
        place,
        stringResource(R.string.lobby_yours),
        onBack = close,
        onClear,
        footer = {
            Buttons {
                OutlinedButton(onClick = onChangeGame) { Text(stringResource(R.string.change_game)) }
                OutlinedButton(onClick = onVote, enabled = seated > 1) { Text(stringResource(R.string.vote)) }
                OutlinedButton(onClick = onNight) { Text(stringResource(R.string.night)) }
            }
            Buttons(Modifier.fillMaxWidth(), Alignment.End) {
                OutlinedButton(onClick = close) { Text(stringResource(R.string.close_table)) }
                Button(onClick = onDeal, enabled = dealable) { Text(startOf(game)) }
            }
        },
        instead = { PausedGames(paused, onResume) },
        empty = takes.first - seated,
        onSitOut = onSitOut,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(waitingFor, style = MaterialTheme.typography.bodyLarge)

            // A table with no seat left stops inviting
            if (!full) {
                Folding(stringResource(R.string.lobby_ways_in), showsWaysIn, onOpen = { showsWaysIn = it }) { Joining(ways) }
            }
        }

        HouseRules(place.guide.rules, onRules)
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

/**
 * The ways friends join, in the room and from elsewhere, side by side as equals and as tall as the taller. One is above the other only where
 * a card would be too narrow for a code a camera reads across the table, or the text too large for its words.
 */
@Composable
private fun Joining(ways: WaysIn) = BoxWithConstraints {
    val inRoom = @Composable { modifier: Modifier -> Panel(stringResource(R.string.lobby_in_room), modifier) { InTheRoom(ways) } }
    val elsewhere = @Composable { modifier: Modifier ->
        Panel(stringResource(R.string.lobby_elsewhere), modifier) {
            Icon(painterResource(R.drawable.ic_share), contentDescription = null, Modifier.size(32.dp))
            Caption(stringResource(R.string.lobby_elsewhere_text), small = true)
            FriendsElsewhere(ways.invitation, ways.onInvite)
        }
    }

    if ((maxWidth - GAP) / 2 >= NARROWEST && LocalDensity.current.fontScale <= LARGEST_TEXT) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            inRoom(Modifier.weight(1f).fillMaxHeight())
            elsewhere(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
            inRoom(Modifier.fillMaxWidth())
            elsewhere(Modifier.fillMaxWidth())
        }
    }
}

/** How narrow a card beside the other may be: a code about 120dp wide, as small as a camera reads across a table, in the margins of the card. */
private val NARROWEST = 150.dp

/** How wide the code is at most, for the ways to join to take little of a phone. */
private val CODE = 140.dp

/** The largest text that still fits beside the code. */
private const val LARGEST_TEXT = 1.3f

private val GAP = 8.dp

/** How friends on the same Wi-Fi join: by the table's code, or as its addresses say, each touched to copy it. */
@Composable
private fun ColumnScope.InTheRoom(ways: WaysIn) {
    if (!ways.reachable) {
        Caption(stringResource(R.string.lobby_no_wifi), error = true)
        return
    }

    val code = ways.code

    if (code != null) {
        QrCode(code, stringResource(R.string.lobby_code_described, code), Modifier.widthIn(max = CODE).fillMaxWidth().align(Alignment.CenterHorizontally))
        Caption(stringResource(R.string.lobby_scan), small = true)
    } else {
        Caption(stringResource(R.string.lobby_how_to_join), small = true)
    }

    ways.typed.forEachIndexed { index, address -> CopyChip(if (index == 0) stringResource(R.string.lobby_typed, address) else address, address) }
    ways.pages.forEachIndexed { index, page -> CopyLine(if (index == 0) stringResource(R.string.lobby_pages, page.shown) else page.shown, page) }
}

/** An address as typed in a browser, which needs no scheme, so that it fits on one line. */
private val String.shown get() = substringAfter("://")

/** A line of small [words] to copy [copied] by, for what is less often needed than a [CopyChip]. */
@Composable
private fun CopyLine(words: String, copied: String) {
    val context = LocalContext.current

    Row(Modifier.clickable { context.copy(copied) }, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Caption(words, Modifier.weight(1f, fill = false), small = true)
        Icon(painterResource(R.drawable.ic_copy), stringResource(R.string.copy), Modifier.size(16.dp))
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

/** While [returning], the guest has no line to its host. In a vote on the next game, those in [favorites] have a tab of their own. */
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
        Lobby(place, stringResource(R.string.table_of, host), onBack = leave, footer = { Waiting(R.string.lobby_waiting) }) {
            if (place.watching != null) {
                val named = LocalWording.current.of(place.game)
                val watching = if (place.sitsOut) stringResource(R.string.lobby_sitting_out, host, named) else pluralStringResource(R.plurals.lobby_will_watch, place.seats, named, place.seats)

                Text(watching, style = MaterialTheme.typography.bodyLarge)
            }
            // For a newcomer to read up while the host gets ready
            Goal(place.guide)
            HouseRules(place.guide.rules)
        }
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

/**
 * Where everyone waits for the next game, or for what can be played [instead], with so many seats still [empty] that the game needs filled.
 * Where there is [onSitOut], each guest is checked who plays, and one who does not may be checked while the game has a seat free.
 */
@Composable
private fun Lobby(
    place: Place,
    whose: String,
    onBack: () -> Unit,
    onClear: (() -> Unit)? = null,
    footer: @Composable ColumnScope.() -> Unit,
    instead: @Composable () -> Unit = {},
    empty: Int = 0,
    onSitOut: ((String, Boolean) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    BackHandler(onBack = onBack)
    KeepScreenOn()

    Page(footer) {
        GameTitle(place.game, place.guide)
        instead()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(whose, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ChatButton()
            }
            place.players.forEachIndexed { index, name ->
                PlayerRow(name, here = index == place.seat?.index, Modifier.testTag(playerTag(Seat(index))), onSitOut = onSitOut.takeIf { index > 0 })
            }
            repeat(empty) { EmptySeat() }
        }

        if (place.watchers.isNotEmpty()) {
            Text(stringResource(R.string.lobby_watchers), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                place.watchers.forEachIndexed { index, name -> PlayerRow(name, here = index == place.watching, isSeated = false, onSitOut = onSitOut, canPlay = place.free > 0) }
            }
        }

        content()

        val goal = place.goal

        if (goal != null || place.standings.isNotEmpty()) {
            Heading(stringResource(R.string.lobby_tonight), stringResource(R.string.lobby_clear), onClear)
            if (goal == null) {
                Tallies(place.standings.map { it.player to it.tally })
            } else {
                Caption("${stringResource(goal.prize.text)} ${goal.target?.let { goal.prize.saying(it) } ?: stringResource(R.string.night_endless)}")
                NightScores(goal, place.standings)
            }
        }
    }
}

/** The house [rules] a game is played by, with [onChange] for the host to change them, or as they are at this table for a guest. */
@Composable
private fun HouseRules(rules: List<HouseRule>, onChange: (() -> Unit)? = null) {
    if (rules.isEmpty()) return

    Panel(stringResource(if (onChange == null) R.string.how_to_play_rules else R.string.setup_house_rules), button = stringResource(R.string.lobby_rules_change), onButton = onChange) {
        rules.forEach { RuleRow(it) }
    }
}

/** One at the table, who [isSeated] or waits for a seat, and is [here] on this device. A guest is checked while they play, for the host to have them sit out, or play where they [canPlay]. */
@Composable
private fun PlayerRow(name: String, here: Boolean, modifier: Modifier = Modifier, isSeated: Boolean = true, onSitOut: ((String, Boolean) -> Unit)? = null, canPlay: Boolean = true) {
    val enabled = isSeated || canPlay
    // Read out as one thing, so that "You" is heard with the name it marks
    val merged = modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
    val checked = if (onSitOut == null) merged else merged.checkable(isSeated, MaterialTheme.shapes.medium, enabled) { onSitOut(name, !it) }

    Card(checked, colors = if (isSeated) CardDefaults.cardColors() else CardDefaults.outlinedCardColors(containerColor = Color.Transparent), border = CardDefaults.outlinedCardBorder().takeUnless { isSeated }) {
        Row(Modifier.padding(SeatPadding), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)

            if (here) {
                Text(stringResource(R.string.lobby_you), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            if (onSitOut != null) {
                Checkbox(isSeated, onCheckedChange = null, enabled = enabled)
            }
        }
    }
}

/** A card that is checked as a whole, with a [Checkbox] on it that shows whether it [isChecked]. */
internal fun Modifier.checkable(isChecked: Boolean, shape: Shape, enabled: Boolean = true, onCheck: (Boolean) -> Unit) =
    clip(shape).toggleable(isChecked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheck)

/** A seat nobody has taken yet, as wide and tall as one somebody has, but only outlined in dashes. */
@Composable
private fun EmptySeat() {
    val shape = CardDefaults.shape
    val edge = MaterialTheme.colorScheme.outline

    Box(
        Modifier.fillMaxWidth().drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val dashes = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())))

            onDrawBehind { drawOutline(outline, edge, style = dashes) }
        },
    ) {
        Text(stringResource(R.string.lobby_empty_seat), Modifier.padding(SeatPadding), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
    }
}

private val SeatPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)

/** How many the game on the table takes, which those waiting for a seat are told. */
private val Place.seats get() = players.size + free
