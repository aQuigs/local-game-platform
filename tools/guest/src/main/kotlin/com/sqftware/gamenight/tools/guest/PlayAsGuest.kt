package com.sqftware.gamenight.tools.guest

import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.CardWire
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.cards.sensibleMove
import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Guest
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.SeatLink
import kotlin.random.Random
import kotlin.time.Duration
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch

/**
 * Sits down as [name] at the card table [line] reaches and plays every game dealt there, each move a [pause] after it
 * is offered, until it is no longer at the table. It [say]s each thing that happens, and answers why it left. What it
 * leaves to chance is seeded by its name, so that two runs differ only where the table does.
 */
suspend fun playAsGuest(line: Connection, name: String, pause: Duration, say: (String) -> Unit): Parting = coroutineScope {
    val guest = Guest(CardWire)
    val random = Random(name.hashCode())
    launch { guest.join(line, name) }

    var seated: Place<CardMove, TableView>? = null
    // Another guest's line dropping changes nothing this one does, and is not to set it playing the same game afresh
    val unlessAway = guest.visit.map { it.copy(place = it.place?.copy(away = emptySet())) }.distinctUntilChanged()
    val untilParted = unlessAway.transformWhile {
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
                link.playEachOffer(place.players, pause, random, say)
            }
        }
    }

    checkNotNull(guest.visit.value.parted)
}

/**
 * Plays this seat's game to its end, each move a [pause] after it is offered. It [say]s each
 * move it makes and then the result, naming the [players] by their seats.
 */
suspend fun SeatLink<CardMove, TableView>.playEachOffer(players: List<String>, pause: Duration, random: Random, say: (String) -> Unit) {
    // Other seats' moves bring new snapshots of the same offer, which is to be answered only once
    val untilOver = snapshots.distinctUntilChangedBy { it.offeredSince to it.outcome }.transformWhile {
        emit(it)
        it.outcome == null
    }

    untilOver.collectLatest { now ->
        val outcome = now.outcome
        val move = now.sensibleMove(random)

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
