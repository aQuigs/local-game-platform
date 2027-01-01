package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.Hold
import com.sqftware.gamenight.table.MOVE_TAKES
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Results
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Takings
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.held
import com.sqftware.gamenight.table.isTicking
import com.sqftware.gamenight.table.numbered
import com.sqftware.gamenight.table.seenBefore
import com.sqftware.gamenight.table.standIn
import kotlin.concurrent.Volatile
import kotlin.time.AbstractLongTimeSource
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit
import kotlin.time.TimeSource
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** The longest a race is held up for one line, and so the most of a line's delay that is made up for. */
internal val LONGEST_WAIT = 300.milliseconds

/**
 * The longest that time which is up stays open for what a line has yet to bring, where nobody races: enough for one that takes over a second each way, and
 * soon enough to go on where one never answers. Every line that does is waited for only until it has.
 */
internal val LONGEST_CLOSE = 3.seconds

/** How long a match that held goes on holding once it need not, for everyone to look back at it. */
internal val COUNTDOWN = 3.seconds

/** How long a seat that is gone takes over its move where others may yet answer the last one, as to call a lie or slap a card. */
private val ANSWERED_IN = 3.seconds

/** How long a seat that was nudged is not nudged again, by anyone. */
internal val BETWEEN_NUDGES = 20.seconds

/** More than any hand has, for no card to go by the number of one in an earlier hand that its player last put. */
private const val MOST_IN_HAND = 1_000

/**
 * [after] milliseconds from when version [since] of a match was shown, which on each device is a time of its own: a seat
 * that was shown it later has as long to answer it.
 */
@Serializable
internal data class Moment(val since: Int, val after: Long)

/**
 * A match run on this device. The moves of a race are played in the order they were made, which is not the order they get
 * here in, or whoever hosts would win: each is held until [hearOut] has heard from its rivals on anything they did up to that
 * [Moment], or no longer than it is told to wait. A guest is taken at its word for when, since players are friends. Nothing happens by itself once it [isPutAway]. [onOver] is told once how the match ends, and what that leaves each seat with.
 *
 * Time that is up here is a deadline only once every seat on it has been heard out to its own end of that time, as it was shown it,
 * so that a guest has as long as the host: a move made in time on another device still counts, and one made here after it does not.
 *
 * One that was cut short goes on from its [changes], with all of any time that was running, and what was drawn up to the last of them.
 * A move raced for there counts the time it was offered before, up to the last of them.
 *
 * Where it [isRealTime][Match.isRealTime], it holds while a seat it waits on is [away], with its time standing still, unless the host
 * [goes on without them][goOnWithout], and goes on a [COUNTDOWN] after. From then on it makes their moves wherever it would wait for them alone
 * ([standIn]). Only the seats that are [nudgeable] can be nudged.
 */
internal class HostedMatch(
    match: Match<*>,
    private val clock: TimeSource.WithComparableMarks = TimeSource.Monotonic,
    private val hearOut: suspend (upTo: Map<Seat, Moment>, atMost: Duration) -> Unit = { _, _ -> },
    private val pace: Pace = Pace.UNHURRIED,
    private val isPutAway: () -> Boolean = { false },
    private val onOver: (Outcome, Takings?) -> Unit = { _, _ -> },
    private val changes: GameLog = GameLog(match),
    private val away: () -> Set<Seat> = { emptySet() },
    private val nudgeable: () -> Set<Seat> = { emptySet() },
) {
    private class Held(val seat: Seat, val move: Move, val seen: Int, val made: ComparableTimeMark, val took: Duration)

    /** Time that ran out here at [end], from version [since], while [seats] are heard out to their own end of it, and the moves made [late] meanwhile. Where it [isPause], it is over with the next version. */
    private class Overdue(val since: Int, val end: ComparableTimeMark, val seats: Set<Seat>, val isPause: Boolean = false) {
        val late = mutableListOf<Triple<Seat, Move, Int>>()

        fun keep(seat: Seat, move: Move, seen: Int) {
            late += Triple(seat, move, seen)
        }
    }

    // The match, what it holds for, how it went and how the hands in it lie, as one, so that none is shown without the others. Of those hands, only a hand's own player
    // sees at once what the rest are shown a little later
    private data class State(
        val match: Match<*>, val hold: Hold? = null, val results: Results? = null, val handled: Map<Seat, Handling> = emptyMap(), val told: Map<Seat, Handling> = handled, val replaysFrom: Map<Seat?, Int>, val replaysAt: Duration = Duration.ZERO,
    ) {
        /** What [seat] is shown, but for any time that runs. */
        fun seenBy(seat: Seat?) = match.seenBy(seat).copy(results = results, handled = told + handled.filterKeys { it == seat }, replaysFrom = replaysFrom[seat], replaysAt = replaysAt)
    }

    // Only under the lock
    private val lastMoves = LastMoves(match)
    private val state = MutableStateFlow(State(match, replaysFrom = lastMoves.from))
    private val playing get() = state.value.match
    private val holding get() = state.value.hold
    // Apart from the match, which is sent whole each time it changes, as a drawing does many times a second
    private val drawn = MutableStateFlow(changes.drawn)
    // By all who hear it. In no journal and no log, for nobody else ever to read it
    private val confided = MutableStateFlow(emptyMap<Set<Seat>, List<Confidence>>())
    // Who nudged each seat that was lately, or null once the game has stopped waiting on it since
    private val nudged = MutableStateFlow(emptyMap<Seat, Seat?>())
    // Those a nudge reaches now. One whose line drops is still not to be nudged again too soon once it is back
    private val reached = MutableStateFlow(nudgeable())
    private val lock = SynchronizedObject()
    private val time = MatchTime(clock)
    // How long each version had lasted when the match was cut short, which a race counts
    private val lastedBefore = changes.lasted

    // All only under the lock: when each version was first shown here, when each that came by itself or that nobody could act on was made,
    // the moves of a race yet to be played, the seats it goes on without while they are away, whether it is about to make a move for one, and how
    // often it has held or gone on, which leaves undone all that was to happen before
    private val shown = time.markNow().let { now -> MutableList(match.version + 1) { now } }
    private val made = MutableList<ComparableTimeMark?>(match.version + 1) { null }
    private val held = mutableListOf<Held>()
    private var excused = emptySet<Seat>()
    private var isStandingIn = false
    private var holds = 0
    private var overdue: Overdue? = null
    // When everyone was last told how hands lie, and whether they are to be told again
    private var toldAt: ComparableTimeMark? = null
    private var isToTell = false
    // The last version each seat was sent, which is the last its own clock can be asked about, where nothing it sees changed since
    private val sent = MutableStateFlow(emptyMap<Seat, Int>())
    // When each seat that came back did last, before which its line showed it nothing. Only under the lock
    private val cameBack = mutableMapOf<Seat, ComparableTimeMark>()
    // Who started the time that runs, by a move that left them the same moves, so needing nothing from here to make the next
    private var starter: Seat? = null

    // One for every seat played on this device, which see it together
    private val lastMove = LastMove(clock, ::lately)

    val links: List<SeatLink> = match.seats.map { seat ->
        object : SeatLink by link(seat) {
            override fun play(move: Move, seen: Int) = play(seat, move, seen, after = null)

            override fun use(feature: Feature) = use(seat, feature)

            override fun handle(change: (Handling) -> Handling) = synchronized(lock) { state.value.handled[seat]?.let { handle(seat, change(it)) } ?: Unit }

            override fun draw(sketch: Int, more: List<Int>) = draw(seat, sketch, drawn.value[sketch]?.sizeBy(seat.index) ?: 0, more)

            override fun confide(text: String, to: Set<Seat>) = confide(seat, text, to)

            override fun nudge() = nudge(seat)
        }
    }

    /** For anyone at the table without a seat, who makes no moves. */
    val watching: SeatLink = link(seat = null)

    private fun link(seat: Seat?) = object : SeatLink {
        private val views = state.map { it.match }.distinctUntilChanged().map { it.seenBy(seat).view }

        override val seat = seat
        override val log = changes.lines
        override val snapshots = state.map { now ->
            val (match, hold) = now
            val seen = now.seenBy(seat).copy(timer = match.timer?.takeIf { match.showsTimer(seat) }?.let { Timer(it, synchronized(lock) { endOf(match, seat) }) })

            match.isRace to seen.held(hold)
        }.distinctUntilChanged { (_, old), (isRace, new) -> isNoNews(old, new, isRace) }.map { it.second }.onEach { if (seat != null) sent.update { all -> all + (seat to it.version) } }

        override val lastMove = this@HostedMatch.lastMove
        override val onTable = lastMove.over(seat, snapshots)

        override val drawings = views.map { it.sketches }.distinctUntilChanged().combine(drawn) { seen, all -> all.filterKeys { it in seen } }.distinctUntilChanged()

        override val confidences = views.map { it.confides }.distinctUntilChanged().combine(confided) { others, all -> if (others.isEmpty()) null else all[others + listOfNotNull(seat)].orEmpty() }.distinctUntilChanged()

        override val nudges = reached.combine(nudged) { seats, by -> seats.filter { it !in by || by[it] != null }.associateWith(by::get) }.distinctUntilChanged()

        override fun play(move: Move, seen: Int) = Unit
    }

    /** As [LastMoves.lately]. */
    fun lately(seat: Seat?): List<Snapshot> = synchronized(lock) { lastMoves.lately(seat) }

    /**
     * Where [seen] came by itself, or nobody can act on it, as while the match goes on by itself, when it was made, for a guest to show it at
     * the pace it was. Never in a race, since a seat would be slower to it than its line makes it.
     */
    fun madeAt(seen: Snapshot): ComparableTimeMark? = if (seen.hold == null) synchronized(lock) { made.getOrNull(seen.version) } else null

    /** Whether all that has changed is the version, as when a clock ticks. A move answers the older one as well, but in a race it is timed from the version that its seat was shown. */
    private fun isNoNews(old: Snapshot, new: Snapshot, isRace: Boolean) = (!isRace || new.promptedSince.isEmpty()) && old.copy(version = new.version, replaysAt = new.replaysAt) == new

    init {
        synchronized(lock) {
            match.watching
            reconsider()
            lastMoves.shows(state.value::seenBy)
            runTimer()
            goOnward()
        }
    }

    /** Holds, or goes on, as the seats [away] now call for, with those that are now [nudgeable]. */
    fun awayChanged() = synchronized(lock) {
        reached.value = nudgeable()
        reconsider()
    }

    /** Times [seat], back on a new line, from now on whatever came up before. */
    fun comesBack(seat: Seat) = synchronized(lock) {
        if (starter == seat) starter = null
        cameBack[seat] = time.markNow()
    }

    /** Goes on without [seats], as long as they are away. */
    fun goOnWithout(seats: Set<Seat>) = synchronized(lock) {
        excused += seats
        reconsider()
    }

    /** Shows [match], and its [results] once it is over, holding while a seat it waits on is away. */
    private fun reconsider(match: Match<*> = playing, results: Results? = state.value.results) {
        val gone = away()
        excused = excused intersect gone
        val awaiting = (gone - excused) intersect match.toAct
        val before = holding

        show(
            match,
            when {
                match.outcome != null -> null
                awaiting.isNotEmpty() -> Hold(awaiting).takeIf { before != null || match.isRealTime }
                before == null || before.goesOn != null -> before
                else -> Hold(emptySet(), Timer(COUNTDOWN, clock.markNow() + COUNTDOWN))
            },
            results,
        )
    }

    /** Shows [match], [hold] and [results] in one, so that none is shown without the others. */
    private fun show(match: Match<*>, hold: Hold?, results: Results? = null) {
        val before = holding
        state.value = State(match, hold, results, handledIn(match), replaysFrom = lastMoves.from, replaysAt = lastMoves.at)
        if (hold == before) return

        if (before == null) time.stop() else if (hold == null) time.go()
        holds++
        isStandingIn = false
        if (hold == null) {
            // Has to be shown that it goes on
            starter = null
            runTimer(isBack = true)
            goOnward(isBack = true)
        } else if (hold.goesOn != null) {
            goOnAfter(COUNTDOWN) {
                take(Step.Resumed)
                show(playing, null)
            }
        }
    }

    /** How each hand lies that is handled in [match] and has any cards: as it did, but for those that have come and gone since, or untouched. */
    private fun handledIn(match: Match<*>): Map<Seat, Handling> {
        if (match.snapshot(match.seats.first()).view.piles.none { it.isHandled }) return emptyMap()

        fun Match<*>.hand(seat: Seat) = snapshot(seat).view.handledBy(seat)?.pieces

        return match.seats.mapNotNull { seat ->
            val hand = match.hand(seat)?.ifEmpty { null } ?: return@mapNotNull null

            seat to (state.value.handled[seat]?.after(playing.hand(seat).orEmpty(), hand) ?: numbered(hand.size, from = match.version * MOST_IN_HAND))
        }.toMap()
    }

    /** As [SeatLink.play], for a move that another device says took [after] milliseconds. One it says nothing of is made as it gets here. */
    fun play(seat: Seat, sent: Move, seen: Int, after: Long?) = synchronized(lock) {
        val match = playing
        val move = sent.possible()
        val late = overdue?.takeIf { seat !in it.seats || madeAt(seat, move, after) > it.end }

        when {
            holding != null -> Unit
            // As a second tap before the first is played would be, unless a move stands alone, which is played again only if it is still offered then
            !match.accepts(seat, move, seen) || held.any { it.seat == seat && !match.standsAlone(seat, move) } -> Unit
            match.timeLost(seat).isPositive() && madeAt(seat, move, after) > endOf(match, seat) -> Unit
            match.isRace -> hold(seat, move, seen, after)
            // Played once the time is up, if it still can be then
            late != null -> late.keep(seat, move, seen)
            else -> take(Step.Made(seat, move, seen, lasted(madeAt(seat, move, after), match.timedFrom(seat, move))))
        }
    }

    /** As [SeatLink.use], at the version now showing, which no move can have made stale. */
    fun use(seat: Seat, feature: Feature, after: Long? = null) = synchronized(lock) {
        val match = playing
        val use = Move.Use(feature)

        if (use in match.snapshot(seat).moves) play(seat, use, match.version, after)
    }

    /**
     * As [SeatLink.handle], refused unless it is of the cards that hand has. The rest are told no oftener than a line is sent a drawing, or hands that never rest would
     * cut off a slow one, and all of them alike, or the host's own player would see a signal first.
     */
    fun handle(seat: Seat, handling: Handling): Unit = synchronized(lock) {
        val lying = state.value
        if (lying.handled[seat]?.let(handling::isOf) != true) return

        state.value = lying.copy(handled = lying.handled + (seat to handling))
        if (isToTell) return

        val wait = toldAt?.let { BETWEEN_STROKES - it.elapsedNow() } ?: Duration.ZERO
        isToTell = true
        if (wait.isPositive()) pace.after(wait, ::tellHandled) else tellHandled()
    }

    private fun tellHandled() = synchronized(lock) {
        isToTell = false
        toldAt = clock.markNow()
        state.update { it.copy(told = it.handled) }
    }

    /** As [SeatLink.draw], after the first [from] of what is done, as [Drawing.with]. */
    fun draw(seat: Seat, sketch: Int, from: Int, more: List<Int>) = synchronized(lock) {
        val view = playing.snapshot(seat).view
        if (view.draws != sketch) return@synchronized

        drawn.update { it + (sketch to (it[sketch] ?: Drawing()).with(from, more, hand = if (view.isByAll(sketch)) seat.index else Drawing.ALONE)) }
        changes.keep(drawn.value)
    }

    /** As [SeatLink.confide]. */
    fun confide(seat: Seat, text: String, to: Set<Seat>) = synchronized(lock) {
        if (to.isNotEmpty() && to == playing.snapshot(seat).view.confides) confided.update { it + (to + seat).let { heard -> heard to it[heard].orEmpty().saying(seat, text) } }
    }

    /** As [SeatLink.nudge]. */
    fun nudge(by: Seat) = synchronized(lock) {
        val waitedOn = playing.toAct
        val free = (waitedOn intersect reached.value) - nudged.value.keys

        if (holding == null && by !in waitedOn && free.isNotEmpty()) {
            nudged.update { it + free.associateWith { by } }
            pace.after(BETWEEN_NUDGES) { nudged.update { it - free } }
        }
    }

    /** What this stops, if anything, runs by the match's timer, and so for no longer than that has. A line that is slow makes it less, by however much. */
    private fun Move.possible() =
        if (this is Move.Press && after > 0) copy(after = minOf(after.toLong(), (shown[playing.timerSince].elapsedNow() + LONGEST_WAIT).inWholeMilliseconds).toInt()) else this

    /** When [seat] made [move], as another device says it did [after] milliseconds from when it was shown what it answers, or now. */
    private fun madeAt(seat: Seat, move: Move, after: Long?): ComparableTimeMark {
        val now = time.markNow()
        val since = shownTo(seat, playing.timedFrom(seat, move))
        val longest = if (playing.isRace) LONGEST_WAIT else LONGEST_CLOSE

        return if (after == null) now else (since + after.milliseconds).coerceIn(maxOf(now - longest, since), now)
    }

    private fun shownTo(seat: Seat, version: Int) = listOfNotNull(shown[version], cameBack[seat]).max()

    /** What [end] is by [seat]'s own clock, from when it was shown the version [since]. */
    private fun momentOf(end: ComparableTimeMark, seat: Seat, since: Int) = Moment(since, (end - shownTo(seat, since)).inWholeMilliseconds)

    /** How long it was from when the version [since] was shown until a move was [made]. */
    private fun lasted(made: ComparableTimeMark, since: Int): Duration = made - shown[since] + lastedBefore.drop(since).fold(Duration.ZERO, Duration::plus)

    private fun hold(seat: Seat, move: Move, seen: Int, after: Long?) {
        val since = playing.timedFrom(seat, move)
        val made = madeAt(seat, move, after)
        val took = lasted(made, since)

        val waiting = Held(seat, move, seen, made, took).also { held += it }
        val rivals = playing.able - held.map { it.seat }.toSet()
        val upTo = rivals.associateWith { momentOf(made, it, since) }

        // It belongs to no one line, and has nothing to do but wait for them
        CoroutineScope(Dispatchers.Unconfined).launch {
            hearOut(upTo, LONGEST_WAIT)
            release(waiting)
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
        val before = playing
        val next = step.from(before) ?: return

        val now = time.markNow()
        changes.add(step, next, after = now - shown.last(), drawn.value)
        shown += now
        made += clock.markNow().takeIf { !next.isRace && (step !is Step.Made || next.able.isEmpty()) }
        lastMoves.took(step, before, next, shown)
        nudged.update { all -> all.mapValues { (seat, by) -> by.takeIf { seat in next.toAct } } }
        val isOver = next.outcome != null
        reconsider(next, if (isOver && !next.areResultsSlow) resultsOf(next) else null)
        lastMoves.shows(state.value::seenBy)
        // They belong to no one line, and the game is over without them
        if (isOver && next.areResultsSlow) {
            CoroutineScope(Dispatchers.Default).launch {
                val results = resultsOf(next)
                synchronized(lock) { state.value = state.value.copy(results = results) }
            }
        }
        // Before the next comes, for what it holds for anyone watching to be there whether or not they are yet, and once the seats need not wait on it
        next.watching
        // What has gone stale is not to keep its seat from moving
        held.removeAll { !next.accepts(it.seat, it.move, it.seen) }
        // Only the last move of all leads to an outcome, since nothing is legal after it
        next.outcome?.let { onOver(it, next.takings) }
        if (next.timerSince == next.version) {
            starter = (step as? Step.Made)?.seat?.takeIf { !before.isRace && before.snapshot(it).moves == next.snapshot(it).moves }
            runTimer()
        } else {
            runTimeLost(before)
        }
        goOnward()
        overdue?.takeIf { it.since != if (it.isPause) next.version else next.timerSince }?.let { done ->
            overdue = null
            done.late.forEach { (seat, move, seen) -> play(seat, move, seen, after = null) }
        }
    }

    /** Whatever is wrong with the numbers of a game, it can end without them. */
    private fun resultsOf(over: Match<*>) = runCatching { over.results(changes.lasted, drawn.value) }.getOrNull()

    /** Counts down all of the time from now, or once it [isBack] from a hold, what was left of it. */
    private fun runTimer(isBack: Boolean = false) {
        val match = playing
        val lasts = match.timer?.takeIf { holding == null } ?: return

        fun end(isLate: Boolean) {
            when {
                playing.timerSince != match.timerSince -> Unit
                // What was made in time may be as long on its way, and then as long held
                playing.isRace && playing.isDeadline && !isLate -> goOnAfter(LONGEST_WAIT * 2) { end(isLate = true) }
                // One that started it has had all of it already, since its next move takes as long to get here
                playing.isDeadline && !isLate -> afterHearing(Overdue(match.timerSince, time.markNow(), playing.able - setOfNotNull(starter))) { end(isLate = true) }
                else -> take(Step.TimeUp)
            }
        }

        goOnAfter(if (isBack) lasts - shown[match.timerSince].elapsedNow() else lasts) { end(isLate = false) }
        runTimeLost()
    }

    /** When the time of [match], which has some, is up for [seat]. */
    private fun endOf(match: Match<*>, seat: Seat?): ComparableTimeMark = shown[match.timerSince] + checkNotNull(match.timer) - (seat?.let(match::timeLost) ?: Duration.ZERO)

    /** Ends the time of each seat that lost some of it once it is up for that seat, or only of those that have lost more since [before]. */
    private fun runTimeLost(before: Match<*>? = null) {
        val match = playing
        val since = match.timerSince
        if (holding != null) return

        for (seat in match.able) {
            val lost = match.timeLost(seat).takeIf { it.isPositive() && it != before?.timeLost(seat) } ?: continue
            val end = endOf(match, seat)
            fun isDue() = playing.timerSince == since && playing.timeLost(seat) == lost && seat in playing.able

            goOnAfter(-end.elapsedNow()) {
                if (isDue()) afterHearing(setOf(seat), end, since) { if (isDue()) take(Step.TimeUpFor(seat)) }
            }
        }
    }

    /** Only the end of their time can come before what happens by itself has, or a move that stops it, which seats may make for as long by their own screens too. */
    private fun goOnward(isBack: Boolean = false) {
        val match = playing
        if (holding != null) return
        if (!match.goesOnward) return standIn()

        fun next() {
            if (playing === match) take(Step.Onward)
        }

        goOnAfter(if (isBack) match.pause - shown.last().elapsedNow() else match.pause) {
            if (playing !== match || match.able.isEmpty()) next() else afterHearing(Overdue(match.version, time.markNow(), match.able, isPause = true), ::next)
        }
    }

    /** Makes the next move of those it goes on without, where that is all it waits for. What it is then is up to how the match stands by that time, as a clock may tick meanwhile. */
    private fun standIn() {
        if (isStandingIn) return
        val (_, next) = playing.standIn(excused) ?: return
        val wait = when {
            !excused.containsAll(playing.able) -> ANSWERED_IN
            playing.isTicking -> MOVE_TAKES
            else -> playing.seenBefore(next, MOVE_TAKES)
        }

        isStandingIn = true
        goOnAfter(wait) {
            isStandingIn = false
            playing.standIn(excused)?.let { (seat, move) -> play(seat, move, playing.version, after = null) }
        }
    }

    /**
     * Hears the seats of [overdue] out on what they did up to its end, each by its own clock, and then goes on with [next], unless it has
     * held or gone on since. What was made late before a hold is still played once the time is up.
     */
    private fun afterHearing(overdue: Overdue, next: () -> Unit) {
        this.overdue?.takeIf { it.since == overdue.since }?.let { overdue.late += it.late }
        this.overdue = overdue
        afterHearing(overdue.seats, overdue.end, overdue.since, next)
    }

    /** As above, for [seats] whose time is up at [end], of what they were shown [from] that version on. */
    private fun afterHearing(seats: Set<Seat>, end: ComparableTimeMark, from: Int, next: () -> Unit) {
        val since = holds
        // As long after what each was last shown as that was before the end here, which a pace that hurries the time may make sooner
        val upTo = seats.associateWith { momentOf(end, it, sent.value[it] ?: from) }

        // It belongs to no one line, and has nothing to do but wait for them
        val hearing = CoroutineScope(Dispatchers.Unconfined).launch {
            hearOut(upTo, LONGEST_CLOSE)
            synchronized(lock) { if (!isPutAway() && holds == since) next() }
        }
        // Where time goes by only as the match does, a line waits on it for ever, and anywhere else this is long after every line has had its say
        if (hearing.isActive) goOnAfter(LONGEST_CLOSE * 2, next)
    }

    private fun goOnAfter(pause: Duration, next: () -> Unit) {
        val since = holds

        pace.after(pause) { synchronized(lock) { if (!isPutAway() && holds == since) next() } }
    }
}

/** The time of a match, which stands still while it is stopped, and with it all that is timed by it. */
internal class MatchTime(clock: TimeSource.WithComparableMarks = TimeSource.Monotonic) : AbstractLongTimeSource(DurationUnit.NANOSECONDS) {
    private val start = clock.markNow()

    // The time it stood still at, if it does, and how much less it is than the clock's. Read in that order, and so set in the other
    @Volatile
    private var stoppedAt: Duration? = null

    @Volatile
    private var behind = Duration.ZERO

    override fun read() = (stoppedAt ?: (start.elapsedNow() - behind)).inWholeNanoseconds

    fun stop() {
        stoppedAt = start.elapsedNow() - behind
    }

    fun go() {
        behind = start.elapsedNow() - checkNotNull(stoppedAt)
        stoppedAt = null
    }
}
