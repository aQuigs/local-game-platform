package com.sqftware.gamenight.ui.table

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Guide
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Snapshot
import com.sqftware.gamenight.ui.HowToPlay
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.LeaveDialog
import kotlinx.coroutines.delay

/** [away] is a player whose device has lost its line to the table. */
data class Player(val seat: Seat, val name: String, val away: Boolean = false)

/**
 * Whose game this is to run, which decides what the player here may do about the game itself: only the phone running it
 * can deal again, and what leaving costs depends on who leaves. [onLeave] leaves the table for good.
 */
sealed interface Role {
    val onLeave: () -> Unit

    /** Every seat is played on this phone, and the game ends with it. */
    class OnePhone(val onPlayAgain: () -> Unit, override val onLeave: () -> Unit) : Role

    /**
     * This phone hosts the table. [onLobby] puts the game away, finished or not, and keeps the table; leaving closes it
     * for everyone.
     */
    class Host(val onPlayAgain: () -> Unit, val onLobby: () -> Unit, override val onLeave: () -> Unit) : Role

    /**
     * A guest at [host]'s table, where only the host deals. Leaving takes nobody else along, and the host keeps its
     * seat for as long as the game it was dealt into lasts. While [returning] it has no line to the host, and so no moves.
     */
    class Guest(val host: String, val returning: Boolean = false, override val onLeave: () -> Unit) : Role
}

/** How long a seat's moves are shown before they can be touched. */
private const val SETTLE_MILLIS = 400L

/** How long the last play of a game is shown before its result covers the table. */
private const val LAST_PLAY_MILLIS = 1_000L

/**
 * A card game in progress, for the seats played on this device. It reaches the game only through each seat's [links]
 * entry, so it is the same screen whether the match runs here or on another phone. [guide] is how its [game] is played.
 */
@Composable
fun TableScreen(players: List<Player>, links: List<SeatLink<CardMove, TableView>>, role: Role, game: String = "", guide: Guide = Guide()) {
    // A new game brings new links, and what follows one game's links must not outlive them
    key(links) {
        LinkedTable(players, links, role, game, guide)
    }
}

@Composable
private fun LinkedTable(players: List<Player>, links: List<SeatLink<CardMove, TableView>>, role: Role, game: String, guide: Guide) {
    val snapshots = links.associate { it.seat to it.snapshots.collectAsState(initial = null).value }
    val returning = role is Role.Guest && role.returning
    // With no line there is nothing to offer, and what is offered once it is back is offered afresh
    val touchable = snapshots.mapValues { (_, snapshot) -> settledMoves(snapshot.takeUnless { returning }) }
    // The table is drawn as the first seat here sees it. Several seats are here only for a game that shows every seat the same
    val shown = snapshots[links.first().seat]
    val over = shown?.outcome != null
    val resultDue by produceState(initialValue = false, over) {
        if (over) {
            delay(LAST_PLAY_MILLIS)
            value = true
        }
    }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var reading by rememberSaveable { mutableStateOf(false) }

    // Not on a phone everyone plays around, where some seat's turn is always starting
    if (links.size == 1 && shown != null) {
        TickAsTurnStarts(hasMove = shown.moves.isNotEmpty())
    }

    BackHandler {
        when (role) {
            // Leaving a game under way ends it for everyone, so that is asked about first. One that is over, or whose
            // table has yet to arrive, has nothing to lose.
            is Role.OnePhone -> if (shown != null && !over) leaving = true else role.onLeave()

            // The table outlives its games: back from one that is over is back to the lobby, which asks before it
            // closes. One under way ends for everyone either way, so that is asked about
            is Role.Host -> if (over) role.onLobby() else leaving = true

            // A guest leaves a seat the others may be waiting on, so it is always asked
            is Role.Guest -> leaving = true
        }
    }

    if (shown != null) {
        KeepScreenOn()

        Box(Modifier.fillMaxSize()) {
            CardTable(
                TableUi(
                    view = shown.view,
                    seats = players.map { SeatUi(it.seat, it.name, toAct = it.seat in shown.toAct, here = it.seat in snapshots, it.away) },
                    moves = touchable,
                    // A game that is over has its own say of what comes next
                    holdup = if (over) null else holdup(role, players, shown.toAct, here = snapshots.keys, onWayOut = { leaving = true }),
                ),
                onMove = { seat, move -> snapshots[seat]?.let { seen -> links.first { it.seat == seat }.play(move, seen.version) } },
                Modifier.safeDrawingPadding(),
                onHowToPlay = { reading = true }.takeUnless { guide.isEmpty },
            )

            shown.outcome?.takeIf { resultDue }?.let { outcome ->
                GameOver(outcome, players, here = snapshots.keys, said = shown.view.notice) { WhatNext(role, onLeave = { leaving = true }) }
            }
        }
    }

    if (leaving) {
        Leaving(role, over, onStay = { leaving = false })
    }
    if (reading) {
        HowToPlay(game, guide, onClose = { reading = false })
    }
}

/** What keeps the player here from playing on, if it is anyone's line: their own, or on the host's phone a guest's. */
@Composable
private fun holdup(role: Role, players: List<Player>, toAct: Set<Seat>, here: Set<Seat>, onWayOut: () -> Unit): Holdup? = when {
    role is Role.Guest && role.returning -> Holdup(stringResource(R.string.reconnecting), stringResource(R.string.leave), onWayOut)

    // Not while the host has a move of its own to make, which is what it should be looking at
    role is Role.Host && here.none { it in toAct } && players.any { it.away && it.seat in toAct } -> Holdup(words = null, stringResource(R.string.over_lobby), onWayOut)

    else -> null
}

/** Asks before leaving, in words that are true of whoever is leaving: what it ends, and for whom. */
@Composable
private fun Leaving(role: Role, over: Boolean, onStay: () -> Unit) {
    val stay = stringResource(if (over) R.string.stay else R.string.table_stay)

    when (role) {
        is Role.OnePhone -> LeaveDialog(
            title = stringResource(R.string.table_leave_title),
            text = stringResource(R.string.table_leave_text),
            stay = stay,
            leave = stringResource(R.string.leave),
            onStay = onStay,
            onLeave = role.onLeave,
        )

        // The way out of a game that cannot go on, as when a guest has gone quiet, without sending the others home
        is Role.Host -> LeaveDialog(
            title = stringResource(R.string.table_end_title),
            text = stringResource(R.string.table_end_text),
            stay = stay,
            leave = stringResource(R.string.close_table),
            onStay = onStay,
            onLeave = role.onLeave,
            instead = stringResource(R.string.over_lobby),
            onInstead = {
                onStay()
                role.onLobby()
            },
        )

        is Role.Guest -> LeaveDialog(
            title = stringResource(R.string.leave_title, role.host),
            // A host keeps a seat through the game it was dealt into and no longer, so only then is there one to come back to
            text = stringResource(R.string.table_guest_leave_text).takeUnless { over },
            stay = stay,
            leave = stringResource(R.string.leave),
            onStay = onStay,
            onLeave = role.onLeave,
        )
    }
}

/** Ticks, for a player looking elsewhere, as a seat that had no move is given one. */
@Composable
private fun TickAsTurnStarts(hasMove: Boolean) {
    val haptics = LocalHapticFeedback.current
    // Saved, so that turning the phone during a turn does not start it again
    var hadMove by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(hasMove) {
        if (hasMove && !hadMove) {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        }
        hadMove = hasMove
    }
}

/**
 * The moves a seat may touch now: those it is offered, once they have been on screen for a moment. A tap already on its
 * way when the table changes, such as the second of a double tap, then lands on nothing instead of acting on a table its
 * player has not taken in. Moves a seat was already offered stay touchable while other seats play.
 */
@Composable
private fun settledMoves(snapshot: Snapshot<CardMove, TableView>?): List<CardMove> {
    val offer = snapshot?.offeredSince
    var settled by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(offer) {
        delay(SETTLE_MILLIS)
        settled = offer
    }

    return if (snapshot != null && settled == offer) snapshot.moves else emptyList()
}

/**
 * How the game ended, over the table as it left it, and under that whatever [next] offers. First comes what the game
 * [said] of its end, since only the game knows what its result means: who took the last trick, or who was left holding
 * cards. Then who placed where, with the seats played [here] picked out when others played too. It scrolls, since a
 * full table's places do not fit a phone held sideways.
 */
@Composable
private fun GameOver(outcome: Outcome, players: List<Player>, here: Set<Seat>, said: Notice?, next: @Composable () -> Unit) {
    val ordinals = stringArrayResource(R.array.places)
    val othersPlayed = players.any { it.seat !in here }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)).safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.over_title), style = MaterialTheme.typography.headlineSmall)

                if (said != null) {
                    Text(said.about(players.firstOrNull { it.seat == said.seat }?.name), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }

                outcome.places.forEachIndexed { place, seats ->
                    val names = players.filter { it.seat in seats }.joinToString { it.name }
                    // A place past the last one there is a word for is given as its number
                    val ordinal = ordinals.getOrElse(place) { (place + 1).toString() }
                    val mine = othersPlayed && seats.any { it in here }

                    Text(
                        stringResource(R.string.over_place, ordinal, names),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                    )
                }

                next()
            }
        }
    }
}

/** What a finished game leaves its player to do. Only the phone that runs the game can deal another. */
@Composable
private fun WhatNext(role: Role, onLeave: () -> Unit) {
    when (role) {
        is Role.OnePhone -> Choices(R.string.over_done, role.onLeave, R.string.over_again, role.onPlayAgain)
        is Role.Host -> Choices(R.string.over_lobby, role.onLobby, R.string.over_again, role.onPlayAgain)

        is Role.Guest -> {
            Text(if (role.returning) stringResource(R.string.reconnecting) else stringResource(R.string.lobby_waiting, role.host), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            OutlinedButton(onClick = onLeave) { Text(stringResource(R.string.leave)) }
        }
    }
}

@Composable
private fun Choices(other: Int, onOther: () -> Unit, main: Int, onMain: () -> Unit) {
    // On its own line when both do not fit on one, as on a narrow phone set to large text
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(onClick = onOther) { Text(stringResource(other)) }
        Button(onClick = onMain) { Text(stringResource(main)) }
    }
}
