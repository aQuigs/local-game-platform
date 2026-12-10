package com.sqftware.gamenight

import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.CueSettings
import com.sqftware.gamenight.platform.Cues
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.table.rolled
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * What a player should know of, now that they are shown [now] and were last shown [before], if anything yet. It may be that it is
 * [seat]'s turn, which a phone everyone plays around tells nobody. It was if [wasTurn], whatever has happened by itself since.
 */
fun cues(before: Snapshot?, now: Snapshot, seat: Seat?, wasTurn: Boolean = seat != null && before?.isTurnOf(seat) == true): List<Cue> = listOfNotNull(
    *PieceKind.entries.map { kind -> kind.moved?.takeIf { before != null && now.view.pilesOf(kind) != before.view.pilesOf(kind) } }.toTypedArray(),
    Cue.DICE_ROLLED.takeIf { before != null && rolled(before.view, now.view).isNotEmpty() },
    now.view.notice?.takeIf { before != null && it != before.view.notice }?.sound?.cue,
    when {
        now.outcome != null -> Cue.GAME_OVER.takeIf { before != null && before.outcome == null }
        seat != null && now.isTurnOf(seat) && !wasTurn -> Cue.YOUR_TURN
        else -> null
    },
)

/** What is heard as a piece comes to another pile. */
private val PieceKind.moved: Cue? get() = when (this) {
    PieceKind.CARD -> Cue.CARD_MOVED
    PieceKind.CHECKER -> Cue.CHECKER_MOVED
    PieceKind.FLAP -> Cue.FLAP_MOVED
    PieceKind.DOMINO -> Cue.TILE_MOVED
    PieceKind.DIE -> null
}

private val Sound.cue: Cue get() = when (this) {
    Sound.KNOCK -> Cue.KNOCK
    Sound.BUST -> Cue.BUST
}

private fun TableView.pilesOf(kind: PieceKind) = piles.filter { it.kind == kind }

/**
 * Whether the table waits on [seat] alone, or while another still in the game, as far as its piles tell, is not waited on.
 * Where every seat is, as to turn a card each, nobody is kept waiting.
 */
private fun Snapshot.isTurnOf(seat: Seat): Boolean = seat in toAct && (toAct.size == 1 || view.seatsWithPieces.any { it !in toAct })

private val TableView.seatsWithPieces: List<Seat> get() = piles.filter { it.pieces.isNotEmpty() }.mapNotNull { it.id.seat }

/** Gives a player the cues of the games played on this phone, as their [settings] have it. */
class TableCues(private val settings: () -> CueSettings) {
    // Kept between one follow and the next, since a line that is back or a screen that is rebuilt goes on with the same game
    private var last: Pair<SeatLink, Snapshot>? = null
    private var wasTurn = false

    /** Follows the latest game of [games], each the links to its seats played here and empty between games, and gives its [cues]. */
    suspend fun follow(games: Flow<List<SeatLink>>, cues: Cues) = games.distinctUntilChanged().collectLatest { links ->
        // Any of several seats will do: what the others do shows in its view too
        links.firstOrNull()?.let { follow(it, cues, shared = links.size > 1) }
    }

    /** Has [cues] stand by through each game of [games], if they are to be heard. */
    suspend fun standBy(games: Flow<List<SeatLink>>, cues: Cues) = games.map { it.isNotEmpty() && settings().sound }.distinctUntilChanged().collectLatest { heard ->
        if (heard) {
            cues.standBy()
        }
    }

    private suspend fun follow(link: SeatLink, cues: Cues, shared: Boolean) = coroutineScope {
        launch {
            link.snapshots.collect { now ->
                val before = last?.takeIf { it.first === link }?.second
                val turn = if (now.toAct.isEmpty()) wasTurn && before != null else now.isTurnOf(link.seat)

                cues(before, now, link.seat.takeUnless { shared }, wasTurn && before != null).forEach { cues.give(it) }
                last = link to now
                wasTurn = turn
            }
        }

        // Not on a phone everyone plays around, where it is always someone's turn
        if (!shared) {
            launch { remind(link, cues) }
        }
    }

    private suspend fun remind(link: SeatLink, cues: Cues) {
        // The wait starts again when the seat is offered moves afresh, and not whenever another seat moves
        val waitedOnSince = link.snapshots.map { now -> now.offeredSince.takeIf { now.isTurnOf(link.seat) } }.distinctUntilChanged()

        waitedOnSince.collectLatest { since ->
            val interval = settings().reminder

            while (since != null && interval != null) {
                delay(interval)
                cues.give(Cue.YOUR_TURN)
            }
        }
    }

    private fun Cues.give(cue: Cue) {
        if (settings().isHeard(cue)) {
            sound(cue)
        }
        // Play makes a sound too often to be felt each time
        if (settings().vibration && !cue.isSoundOfPlay) {
            vibrate(cue)
        }
    }
}
