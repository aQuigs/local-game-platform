package com.sqftware.gamenight.tools.guest

import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Guest
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.SeatLink
import kotlin.time.Duration
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch

/**
 * Sits down as [name] at the card table [line] reaches and plays every game dealt there, always the first move it is
 * offered and a [pause] after it is offered, until it is no longer at the table. It [say]s each thing that happens, and
 * answers why it left.
 */
internal suspend fun playAsGuest(line: Connection, name: String, pause: Duration, say: (String) -> Unit): Parting = coroutineScope {
    val guest = Guest(line, CardWire)
    launch { guest.join(name) }

    var seated: Place<CardMove, TableView>? = null
    val untilParted = guest.visit.transformWhile {
        emit(it)
        it.parted == null
    }

    untilParted.collectLatest { visit ->
        val place = visit.place

        if (visit.parted != null) {
            say("Left: ${visit.parted}")
        } else if (place != null) {
            val seating = place.copy(link = null)
            if (seating != seated) {
                seated = seating
                say("In seat ${place.seat.index} at a table of ${place.players.joinToString()}")
            }

            place.link?.let { link ->
                say("Dealt a game")
                link.playFirstMoves(place.players, pause, say)
            }
        }
    }

    checkNotNull(guest.visit.value.parted)
}

private suspend fun SeatLink<CardMove, TableView>.playFirstMoves(players: List<String>, pause: Duration, say: (String) -> Unit) {
    // Other seats' moves bring new snapshots of the same offer, which is to be answered only once
    snapshots.distinctUntilChangedBy { it.offeredSince to it.outcome }.collectLatest { now ->
        val outcome = now.outcome
        val move = now.moves.firstOrNull()

        if (outcome != null) {
            say("Result: ${outcome.named(players)}")
        } else if (move != null) {
            delay(pause)
            say("Played $move")
            play(move, now.version)
        }
    }
}

private fun Outcome.named(players: List<String>) =
    places.withIndex().joinToString { (place, seats) -> "${place + 1}. ${seats.joinToString(" and ") { players[it.index] }}" }
