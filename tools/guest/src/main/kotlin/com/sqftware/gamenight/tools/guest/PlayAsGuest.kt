package com.sqftware.gamenight.tools.guest

import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Guest
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.butToResign
import com.sqftware.gamenight.table.isIdle
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch

/**
 * Sits down as [name] at the card table [line] reaches and plays every game dealt there, each move a [pause] after it
 * is offered, until it is no longer at the table. It [say]s each thing that happens, and answers why it left. What it
 * leaves to chance is seeded by its name, so that two runs differ only where the table does.
 */
suspend fun playAsGuest(line: Connection, name: String, pause: Duration, say: (String) -> Unit): Parting = coroutineScope {
    val guest = Guest()
    val random = Random(name.hashCode())
    launch { guest.join(line, name) }

    var seated: Pair<Seat?, List<String>>? = null
    // Another guest's line dropping, or a game being counted, changes nothing this one does, and is not to set it playing the same game afresh
    val untilParted = guest.visit.distinctUntilChangedBy { listOf(it.place?.seat, it.place?.players, it.place?.link, it.parted) }.transformWhile {
        emit(it)
        it.parted == null
    }

    untilParted.collectLatest { visit ->
        val place = visit.place

        if (visit.parted != null) {
            say("Left: ${visit.parted}")
        } else if (place != null) {
            val seating = place.seat to place.players
            if (seating != seated) {
                seated = seating
                say("${place.seat?.let { "In seat ${it.index}" } ?: "Watching"} at a table of ${place.players.joinToString()}")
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
suspend fun SeatLink.playEachOffer(players: List<String>, pause: Duration, random: Random, say: (String) -> Unit) {
    var latest: Snapshot? = null
    // Other seats' moves bring new snapshots of the same offer, which is to be answered only once. So this decides anew as what it goes by has changed: the offer, whether
    // anyone waits for it and whether the game holds. What was typed may have been refused, so that is looked at each time.
    val untilOver = snapshots.onEach { latest = it }.distinctUntilChangedBy { now -> listOf(now.offeredSince, now.outcome, now.hold, now.isIdle(seat), now.version.takeIf { now.moves.any { it is Move.Write } }) }.transformWhile {
        emit(it)
        it.outcome == null
    }

    untilOver.collectLatest { now ->
        val outcome = now.outcome
        if (outcome != null) say("Result: ${outcome.named(players)}")
        if (now.isIdle(seat) && random.nextInt(8) > 0 || seat !in now.toAct && now.moves.butToResign.isEmpty()) return@collectLatest

        var move = now.sensibleMove(random)
        var goesOn = false
        while (move != null) {
            // What goes on is said once, and made again as soon as a screen would
            delay(if (goesOn) GOES_ON else pause)
            if (!goesOn) say("Played $move")
            play(move, now.version)

            // A tilt or a hold goes on from what it has done so far, which comes in snapshots of the same offer. A like leaves that still to be answered
            goesOn = move.isOngoing && move !is Move.Write && move !is Move.Like
            if (goesOn || move is Move.Like) {
                move = latest?.takeUnless { it.isIdle(seat) }?.sensibleMove(random)
                continue
            }

            // A refusal that changes nothing on the screen brings no new snapshot
            delay(LONGEST_SILENCE)
            move = now.sensibleMove(random).takeIf { it is Move.Write }
        }
    }
}

private val LONGEST_SILENCE = 2.seconds
private val GOES_ON = 50.milliseconds

private fun Outcome.named(players: List<String>) =
    places.withIndex().joinToString { (place, seats) -> "${place + 1}. ${seats.joinToString(" and ") { players[it.index] }}" }
