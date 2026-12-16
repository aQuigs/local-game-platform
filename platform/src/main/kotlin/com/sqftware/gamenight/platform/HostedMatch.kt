package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Results
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Timer
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** The longest a race is held up for one line, and so the most of a line's delay that is made up for. */
internal val LONGEST_WAIT = 300.milliseconds

/**
 * [after] milliseconds from when version [since] of a match was shown, which on each device is a time of its own: a seat
 * that was shown it later has as long to answer it.
 */
@Serializable
internal data class Moment(val since: Int, val after: Long)

/**
 * A match run on this device. The moves of a race are played in the order they were made, which is not the order they get
 * here in, or whoever hosts would win: each is held until [hearOut] has heard from its rivals on anything they did up to that
 * [Moment]. A guest is taken at its word for when, since players are friends. Nothing happens by itself once it [isPutAway]. [onOver] is told once how the match ends, and what that leaves each seat with.
 *
 * One that was cut short goes on from its [changes], with all of any time that was running, and what was drawn up to the last of them.
 */
internal class HostedMatch(
    match: Match<*>,
    private val clock: TimeSource.WithComparableMarks = TimeSource.Monotonic,
    private val hearOut: suspend (rivals: Set<Seat>, upTo: Moment) -> Unit = { _, _ -> },
    private val pace: Pace = Pace.UNHURRIED,
    private val isPutAway: () -> Boolean = { false },
    private val onOver: (Outcome, Takings?) -> Unit = { _, _ -> },
    private val changes: GameLog = GameLog(match),
) {
    private class Held(val seat: Seat, val move: Move, val seen: Int, val made: ComparableTimeMark, val took: Duration)

    private val current = MutableStateFlow(match)
    // Apart from the match, which is sent whole each time it changes, as a drawing does many times a second
    private val drawn = MutableStateFlow(changes.drawn)
    private val lock = Any()

    // Both only under the lock: when each version was first shown, and the moves of a race yet to be played
    private val shown = clock.markNow().let { now -> MutableList(match.version + 1) { now } }
    private val held = mutableListOf<Held>()

    // Set before the match it is of is shown
    @Volatile
    private var results: Results? = null

    val links: List<SeatLink> = match.seats.map { seat ->
        object : SeatLink by link(seat, { it.snapshot(seat) }) {
            override val log = changes.lines

            override fun play(move: Move, seen: Int) = play(seat, move, seen, after = null)

            override fun use(feature: Feature) = use(seat, feature)

            override fun draw(sketch: Int, more: List<Int>) = draw(seat, sketch, drawn.value[sketch]?.size ?: 0, more)
        }
    }

    /** For anyone at the table without a seat, who makes no moves and is never shown the log. */
    val watching: SeatLink = link(seat = null, Match<*>::watching)

    private fun link(seat: Seat?, snapshot: (Match<*>) -> Snapshot) = object : SeatLink {
        override val seat = seat
        override val snapshots = current.map { match -> match.isRace to snapshot(match).copy(timer = match.timer?.takeIf { match.showsTimer(seat) }?.let { Timer(it, synchronized(lock) { shown[match.timerSince] } + it) }, results = results.takeIf { match.outcome != null }) }
            .distinctUntilChanged { (_, old), (isRace, new) -> isNoNews(old, new, isRace) }.map { it.second }

        override val drawings = current.map { snapshot(it).view.sketches }.distinctUntilChanged().combine(drawn) { seen, all -> all.filterKeys { it in seen } }.distinctUntilChanged()

        override fun play(move: Move, seen: Int) = Unit
    }

    /** Whether all that has changed is the version, as when a clock ticks. A move answers the older one as well, but in a race it is timed from the version that its seat was shown. */
    private fun isNoNews(old: Snapshot, new: Snapshot, isRace: Boolean) = (!isRace || new.promptedSince.isEmpty()) && old.copy(version = new.version) == new

    init {
        synchronized(lock) {
            match.watching
            runTimer()
            goOnward()
        }
    }

    /** As [SeatLink.play], for a move that another device says took [after] milliseconds. One it says nothing of is made as it gets here. */
    fun play(seat: Seat, move: Move, seen: Int, after: Long?) = synchronized(lock) {
        val match = current.value

        when {
            // As a second tap before the first is played would be
            !match.accepts(seat, move, seen) || held.any { it.seat == seat && (it.move == move || !match.standsAlone(seat, move)) } -> Unit
            match.isRace -> hold(seat, move, seen, after)
            else -> take(Step.Made(seat, move, seen))
        }
    }

    /** As [SeatLink.use], at the version now showing, which no move can have made stale. */
    fun use(seat: Seat, feature: Feature) = synchronized(lock) {
        val match = current.value
        val use = Move.Use(feature)

        if (use in match.snapshot(seat).moves) play(seat, use, match.version, after = null)
    }

    /** As [SeatLink.draw], after the first [from] of what is done, as [Drawing.with]. */
    fun draw(seat: Seat, sketch: Int, from: Int, more: List<Int>) = synchronized(lock) {
        if (current.value.snapshot(seat).view.draws == sketch) drawn.update { it + (sketch to (it[sketch] ?: Drawing()).with(from, more)) }
    }

    private fun hold(seat: Seat, move: Move, seen: Int, after: Long?) {
        val now = clock.markNow()
        val since = current.value.timedFrom(seat, move)
        val made = if (after == null) now else (shown[since] + after.milliseconds).coerceIn(maxOf(now - LONGEST_WAIT, shown[since]), now)
        val took = made - shown[since]

        val holding = Held(seat, move, seen, made, took).also { held += it }
        val rivals = current.value.able - held.map { it.seat }.toSet()
        val upTo = Moment(since, took.inWholeMilliseconds)

        // It belongs to no one line, and has nothing to do but wait for them
        CoroutineScope(Dispatchers.Unconfined).launch {
            hearOut(rivals, upTo)
            release(holding)
        }
    }

    /** Plays [heard], after whatever turned out to have been made before it. */
    private fun release(heard: Held) = synchronized(lock) {
        if (heard in held) {
            held.filter { it.made <= heard.made }.sortedBy { it.made }.forEach {
                held -= it
                take(Step.Made(it.seat, it.move, it.seen, it.took))
            }
        }
    }

    private fun take(step: Step) {
        val next = step.from(current.value) ?: return

        val now = clock.markNow()
        changes.add(step, next, after = now - shown.last(), drawn.value)
        shown += now
        // Whatever is wrong with the numbers of a game, it can end without them
        if (next.outcome != null) results = runCatching { next.results(changes.lasted) }.getOrNull()
        current.value = next
        // Before the next comes, for what it holds for anyone watching to be there whether or not they are yet, and once the seats need not wait on it
        next.watching
        // What has gone stale is not to keep its seat from moving
        held.removeAll { !next.accepts(it.seat, it.move, it.seen) }
        // Only the last move of all leads to an outcome, since nothing is legal after it
        next.outcome?.let { onOver(it, next.takings) }
        if (next.timerSince == next.version) runTimer()
        goOnward()
    }

    private fun runTimer() {
        val match = current.value
        val lasts = match.timer ?: return

        fun end(isLate: Boolean) {
            when {
                current.value.timerSince != match.timerSince -> Unit
                // What was made in time may be as long on its way, and then as long held
                current.value.isRace && !isLate -> goOnAfter(LONGEST_WAIT * 2) { end(isLate = true) }
                else -> take(Step.TimeUp)
            }
        }

        goOnAfter(lasts) { end(isLate = false) }
    }

    /** Nobody can move until what happens by itself has, so only the end of their time can come first. */
    private fun goOnward() {
        val match = current.value

        if (match.goesOnward) goOnAfter(match.pause) { if (current.value === match) take(Step.Onward) }
    }

    private fun goOnAfter(pause: Duration, next: () -> Unit) = pace.after(pause) { synchronized(lock) { if (!isPutAway()) next() } }
}
