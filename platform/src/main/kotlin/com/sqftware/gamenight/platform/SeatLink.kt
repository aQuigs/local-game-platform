package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import kotlinx.coroutines.flow.Flow

/** One seat's line to a game in progress, the same whether the match runs on this device or on a host across the room. */
interface SeatLink {
    val seat: Seat

    /** The snapshot now showing, then the latest each time it changes. */
    val snapshots: Flow<Snapshot>

    /** Asks to make [move] against the snapshot numbered [seen]. A move that is refused changes nothing. */
    fun play(move: Move, seen: Int)
}
