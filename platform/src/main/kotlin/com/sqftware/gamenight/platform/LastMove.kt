package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.butToResign
import kotlin.concurrent.Volatile
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull

/** How long the table is seen as it was before a move that is played again, as in the page's `lastmove.js`, and at most while it waits on a player after that, as to respond. */
private val WAITING = 1.seconds

/** The most that is played again of a toy that was handled up to its last move, and how long it may lie still for that to be one move. */
private val HANDLED = 5.seconds
private val STILL = 1.seconds

/**
 * What each seat is told to show the last move again, as a match goes on. One that is only [passing][Match.isPassing] is part of what came of the one
 * before it, as is time that runs out or a try that is refused.
 */
internal class LastMoves(match: Match<*>) {
    // The version just before the last move, and who handles a toy by it
    private var began = match.version
    private var handling: Seat? = null

    /** The version just before the move that last changed something each seat sees, at once or by what came of it by itself, or where the match began. For nobody in a game that is not [replayed][Match.isReplayed]. */
    var from: Map<Seat?, Int> = if (match.isReplayed) (match.seats + null).associateWith { match.version } else emptyMap()
        private set

    /** How far into the match it has come, with each wait on a player cut short. */
    var at = Duration.ZERO
        private set

    // What each seat was shown since then, each time that changed, the newest last
    private var shown = from.mapValues { emptyList<Snapshot>() }

    /** What [seat] was shown [from] there on, however little of it a line brought or a screen showed. */
    fun lately(seat: Seat?): List<Snapshot> = shown[seat].orEmpty()

    /** Takes note of what each seat is shown [now]. */
    fun shows(now: (Seat?) -> Snapshot) {
        shown = shown.mapValues { (seat, all) ->
            val next = now(seat)
            val isNew = all.lastOrNull()?.run { view == next.view && handled == next.handled } != true

            (if (isNew) all + next else all).since(from.getValue(seat))
        }
    }

    /** Takes note of the [step] from [before] to [next], where each version was [shown] at that time. */
    fun took(step: Step, before: Match<*>, next: Match<*>, shown: List<ComparableTimeMark>) {
        if (from.isEmpty()) return

        val lasted = shown[next.version] - shown[before.version]
        // What a game lets be seen for longer is no wait, though it may name whose turn it still is
        at += minOf(lasted, if (step is Step.Made) WAITING else maxOf(before.pause, WAITING))

        if (step is Step.Made && !next.wasTried && !before.isPassing(step.seat, step.move)) {
            val handled = step.seat.takeIf { step.move.isOngoing }
            val goesOn = handled != null && handled == handling && lasted < STILL

            began = if (goesOn) maxOf(began, shown.indexOfLast { shown[next.version] - it >= HANDLED }) else before.version
            handling = handled
        }
        from = from.mapValues { (seat, since) -> if (since == began || before.seenBy(seat).view.piles == next.seenBy(seat).view.piles) since else began }
    }
}

internal fun Match<*>.seenBy(seat: Seat?): Snapshot = if (seat == null) watching else snapshot(seat)

/** Those from the version [from] on, with the last before it where that is not among them. */
private fun List<Snapshot>.since(from: Int): List<Snapshot> = drop(indexOfLast { it.version <= from }.coerceAtLeast(0))

/**
 * Plays the last move again on this device alone, with all that has come of it by itself: the views its table showed since just before it, as far back
 * and at the pace that the host [says][Snapshot.replaysFrom]. All else stays as it now is, such as whose turn it is and how long they have. Every seat played on
 * the device is shown it at once.
 *
 * It ends once it has come to what the table now shows, or as soon as a seat here is offered anything new, the game holds or it is over, so that nobody is kept from playing by it.
 * What a seat's screen was too slow to show is among [lately], on the device that runs the match.
 */
class LastMove(private val clock: TimeSource = TimeSource.Monotonic, private val lately: (Seat?) -> List<Snapshot> = { emptyList() }) {
    /** The [version] that is shown again, if any, how many [times] the table has gone to or from an earlier one at once, and how often it was [filledIn], for a move that can only then be seen again to be offered. */
    private data class Playing(val times: Int = 0, val version: Int? = null, val filledIn: Int = 0)

    private val playing = MutableStateFlow(Playing())

    private val lock = SynchronizedObject()

    // What each seat was shown since just before the last move, the newest last
    @Volatile
    private var kept = emptyMap<Seat?, List<Snapshot>>()

    /** What the table shows [seat] where [live] is what the host has it show. */
    fun over(seat: Seat?, live: Flow<Snapshot>): Flow<Snapshot> = combine(live.onEach { keep(seat, it) }, playing) { now, playing ->
        val shown = kept[seat].orEmpty()
        val again = playing.version?.let { version -> shown.lastOrNull { it.version <= version } ?: shown.firstOrNull() }

        // Only whether there is one, for a table where a toy is handled not to be drawn anew each time that the start of it moves on
        (if (again == null) now else now.asBefore(again)).copy(replaysFrom = null, replaysAt = Duration.ZERO, hasLastMove = now.replaysFrom?.let { shown.beforeLastMove != null }, replays = playing.times)
    }

    /** Plays what [seat] was shown, until it is over or [stopped][stop]. */
    suspend fun play(seat: Seat?) {
        for (each in kept.keys) fillIn(each, lately(each))

        val first = kept[seat]?.beforeLastMove ?: return
        val began = clock.markNow()
        var last = first
        var due = Duration.ZERO

        playing.update { it.copy(times = it.times + 1, version = first.version) }
        try {
            while (true) {
                val next = kept[seat]?.after(last) ?: return

                due += if (last === first) WAITING else next.replaysAt - last.replaysAt
                if (withTimeoutOrNull(due - began.elapsedNow()) { playing.first { it.version == null } } != null) return
                playing.update { if (it.version == null) it else it.copy(version = next.version) }
                last = next
            }
        } finally {
            end()
        }
    }

    /** Goes back to what the table now shows, with nothing seen or heard on its way there. */
    fun stop() = playing.update { if (it.version == null) it else it.copy(times = it.times + 1, version = null) }

    private fun end() = playing.update { it.copy(version = null) }

    /** Takes in what [seat] may have [missed] of what is to be shown again. */
    fun fillIn(seat: Seat?, missed: List<Snapshot>) {
        synchronized(lock) {
            val shown = kept[seat] ?: return
            // Anything newer is still to be shown, which may end what is being played
            kept += seat to (shown + missed.filter { it.version < shown.last().version }).distinctBy { it.version }.sortedBy { it.version }
        }
        playing.update { it.copy(filledIn = it.filledIn + 1) }
    }

    /** Takes note that the host has the table show [seat] what is [now], however soon a screen shows it. */
    internal fun keep(seat: Seat?, now: Snapshot): Unit = synchronized(lock) {
        val last = kept[seat]?.last()

        if (now.hold != null || last != null && (now.offeredSince > last.offeredSince && now.moves.butToResign.isNotEmpty() || now.outcome != null && last.outcome == null)) end()
        if (now.isAhead || last != null && now.version <= last.version) return@synchronized

        val all = kept + (seat to kept[seat].orEmpty() + now)
        // Whichever seat plays it, and what is being played goes on to whatever has come since
        val from = (all.values.map { it.last().run { replaysFrom ?: version } } + listOfNotNull(playing.value.version)).min()
        kept = all.mapValues { (_, shown) -> shown.since(from) }
    }

    /** From where to play it, unless nothing on the table has changed since. */
    private val List<Snapshot>.beforeLastMove: Snapshot? get() = last().replaysFrom?.let { from -> lastOrNull { it.version <= from } ?: first() }?.takeIf { first -> any { it.version > first.version && it.view.piles != first.view.piles } }

    /** What came next, unless the table and what is said of it have been the same since. */
    private fun List<Snapshot>.after(one: Snapshot): Snapshot? = filter { it.version > one.version }.takeIf { later -> later.any { it.view.piles != one.view.piles || it.view.notice != one.view.notice } }?.first()

    private fun Snapshot.asBefore(then: Snapshot) = copy(
        version = then.version, view = then.view.unpeeked.copy(ticks = view.ticks, confides = view.confides), handled = then.handled,
        moves = emptyList(), promptedSince = emptyList(), atOnce = emptyList(), unsure = null, premoves = emptyList(), isReplay = true,
    )
}
