package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.LONGEST_GAME_NAME
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.butToResign
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.IOException

// How often a guest asks for its seat back, and how long it waits each time for an answer
private val ASK_EVERY = 2.seconds
private val ANSWERED_WITHIN = 5.seconds

// How long a guest goes on trying to join after a first try that comes to nothing, as one can on a network just joined
private val JOINS_WITHIN = 6.seconds

// How much of a drawing is sent at once, which is well under the most that a host takes
private const val MOST_DRAWN = 500

// How long a move shows at once without an answer from the host, which is far longer than a slow line takes
private val UNANSWERED = 5.seconds

/**
 * How a guest stands with a host's table, with the [key] to get its seat back should its line drop. A guest that is
 * [returning] has lost its line and is asking for its seat back: [place] is then as it last was.
 */
data class Visit(
    val place: Place? = null,
    val key: String? = null,
    val parted: Parting? = null,
    val returning: Boolean = false,
) {
    val sign get() = place?.run { Sign(host, game) }
}

/**
 * A player on a device that is not the host's. It trusts the host with the game, not with its own screen: what it reads
 * out is cut to fit, and a table that names a seat nobody has is one it cannot read. The host may have given it a [pass] to a seat.
 */
class Guest(private val clock: TimeSource.WithComparableMarks = TimeSource.Monotonic, private val pass: String? = null) {
    private inner class Link(val match: Int, override val seat: Seat?, first: Snapshot) : SeatLink {
        private val latest = MutableStateFlow(first)
        private val shown = FirstShown(clock)
        private val own = MutableStateFlow(Own())
        private val made = MutableStateFlow(emptyList<Made>())
        // How this seat last put its hand, whatever the host has yet to hear of that
        private val put = MutableStateFlow<Handling?>(null)
        private var heldSince: TimeMark? = null
        override val lastMove = LastMove(clock)

        init {
            show(first)
        }

        // What this seat made shows at once, until what the host shows answers it. Only the latest is of use to a screen that falls behind
        override val snapshots: Flow<Snapshot> = channelFlow {
            combine(latest, made, put, ::Triple).collectLatest { (now, mine, put) ->
                val (shown, unanswered) = now.ahead(mine)

                send(shown.with(put))
                // Forgotten once answered, as on the page, or before long, as for a move lost on the way, which is not to keep its seat from playing on
                if (unanswered == mine) mine.firstOrNull()?.let { delay(UNANSWERED - it.at.elapsedNow()) }
                made.compareAndSet(mine, if (unanswered == mine) mine.drop(1) else unanswered)
            }
        }.conflate().distinctUntilChanged()

        override val onTable = lastMove.over(seat, snapshots)

        override fun play(move: Move, seen: Int) {
            val after = shown.shownFor(latest.value.timedFrom(move))

            // One that goes on holds nothing back, so more may be made before the host answers it
            made.update { before -> before.filter { it.move.isOngoing } + Made(move, seen, clock.markNow()) }
            outbox.trySend(FromGuest.Play(match, seen, move, after?.inWholeMilliseconds).written())
        }

        // Only where it is offered, which a host that knows no such move never does
        override fun use(feature: Feature) {
            val use = Move.Use(feature)

            if (use in latest.value.moves) outbox.trySend(FromGuest.Use(match, feature, shown.shownFor(latest.value.timedFrom(use))?.inWholeMilliseconds).written())
        }

        override fun handle(change: (Handling) -> Handling) {
            val now = latest.value
            val (shown) = now.ahead(made.value)

            put.value = change(shown.with(put.value).handled[seat] ?: return)
            now.with(put.value).handled[seat]?.let(::sendHandling)
        }

        private fun sendHandling(lies: Handling) = outbox.trySend(FromGuest.Handle(match, lies).written())

        /** With this seat's own hand as it was last [put]. */
        private fun Snapshot.with(put: Handling?) = if (put == null) this else copy(handled = handled.mapValues { (whose, lies) -> if (whose == seat) put.over(lies) else lies })

        // Seen here at once, however long the line is
        override val drawings: Flow<Map<Int, Drawing>> = combine(drawn, own, latest) { all, (sketch, mine), now ->
            val heard = all.filterKeys { it in now.view.sketches }
            if (sketch != null && sketch == now.view.draws && !now.view.isByAll(sketch) && mine.size > (heard[sketch]?.size ?: 0)) heard + (sketch to mine) else heard
        }

        override val confidences = combine(confided, latest) { all, now -> all.takeIf { now.view.confides.isNotEmpty() } }.distinctUntilChanged()

        override fun confide(text: String, to: Set<Seat>) {
            outbox.trySend(FromGuest.Confide(match, text, to).written())
        }

        override val nudges = nudged

        override fun nudge() {
            outbox.trySend(FromGuest.Nudge(match).written())
        }

        override fun draw(sketch: Int, more: List<Int>) {
            own.update { last ->
                val mine = if (last.sketch == sketch) last else Own(sketch)
                mine.copy(drawing = maxOf(mine.drawing, heard(sketch).by(checkNotNull(seat).index), compareBy { it.size }) + more)
            }
            sendDrawing()
        }

        /** Sends what the host lacks of it, once it has what was sent before: a slow line is sent less often, and no more at once than it takes. */
        fun sendDrawing() {
            val (sketch, mine, sent) = own.value
            val from = heard(sketch ?: return).sizeBy(checkNotNull(seat).index)

            if (sketch == latest.value.view.draws && from in sent until mine.size) {
                val more = mine.done.subList(from, minOf(from + MOST_DRAWN, mine.size))

                own.update { it.copy(sent = from + more.size) }
                outbox.trySend(FromGuest.Draw(match, sketch, from, more).written())
            }
        }

        private fun heard(sketch: Int) = drawn.value[sketch] ?: Drawing()

        fun show(snapshot: Snapshot) {
            holdTime(isHeld = snapshot.hold != null)
            shown.shows(snapshot.version)
            // The host took nothing for a sheet after it was no longer this seat's to draw on, which it may be again
            if (snapshot.view.draws != latest.value.view.draws) own.update { it.copy(sent = 0) }
            latest.value = snapshot
            // All that the line brings, where a screen shows only the last of what it brings at once
            lastMove.keep(seat, snapshot)
            sendDrawing()
            // What it put of a card is forgotten with that, whose number may be the next one's
            put.update { mine -> snapshot.handled[seat]?.let { mine?.over(it) } }
            // As where the host heard of it only once a card had come or gone
            put.value?.takeIf { it != snapshot.handled[seat] }?.let(::sendHandling)
        }

        /** Time stands still while the game holds, as it does for the host, so a version shown before then is as if shown that much later. */
        private fun holdTime(isHeld: Boolean) {
            val since = heldSince

            if (isHeld) {
                heldSince = since ?: clock.markNow()
            } else if (since != null) {
                shown.stoodStillFor(since.elapsedNow())
                heldSince = null
            }
        }

        /** Times from now on whatever has come up. */
        fun timeAfresh() {
            shown.afresh()
        }

        /** Has what is shown next timed afresh, on a new line, and what was drawn sent again. */
        fun comeBack() {
            shown.clear()
            heldSince = null
            own.update { it.copy(sent = 0) }
            made.value = emptyList()
        }

        /** How long it is until [moment] here. */
        fun until(moment: Moment): Duration = shown.shownFor(moment.since)?.let { moment.after.milliseconds - it } ?: Duration.ZERO
    }

    /** A [move] made against the version numbered [seen], [at] that moment. */
    private class Made(val move: Move, val seen: Int, val at: TimeMark)

    /** What its seat's screen shows once it has [made] those, and which of them the host has yet to answer. */
    private fun Snapshot.ahead(made: List<Made>): Pair<Snapshot, List<Made>> {
        var shown = this
        val unanswered = made.filter { mine -> shown.ahead(mine.move, mine.seen)?.also { shown = it } != null }

        return shown to unanswered
    }

    /** What this guest has drawn on a sketch, and how much of it the host has been sent. */
    private data class Own(val sketch: Int? = null, val drawing: Drawing = Drawing(), val sent: Int = 0)

    // What the host says is drawn in the match it has dealt
    private val drawn = MutableStateFlow(emptyMap<Int, Drawing>())

    // And what it says this seat has heard in private there, kept while it hears no more, for that not to be news once it does
    private val confided = MutableStateFlow<List<Confidence>?>(null)

    // And whom it says are nudged there
    private val nudged = MutableStateFlow(emptyMap<Seat, Seat?>())

    // A move is made from a screen, which cannot wait on the line, so it is queued for the one coroutine that sends
    private val outbox = Channel<String>(Channel.UNLIMITED)
    private val standing = MutableStateFlow(Visit())
    private val said = MutableStateFlow<List<Remark>?>(null)
    private var link: Link? = null

    // The invite to where the table last moved
    private val moved = MutableStateFlow<String?>(null)

    // Examples the host is yet to send, by the number each was asked for under
    private val asked = MutableStateFlow(0)
    private val examples = MutableStateFlow(emptyMap<Int, CompletableDeferred<FromHost.ExampleFor>>())

    // The last example that came, with what it was of
    private val kept = MutableStateFlow<Pair<Any, Example?>?>(null)

    val chat = Chat(said) { outbox.trySend(FromGuest.Say(it).written()) }

    val visit: StateFlow<Visit> = standing.asStateFlow()

    /** Whether this guest is still to be given a seat, or given it back. */
    private val isWaiting get() = standing.value.run { parted == null && (place == null || returning) }

    /**
     * Asks over [line] for a seat, or with [key] for the seat it had, then follows the table until the host says goodbye or
     * the line goes down. Call this or [stay], once.
     */
    suspend fun join(line: Connection, name: String, key: String? = null) = untilParted(key) { follow(line, name, key) }

    /**
     * As [join], except that once seated, a guest whose line goes down asks for its seat back, for as long as [patience],
     * each time over a new line from [reach], which fails as [Route.visit] does if there is none to be had. [follows] is given
     * the invite to a table that has moved, and answers whether [reach] leads elsewhere from then on.
     */
    suspend fun stay(name: String, key: String?, patience: Duration, follows: (invite: String) -> Boolean = { false }, reach: suspend (suspend (Connection) -> Unit) -> Unit) = untilParted(key) {
        suspend fun visit(before: Job? = null) {
            // Where the table has moved, the next line is had before this one is let go
            suspend fun followOn(line: Connection) = coroutineScope {
                val following = launch { follow(line, name, standing.value.key ?: key) }
                val moving = launch {
                    moved.filterNotNull().first(follows)
                    visit(before = following)

                    while (following.isActive) {
                        delay(ASK_EVERY)
                        visit(before = following)
                    }
                }

                following.join()
                if (!following.isCancelled) moving.cancel()
            }

            try {
                reach { line ->
                    before?.cancelAndJoin()
                    followOn(line)
                }
            } catch (old: OldInviteException) {
                parted(Parting.OLD_INVITE)
            } catch (unreachable: IOException) {
                // As good as a line that went down at once
            }
        }

        suspend fun askAgain(within: Duration) = unlessStillWaitingAfter(within) {
            while (isWaiting) {
                delay(ASK_EVERY)
                unlessStillWaitingAfter(ANSWERED_WITHIN) { visit() }
            }
        }

        visit()
        askAgain(minOf(patience, JOINS_WITHIN))

        while (standing.value.parted == null && !isWaiting) {
            standing.update { it.copy(returning = true) }
            askAgain(patience)
        }
    }

    /** Runs [attempt] to its end, unless [wait] goes by without this guest getting a seat. */
    private suspend fun unlessStillWaitingAfter(wait: Duration, attempt: suspend () -> Unit) = coroutineScope {
        val attempting = launch { attempt() }
        val waiting = launch {
            delay(wait)
            if (isWaiting) attempting.cancel()
        }

        attempting.join()
        waiting.cancel()
    }

    /** The host's example of its table as it now is, or null where there is none, or its app has none to give. Asked for once for what it is of, as the page does. */
    suspend fun example(): Example? {
        val place = standing.value.place ?: return null
        val guide = place.guide?.takeIf { it.hasExample } ?: return null

        val of = Triple(place.game, place.players.size, guide.rules)
        kept.value?.let { (was, example) -> if (was == of) return example }

        val number = asked.updateAndGet { it + 1 }
        val answer = CompletableDeferred<FromHost.ExampleFor>().also { examples.update { all -> all + (number to it) } }

        return try {
            outbox.trySend(FromGuest.AskExample(number).written())
            answer.await().read().also { kept.value = of to it }
        } finally {
            examples.update { it - number }
        }
    }

    /** The example in it, if any, made fit for a screen off the main thread, as it may be long. */
    private suspend fun FromHost.ExampleFor.read(): Example? = withContext(Dispatchers.Default) { (example ?: packed?.let(::unpackedExample))?.shown() }

    /** Votes for [game] to be played next, or no longer does. */
    fun vote(game: String, isFor: Boolean) {
        outbox.trySend(FromGuest.Vote(game, isFor).written())
    }

    /** Asks to be what they [pick] in this [game], if it is still on the table. */
    fun pick(game: String, pick: Pick) {
        outbox.trySend(FromGuest.Picks(game, pick).written())
    }

    private suspend fun untilParted(key: String?, visit: suspend () -> Unit) {
        try {
            visit()
        } finally {
            // However the line went down, even by failing, the screen following this visit has to hear that it is over
            if (standing.value.parted == null) {
                parted(if ((key ?: standing.value.key) == null) Parting.UNREACHABLE else Parting.LOST)
            }
        }
    }

    private suspend fun follow(line: Connection, name: String, key: String?) = coroutineScope {
        link?.comeBack()
        // Moves meant for a line that went down are sent ahead of asking for a seat, and so come to nothing: the table may
        // have moved on since
        launch { for (message in outbox) line.send(message) }
        // No pass once it has a key, or two devices with one pass would take the seat from each other for good
        outbox.trySend(FromGuest.Join(PROTOCOL, TABLE_WIRE, name, key, pass.takeIf { standing.value.key == null }).written())

        // Each is timed as it comes, however long it then waits behind one held back for its turn
        val pacing = Pacing(clock)
        val incoming = line.incoming.map { text ->
            val came = clock.markNow()
            val message = readFromHost(text)
            Came(text, message, came, pacing.came(isRace = message is FromHost.Showing && message.promptedSince.isNotEmpty()))
        }.buffer(Channel.UNLIMITED)
        incoming.takeWhile { came -> came.message?.let { heard(it, came, pacing) } ?: passedOver(came.text) }.collect()
        coroutineContext.cancelChildren()
    }

    /**
     * As [heard], for what cannot be read: a later host may say things this app has yet to learn, but a game it cannot show
     * is no use to its player.
     */
    private fun passedOver(text: String): Boolean = standing.value.place == null || !isShowing(text) || parted(Parting.OTHER_VERSION)

    /** Answers whether there is any more to listen for. */
    private suspend fun CoroutineScope.heard(message: FromHost, came: Came, pacing: Pacing): Boolean {
        when (message) {
            is FromHost.Seated -> {
                val watching = message.watching
                val seat = message.seat.takeIf { watching == null }
                val host = message.host ?: message.players.firstOrNull()
                if (host == null || (message.away + listOfNotNull(seat) + message.ballot.orEmpty().flatMap { it.votes }).any { it.index !in message.players.indices } || watching != null && watching !in message.watchers.indices) {
                    return parted(Parting.OTHER_VERSION)
                }

                // What a game last showed fits only the same seat at a table of as many, and another key is to a table
                // that has begun afresh
                val before = standing.value
                val players = message.players.map { it.shown() }
                val same = before.key == message.key && before.place?.players?.size == players.size
                link = link?.takeIf { same && it.match == message.match && it.seat == seat }
                if (link == null) {
                    drawn.value = emptyMap()
                    confided.value = null
                    nudged.value = emptyMap()
                }
                // An older host numbers the games at its own table alone, and a key is to one seat at one table
                val match = message.match?.let { "${message.key} $it" }
                val place = Place(
                    message.game.ifEmpty { null }?.shown(LONGEST_GAME_NAME), players, seat, listOfNotNull(link), message.away, message.guide.shown(), message.standings.shown(), match, message.look, message.ballot?.shown(), message.goal,
                    message.watchers.map { it.shown() }, message.free, watching, out = message.out.map { it.shown() }.toSet(),
                    teams = message.teams?.run { copy(names = names.map { it.shown() }) }, picks = message.picks, host = host.shown(),
                    rules = message.rules?.entries?.take(MOST_ENTRIES)?.associate { (key, choice) -> key.shown(LONGEST_LABEL) to choice.shown(LONGEST_LABEL) },
                )
                standing.value = Visit(place, message.key)
                message.moved?.let { moved.value = it }
            }

            is FromHost.Showing -> standing.value.place?.let { place ->
                val showing = link?.takeIf { it.match == message.match }

                if ((message.toAct + message.places.orEmpty().flatten()).any { it.index !in place.players.indices }) {
                    return parted(Parting.OTHER_VERSION)
                } else if (showing != null) {
                    pacing.hold(message.made, came.at, canAct = message.moves.butToResign.isNotEmpty(), came.racesBefore)
                    showing.show(message.snapshot(clock))
                } else {
                    link = Link(message.match, place.seat, message.snapshot(clock))
                    standing.update { it.copy(place = place.copy(links = listOfNotNull(link))) }
                }
                if (message.isFirst) link?.timeAfresh()
            }

            is FromHost.Missed -> link?.takeIf { it.match == message.match }?.run { lastMove.fillIn(seat, unpackedShowings(message.packed).map { it.snapshot(clock) }) }

            is FromHost.Said -> said.value = message.remarks.shown()

            is FromHost.Confided -> confided.value = message.confidences.shown()

            is FromHost.Nudges -> nudged.value = message.by

            is FromHost.Drawn -> {
                // As the host has it from there on, which was cut short if it lacks any that was told before
                drawn.update { it + (message.sketch to Drawing(it[message.sketch]?.done.orEmpty().take(maxOf(message.from, 0))) + message.more) }
                link?.sendDrawing()
            }

            is FromHost.Parted -> return parted(message.why)

            is FromHost.ExampleFor -> examples.value[message.asked]?.complete(message)

            // Which no app asks for
            is FromHost.OverviewOf -> Unit

            is FromHost.Call -> {
                val wait = link?.takeIf { it.match == message.match }?.until(message.upTo) ?: Duration.ZERO

                launch {
                    delay(wait.coerceAtMost(LONGEST_CLOSE))
                    outbox.trySend(FromGuest.Heard(message.call).written())
                }
            }
        }

        return true
    }

    /** Answers that there is nothing more to listen for. */
    private fun parted(why: Parting): Boolean {
        standing.update { it.copy(parted = why, returning = false) }

        return false
    }
}

/** What the line brought, read if it could be, when it came, and how many races came before it. */
private class Came(val text: String, val message: FromHost?, val at: TimeMark, val racesBefore: Int)
