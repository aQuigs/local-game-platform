package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.taking
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope

/** One end of a line with no network under it: what this end sends, the other receives, and it [keeps] what it sent. */
class TestLine internal constructor(private val outgoing: Channel<String>, private val arriving: Channel<String>, private val keeps: Boolean) : Connection {
    private val written = CopyOnWriteArrayList<String>()

    /** Everything this end has sent, exactly as it crossed. */
    val sent: List<String> get() = written

    override val incoming: Flow<String> = arriving.receiveAsFlow()

    override suspend fun send(message: String) {
        if (outgoing.trySend(message).isSuccess && keeps) {
            written += message
        }
    }

    override suspend fun close() {
        outgoing.close()
        arriving.close()
    }
}

/** The two ends of one line, which each keep what they send unless it would be too much, as over a whole night. */
fun connectedLines(keep: Boolean = true): Pair<TestLine, TestLine> {
    val oneWay = Channel<String>(Channel.UNLIMITED)
    val otherWay = Channel<String>(Channel.UNLIMITED)

    return TestLine(oneWay, otherWay, keep) to TestLine(otherWay, oneWay, keep)
}

/** This end of a [line] that takes [lag] each way, however much is on it at once. */
class FarLine(private val line: Connection, private val scope: CoroutineScope, private val lag: Duration) : Connection by line {
    override val incoming: Flow<String> = channelFlow {
        line.incoming.collect { message ->
            launch {
                delay(lag)
                send(message)
            }
        }
    }

    override suspend fun send(message: String) {
        scope.launch {
            delay(lag)
            line.send(message)
        }
    }
}

/** The host's end of a [line] to a device that never says it has heard. */
class NeverAnswers(line: Connection) : Connection by line {
    override val incoming: Flow<String> = line.incoming.filterNot { "heard" in it }
}

/**
 * A guest on a device of its own, with both ends of its line to the host for a test to cut or listen in on. [serving] is
 * the host looking after its line, and [visiting] the guest following the table.
 */
class TestGuest(val guest: Guest, val hostEnd: TestLine, val guestEnd: TestLine, val serving: Job, val visiting: Job) {
    suspend fun place() = guest.place()

    suspend fun link(fits: (SeatLink) -> Boolean = { true }) = guest.link(fits)

    suspend fun parted() = guest.parted()
}

suspend fun Guest.place(): Place = visit.first { it.place != null }.place!!

/** This guest's line to a game, once one is dealt that [fits]. */
suspend fun Guest.link(fits: (SeatLink) -> Boolean = { true }): SeatLink =
    visit.first { visit -> visit.place?.link?.let(fits) == true }.place!!.link!!

suspend fun Guest.parted(): Parting = visit.first { it.parted != null }.parted!!

/**
 * Connects a guest to [room] and has it ask for a seat. Both ends run in this scope, until it ends or the line is cut,
 * and each end is closed when the code it was handed to returns, as an adapter closes it. The host reaches its end
 * [through] whatever a test puts in the way.
 */
fun CoroutineScope.join(
    room: Room,
    name: String,
    key: String? = null,
    through: (Connection) -> Connection = { it },
    clock: TimeSource.WithComparableMarks = TimeSource.Monotonic,
    pass: String? = null,
): TestGuest {
    val (hostEnd, guestEnd) = connectedLines()
    val guest = Guest(clock, pass)

    val serving = launch {
        try {
            room.serve(through(hostEnd))
        } finally {
            hostEnd.close()
        }
    }
    val visiting = launch {
        try {
            guest.join(guestEnd, name, key)
        } finally {
            guestEnd.close()
        }
    }

    return TestGuest(guest, hostEnd, guestEnd, serving, visiting)
}

/** What happens by itself in a game happens as a test's time goes by. */
val TestScope.paced get() = Pace { pause, next -> backgroundScope.launch { delay(pause); next() } }

/** The host's own line to a game, once one is dealt that [fits]. */
suspend fun Room.hostLink(fits: (SeatLink) -> Boolean = { true }): SeatLink =
    place.first { it.link?.let(fits) == true }.link!!

/** In [Countdown], takes so many. */
fun SeatLink.take(count: Int, seen: Int) = play(taking(count), seen)

/** A guest asking for a seat at [table], and its visit, which runs in this scope. */
fun CoroutineScope.visit(route: Route, table: OpenTable, name: String): Pair<Guest, Job> {
    val guest = Guest(pass = table.pass)

    return guest to launch { route.visit(table) { line -> guest.join(line, name) } }
}
