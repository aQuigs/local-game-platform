package com.sqftware.gamenight.ui.lobby

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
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
import com.sqftware.gamenight.platform.KeptGame
import com.sqftware.gamenight.platform.Pick
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.Prize
import com.sqftware.gamenight.platform.PublicAddress
import com.sqftware.gamenight.platform.Resumption
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.canSeatMore
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.ui.Buttons
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.ChoiceMenu
import com.sqftware.gamenight.ui.Folding
import com.sqftware.gamenight.ui.Goal
import com.sqftware.gamenight.ui.GuideButton
import com.sqftware.gamenight.ui.Heading
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.LeaveDialog
import com.sqftware.gamenight.ui.LocalSettings
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.NightScores
import com.sqftware.gamenight.ui.OverAll
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Panel
import com.sqftware.gamenight.ui.PausedGames
import com.sqftware.gamenight.ui.ReadingDialog
import com.sqftware.gamenight.ui.RuleRow
import com.sqftware.gamenight.ui.SeatMore
import com.sqftware.gamenight.ui.SettingButton
import com.sqftware.gamenight.ui.Tallies
import com.sqftware.gamenight.ui.chat.ChatButton
import com.sqftware.gamenight.ui.checkable
import com.sqftware.gamenight.ui.copy
import com.sqftware.gamenight.ui.playersOf
import com.sqftware.gamenight.ui.qr.QrCode
import com.sqftware.gamenight.ui.saying
import com.sqftware.gamenight.ui.setup.GamePage
import com.sqftware.gamenight.ui.share
import com.sqftware.gamenight.ui.startOf
import com.sqftware.gamenight.ui.table.allOf
import com.sqftware.gamenight.ui.text

fun playerTag(seat: Seat) = "player:${seat.index}"

fun pickTag(player: String) = "pick:$player"

const val PUBLIC_ADDRESS_TAG = "public address"

/** How much more the host may give everyone at once. */
private val topUps = listOf(10_000, 20_000, 50_000, 100_000)

/**
 * How friends get to a host's table. Any of the [addresses], the best first, reaches it typed in the app or in a browser, each a link where there is
 * one. [code] is the address a phone's camera is shown. [invitation] is how far the host has got with inviting friends who are not nearby.
 */
class WaysIn(
    val reachable: Boolean,
    val addresses: List<String>,
    val code: String?,
    val invitation: Invitation?,
    val onInvite: (PublicAddress?) -> Unit,
)

/**
 * The lobby of a host, who sits at [game] with its guests on the page that set it up, where [onRules] changes the [rules] it is played by, [onSeatMore] has more
 * play than it is meant for, and has each of them play it or not, and for which team, as [onPick] is told. Guests may be there before there is any game. The [ways] in are folded away unless it [showsWaysIn].
 */
@Composable
fun HostLobby(
    place: Place,
    game: Game<*>?,
    rules: Rules,
    ways: WaysIn,
    showsWaysIn: Boolean,
    onShowWaysIn: (Boolean) -> Unit,
    paused: Map<KeptGame, Resumption>,
    onResume: (KeptGame) -> Unit,
    onRules: (Rules) -> Unit,
    onSeatMore: (Boolean) -> Unit,
    onChangeGame: () -> Unit,
    onVote: () -> Unit,
    onNight: () -> Unit,
    onDeal: () -> Unit,
    onPick: (String, Pick) -> Unit,
    onTopUp: (Int) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
    onTell: (String) -> Unit,
) {
    val named = game?.let { LocalWording.current.of(it.name) } ?: stringResource(R.string.table_of, place.host)
    val seated = place.players.size
    val isAlone = seated + place.watchers.size == 1
    val full = place.free == 0
    val seatsMore = game != null && place.seats > game.usualMost
    var closing by rememberSaveable { mutableStateOf(false) }

    // A host sitting alone closes a table nobody else is at, which there is nothing to ask about
    val close = { if (isAlone) onClose() else closing = true }

    val waitingFor = when {
        game != null && place.waiting.isNotEmpty() ->
            pluralStringResource(if (place.seats < game.players.last) R.plurals.lobby_seat_more else R.plurals.lobby_change_to_seat, place.seats, named, place.seats, allOf(place.waiting))
        full -> stringResource(R.string.lobby_full)
        game == null -> stringResource(R.string.lobby_for_any)
        else -> stringResource(R.string.lobby_for, named, playersOf(game, seatsMore))
    }

    KeepScreenOn()

    val footer: @Composable ColumnScope.() -> Unit = {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Buttons(Modifier.weight(1f)) {
                if (game == null) {
                    Button(onClick = onChangeGame) { Text(stringResource(R.string.pick_game)) }
                } else {
                    OutlinedButton(onClick = onChangeGame) { Text(stringResource(R.string.change_game)) }
                }
                OutlinedButton(onClick = onVote, enabled = !isAlone) { Text(stringResource(R.string.lobby_vote)) }
            }
            if (game != null) {
                Button(onClick = onDeal, enabled = seated in game.players && place.overfull == null && place.leftOver == 0 && place.broke.isEmpty()) { Text(startOf(game)) }
            }
        }
    }
    val content: @Composable ColumnScope.() -> Unit = {
        PausedGames(paused, onResume)
        // Nobody sits out before there is a game to sit out
        Seated(place, stringResource(R.string.setup_players), empty = (game?.players?.first ?: 0) - seated) { player -> { pick: Pick -> onPick(player, pick) }.takeIf { game != null } }
        if (game?.canSeatMore == true) SeatMore(game, seatsMore, onSeatMore)
        Tonight(place) {
            if (place.goal?.prize == Prize.MONEY) TopUp(onTopUp)
            TextButton(onClick = onNight) { Text(stringResource(if (place.goal == null) R.string.lobby_keep_score else R.string.change)) }
            if (place.isScored) {
                TextButton(onClick = onClear) { Text(stringResource(R.string.lobby_clear)) }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(waitingFor, style = MaterialTheme.typography.bodyLarge)

            // A table with no seat left stops inviting
            if (!full) {
                Folding(stringResource(R.string.lobby_ways_in), showsWaysIn, onShowWaysIn) { Joining(ways) }
            }
        }
    }

    if (game == null) {
        Page(named, close, footer = footer, content = content)
    } else {
        GamePage(game, rules, seated, close, onRules, onTell, footer, content = content)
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
fun InviteBack(ways: WaysIn, own: List<Pair<String, String>>, onClose: () -> Unit) = OverAll(onClose) {
    Page(stringResource(R.string.invite_back), onClose) {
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

    if (ways.addresses.isNotEmpty()) {
        Caption(stringResource(R.string.lobby_addresses), small = true)
        ways.addresses.forEach { CopyLine(it) }
    }
}

/** An [address] to copy, for less room than a [CopyChip] takes: small, and as it is typed, without what a link has around it. */
@Composable
private fun CopyLine(address: String) {
    val context = LocalContext.current

    Row(Modifier.clickable { context.copy(address) }, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Caption(address.substringAfter("://").substringBefore("/"), Modifier.weight(1f, fill = false), small = true)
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

/** While [returning], the guest has no line to its host. In a game with teams they pick their own, as [onPick] is told, and in any they may come back from sitting out. In a vote on the next game, those in [favorites] have a tab of their own. */
@Composable
fun GuestLobby(place: Place, returning: Boolean, favorites: Set<String>, onVote: (String, Boolean) -> Unit, onPick: (Pick) -> Unit, onLeave: () -> Unit) {
    val host = place.host
    val ballot = place.ballot
    var category by rememberSaveable { mutableStateOf(GameCategory.CARDS) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val leave = { leaving = true }

    @Composable
    fun Waiting(words: Int) = Text(if (returning) stringResource(R.string.reconnecting) else stringResource(words, host), style = MaterialTheme.typography.bodyLarge)

    val table = stringResource(R.string.table_of, host)
    val hasGame = place.game != null
    val named = place.game?.let(LocalWording.current::of) ?: table

    if (ballot == null) {
        KeepScreenOn()
        Page(named, leave, place.game, beside = { GuideButton(place.game.orEmpty(), place.guide) }, footer = { Waiting(if (hasGame) R.string.lobby_waiting else R.string.lobby_waiting_pick) }) {
            Seated(place, if (hasGame) table else stringResource(R.string.setup_players)) { player -> onPick.takeIf { player == place.me && (place.teams != null || place.sitsOut) } }
            Tonight(place)
            if (hasGame && place.watching != null) {
                val watching = if (place.sitsOut) stringResource(R.string.lobby_sitting_out, named) else pluralStringResource(R.plurals.lobby_will_watch, place.seats, named, place.seats)

                Text(watching, style = MaterialTheme.typography.bodyLarge)
            }
            // For a newcomer to read up while the host gets ready
            Goal(place.guide)
            if (place.guide.rules.isNotEmpty()) {
                Panel(stringResource(R.string.how_to_play_rules)) { place.guide.rules.forEach { RuleRow(it) } }
            }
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

/** The ways from a page of the table to its chat and to the settings that can be changed there. */
@Composable
internal fun TableButtons() = Row(verticalAlignment = Alignment.CenterVertically) {
    ChatButton()
    // The gear comes last, as at home
    LocalSettings.current.entries.reversed().forEach { (setting, open) -> SettingButton(setting, open) }
}

/**
 * Who sits at the table, under a [heading], with so many seats still [empty] that the game needs filled, and who waits for a seat. What each
 * is to be in the game can be picked where there is a [picking] of it, for one who does not play only while the game has a seat free.
 */
@Composable
private fun Seated(place: Place, heading: String, empty: Int = 0, picking: (player: String) -> ((Pick) -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Heading(heading) { TableButtons() }
        place.players.forEachIndexed { index, name ->
            // For an open menu to stay with its player as others come and go
            key(name) {
                PlayerRow(name, place, Pick(place.picks.getOrNull(index)), here = index == place.seat?.index, Modifier.testTag(playerTag(Seat(index))), picking(name))
            }
        }
        repeat(empty) { EmptySeat() }
        place.teams?.run { overfull(place.picks)?.let { Caption(stringResource(R.string.lobby_team_full, it, most), error = true) } }
        place.leftOver.takeIf { it > 0 }?.let { Caption(pluralStringResource(R.plurals.lobby_left_over, it, it), error = true) }
        if (place.broke.isNotEmpty()) Caption(stringResource(R.string.lobby_broke, allOf(place.broke)), error = true)
    }

    if (place.watchers.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading(stringResource(R.string.lobby_watchers))
            place.watchers.forEachIndexed { index, name -> key(name) { PlayerRow(name, place, Pick(sitsOut = true), here = index == place.watching, onPick = picking(name)) } }
        }
    }
}

/** For the host to give everyone at once more to play with, by [onTopUp]. */
@Composable
private fun TopUp(onTopUp: (Int) -> Unit) {
    val resources = LocalResources.current

    // Nothing is chosen, since each tap gives it anew
    ChoiceMenu<Int?>("top up", topUps, null, title = { resources.run { if (it == null) getString(R.string.lobby_top_up) else getString(R.string.lobby_top_up_each, it.dollars) } }) { onTopUp(checkNotNull(it)) }
}

/** How the night stands, once there is anything to tell of it or the host has [actions] for it. */
@Composable
private fun Tonight(place: Place, actions: (@Composable RowScope.() -> Unit)? = null) {
    val goal = place.goal

    if (actions == null && !place.isScored) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Heading(stringResource(R.string.lobby_tonight), actions ?: {})
        if (goal != null) {
            Caption("${goal.text} ${goal.target?.let { goal.prize.saying(it) } ?: stringResource(R.string.night_endless)}")
            NightScores(goal, place.standings)
        } else if (place.standings.isNotEmpty()) {
            Tallies(place.standings.map { it.player to it.tally })
        }
    }
}

/** Whether the night is played for something, or has anything to tell of yet. */
private val Place.isScored get() = goal != null || standings.isNotEmpty()

/**
 * One at the table of [place], [here] on this device or another, who is to be what they [pick] in the game: on one of its teams if it has any,
 * and else checked while they play. Where there is [onPick] it can be changed.
 */
@Composable
private fun PlayerRow(name: String, place: Place, pick: Pick, here: Boolean, modifier: Modifier = Modifier, onPick: ((Pick) -> Unit)?) {
    val teams = place.teams
    val isSeated = !pick.sitsOut
    val enabled = isSeated || place.free > 0
    // Read out as one thing, so that "You" is heard with the name it marks
    val merged = modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
    val checked = if (onPick == null || teams != null) merged else merged.checkable(isSeated, MaterialTheme.shapes.medium, enabled) { onPick(Pick(sitsOut = !it)) }

    Card(checked, colors = if (isSeated) CardDefaults.cardColors() else CardDefaults.outlinedCardColors(containerColor = Color.Transparent), border = CardDefaults.outlinedCardBorder().takeUnless { isSeated }) {
        Row(Modifier.padding(if (teams != null && onPick != null) MenuPadding else SeatPadding), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)

            if (here) {
                Text(stringResource(R.string.lobby_you), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            if (teams != null) {
                TeamOf(name, pick, teams, enabled, onPick)
            } else if (onPick != null) {
                Checkbox(isSeated, onCheckedChange = null, enabled = enabled)
            }
        }
    }
}

/** Which of the [teams] a [player] is to be on, to change in a menu that sitting out is one more choice in, where there is [onPick]. */
@Composable
private fun TeamOf(player: String, pick: Pick, teams: Teams, enabled: Boolean, onPick: ((Pick) -> Unit)?) {
    val random = stringResource(R.string.lobby_random)
    val sitOut = stringResource(R.string.lobby_sit_out)
    val title = { choice: Pick -> if (choice.sitsOut) sitOut else choice.team?.let(teams.names::getOrNull) ?: random }

    if (onPick != null) {
        val choices = listOf(Pick()) + teams.names.indices.map { Pick(it) } + Pick(sitsOut = true)

        ChoiceMenu(pickTag(player), choices, pick, title, enabled, onChoose = onPick)
    } else if (!pick.sitsOut) {
        Text(title(pick), style = MaterialTheme.typography.labelLarge)
    }
}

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

// A menu has space of its own around it
private val MenuPadding = PaddingValues(start = 16.dp, end = 4.dp)

/** How many the game on the table takes, which those waiting for a seat are told. */
private val Place.seats get() = players.size + free
