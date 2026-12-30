package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** One seat's line to a game in progress, the same whether the match runs on this device or on a host across the room. */
interface SeatLink {
    /** Null for one that watches, from the side of the first. */
    val seat: Seat?

    /** The snapshot now showing, then the latest each time it changes. */
    val snapshots: Flow<Snapshot>

    /** What the table shows on the device whose screen this seat plays on: [snapshots], but for while it plays the [lastMove] again. */
    val onTable: Flow<Snapshot> get() = snapshots

    val lastMove: LastMove? get() = null

    /** Asks to make [move] against the snapshot numbered [seen]. A move that is refused changes nothing. */
    fun play(move: Move, seen: Int)

    /** Makes the move that using [feature] of the table makes now, where the game offers this seat one, as Mao does. */
    fun use(feature: Feature) = Unit

    /** Sets [premove] aside for this seat's next turn, or with null takes back the one that was. Only a line that is [Premoving] keeps any. */
    fun premove(premove: Premove?) = Unit

    /** Has the hand that this seat handles, if it does now, lie as [change] makes of how it lies, for everyone to see. */
    fun handle(change: (Handling) -> Handling) = Unit

    /** What is drawn on each sketch that this seat sees, by its number, as it is drawn: what it draws itself at once, but on one that everyone draws on at once only as the host has it. */
    val drawings: Flow<Map<Int, Drawing>> get() = flowOf(emptyMap())

    /** Every state of the game so far, with what each seat has hidden. Null but on the device that runs it. */
    val log: Sequence<String>? get() = null

    /** Does [more] of the drawing on [sketch], which is refused unless it is this seat's to draw on. */
    fun draw(sketch: Int, more: List<Int>) = Unit

    /** What this seat and those it now confides in have said to each other in this match, or null while it confides in nobody or the host has yet to tell. */
    val confidences: Flow<List<Confidence>?> get() = flowOf(null)

    /** Says [text] [to] those this seat confides in, as its player saw who they are, and to nobody at all once those are no longer the ones. */
    fun confide(text: String, to: Set<Seat>) = Unit

    /** Each seat whose device hears a nudge, with who nudged it since the game waits on it, or null where anyone may. One nudged before that is left out for a while. None where the host knows of no nudges. */
    val nudges: Flow<Map<Seat, Seat?>> get() = flowOf(emptyMap())

    /** Nudges every seat that the game waits on and [nudges] leaves free, unless it waits on this one too. */
    fun nudge() = Unit
}

/** Who nudges this seat, each time someone does from now on, which is not whoever had when its device is first told. */
val SeatLink.nudgedBy: Flow<Seat> get() = nudges.filter { seat in it }.map { it[seat] }.distinctUntilChanged().drop(1).filterNotNull()
