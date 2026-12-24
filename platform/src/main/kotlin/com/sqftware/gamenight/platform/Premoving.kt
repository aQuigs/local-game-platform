package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.pieces
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val PREMOVES = "premoves"

/** Whether this device's player sets moves aside for their next turn, kept in [store]. Not until they say so. */
class SavedPremoves(private val store: KeyValueStore) {
    var current: Boolean
        get() = store[PREMOVES].toBoolean()
        set(chosen) {
            store[PREMOVES] = chosen.toString()
        }
}

/**
 * A seat's [link] on which its player sets a premove aside for their next turn, as [Snapshot.queued] then says. Nobody else is told: each
 * of its moves is made as any move is once the seat is offered one that covers it and races for nothing, but only when its player has
 * [seenFirst] that it is, for longer than a table keeps a new move from a tap. It is dropped once its next move could not be made, which only
 * the host says: what the link shows [ahead][Snapshot.isAhead] of it, as of a move of the premove itself, neither makes the next nor drops it.
 */
class Premoving(private val link: SeatLink, scope: CoroutineScope, private val seenFirst: Duration = 500.milliseconds) : SeatLink by link {
    /**
     * A premove with the pieces it named when it was set aside, since a place names a piece only while its pile stays the same. Once so
     * many of its moves are [made], the [next] waits for what comes of the last, which was made of what the seat was [offered].
     */
    private class Aside(val premove: Premove, val pieces: List<Piece?>, val made: Int = 0, val offered: List<Move> = emptyList()) {
        val next: Move get() = premove.moves[made]

        /** With [next] made of what [snapshot] offers, or null with nothing left to make. */
        fun after(snapshot: Snapshot): Aside? = Aside(premove, pieces, made + 1, snapshot.moves).takeIf { it.made < premove.moves.size }
    }

    private val newest = link.snapshots.stateIn(scope, SharingStarted.Eagerly, null)
    private val aside = MutableStateFlow<Aside?>(null)

    override val snapshots: Flow<Snapshot> = newest.filterNotNull().withAside()
    override val onTable: Flow<Snapshot> = link.onTable.withAside()

    init {
        scope.launch {
            // Each thing the host says, once: what is shown ahead of it is this phone's guess, which may go back to what was there
            newest.filterNotNull().filterNot { it.isAhead || it.hold != null }.map { it.copy(handled = emptyMap()) }.distinctUntilChanged().collectLatest { snapshot ->
                val set = aside.value ?: return@collectLatest
                val isOffered = snapshot.raced.isEmpty() && snapshot.offers(set.next)
                val mayYetBe = when {
                    // Whatever else has changed, its last move has yet to change what its seat can do
                    set.made > 0 -> snapshot.moves == set.offered
                    // A turn may come before what its seat can do on it
                    else -> snapshot.lists(set.premove) || snapshot.moves.isEmpty() && seat in snapshot.toAct
                }

                if (set.made == 0 && snapshot.named(set.next) != set.pieces || !isOffered && !mayYetBe) {
                    aside.compareAndSet(set, null)
                } else if (isOffered) {
                    delay(seenFirst)
                    if (aside.compareAndSet(set, set.after(snapshot))) link.play(set.next, snapshot.version)
                }
            }
        }
    }

    override fun premove(premove: Premove?) {
        val snapshot = newest.value

        if (premove == null || premove == aside.value?.premove) aside.value = null else if (snapshot?.lists(premove) == true) aside.value = Aside(premove, snapshot.named(premove.first))
    }

    override fun play(move: Move, seen: Int) {
        val set = aside.value

        // Its player has chosen otherwise on the turn it was for, or with it under way. What they do while they wait for that turn leaves it be
        if (set != null && (set.made > 0 || newest.value?.offers(set.next) == true)) aside.compareAndSet(set, null)
        link.play(move, seen)
    }

    private fun Flow<Snapshot>.withAside() = combine(aside) { snapshot, set -> snapshot.copy(queued = set?.premove) }

    private fun Snapshot.lists(premove: Premove) = premoves.any { it.covers(premove) }

    private fun Snapshot.offers(move: Move) = moves.any { it.covers(move) }

    private fun Snapshot.named(move: Move) = move.pieces.map { view[it] }
}
