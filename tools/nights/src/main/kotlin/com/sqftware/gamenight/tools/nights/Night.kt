package com.sqftware.gamenight.tools.nights

import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Guest
import com.sqftware.gamenight.platform.MOST_WATCHERS
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.PROTOCOL
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Pick
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.TABLE_WIRE
import com.sqftware.gamenight.platform.TestNeighborhood
import com.sqftware.gamenight.platform.Visit
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.anyRules
import com.sqftware.gamenight.table.canSeatMore
import com.sqftware.gamenight.table.hasGoneHome
import com.sqftware.gamenight.table.held
import com.sqftware.gamenight.table.isFor
import com.sqftware.gamenight.table.isIdle
import com.sqftware.gamenight.table.playedBy
import com.sqftware.gamenight.table.seated
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.sizes
import java.io.IOException
import java.util.Collections
import java.util.IdentityHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** How much was played, over every night. */
internal data class Tally(
    val nights: Int = 0,
    val games: Int = 0,
    /** Games played to their end, and which they were. */
    val finished: Int = 0,
    val played: Set<String> = emptySet(),
    /** Games put away for going on too long. */
    val endless: Int = 0,
    val moves: Int = 0,
    val troubles: Int = 0,
) {
    operator fun plus(other: Tally) = Tally(
        nights + other.nights,
        games + other.games,
        finished + other.finished,
        played + other.played,
        endless + other.endless,
        moves + other.moves,
        troubles + other.troubles,
    )
}

/** What a screen following a game has on it. */
private class Screen(val link: SeatLink, val now: Snapshot)

/** A [seat] that the host goes on without in a [deal], making its moves, from the version [since] to the last that came before it was seen to be back. */
private class GoneWithout(val deal: Deal<*>, val seat: Seat, val since: Int) {
    var until = Int.MAX_VALUE
}

/**
 * A night of one game, [played] at one table, from its opening to its closing, with everything in it picked by [seed]: who comes, by
 * which rules it is played, and what goes wrong. It fails with the [seed] and what led up to it when the table does not do as it promises.
 * It draws to its close once every phone together has shown [enough].
 */
internal class Night(played: Game<*>, private val seed: Long, worldOf: (Random) -> World, private val enough: Int = Int.MAX_VALUE) {
    // Or the same things would go wrong on the same night of every game
    private val random = Random(31 * seed + played.name.hashCode())
    private val world = worldOf(Random(random.nextLong()))
    private val game: Watched<*> = Watched(played)
    private val rules = game.anyRules(random)
    private val timers = ConcurrentLinkedQueue<() -> Unit>()
    // A generator of their own, as a game may be dealt on another thread than the one that picks what happens next
    private val room = Room(game, host = "Host", rules, seeds = Random(random.nextLong())::nextLong, clock = world.clock, pace = { pause, next -> if (pause == Duration.ZERO) next() else timers += next })
    private val faults = ConcurrentLinkedQueue<String>()
    private val scope = CoroutineScope(world.context + SupervisorJob() + CoroutineExceptionHandler { _, thrown -> faults += thrown.stackTraceToString() })
    private val log = ArrayDeque<String>()

    // How often something goes wrong, so that some nights are calm and some are anything but
    private val troubled = listOf(0.0, 0.02, 0.1, 0.4).random(random)

    // Whether everyone waits to see what a move came to, or some play on before they have
    private val hasty = random.nextInt(4)

    private val left = Job()
    private val ends = CopyOnWriteArrayList<HostEnd>()
    private val sittings = mutableListOf<Sitting>()
    private val lurkers = mutableListOf<Job>()
    private val arriving = AtomicInteger()

    /** How many lines were made to the host, whether or not it has come to them. */
    private val connected = AtomicInteger()

    /** By the number that guests are told each has, in the order dealt. */
    private val deals = mutableMapOf<Int, Deal<*>>()
    private val hostAsked = mutableListOf<Pair<Seat?, Asked>>()
    private val goneWithout = mutableListOf<GoneWithout>()

    /** The number of the match that each of the host's own links plays in, long after it is put away too. */
    private val hostLinks = IdentityHashMap<SeatLink, Int>()
    private val oldLinks = mutableListOf<SeatLink>()

    /** The name at the table of whoever was given each key. */
    private val named = ConcurrentHashMap<String, String>()

    // Neither has anything to wait for: the host has its own table at hand
    private val place get() = runBlocking { room.place.first() }
    private val hostScreens get() = place.links.map { link -> Screen(link, runBlocking { link.snapshots.first() }) }
    private val hostScreen get() = hostScreens.firstOrNull()

    /** All but the host, who may watch however many do. */
    private val Place.watchingGuests get() = watchers - host

    @Volatile
    private var table: OpenTable? = null

    private var seatsMore = false
    private var arrivals = 0
    private var troubles = 0
    private var finished = 0
    private var endless = 0
    private var shown = 0

    /** The host closed the table in the middle of things. */
    private class Over : Exception()

    /** A line from an app of another version. */
    private class OtherVersion(private val line: Connection) : Connection by line {
        override suspend fun send(message: String) = line.send(message.replace(""""wire":$TABLE_WIRE""", """"wire":0"""))
    }

    /** One visit of one device to the table. */
    private inner class Sitting(val id: String, val key: String?, name: String, through: (Connection) -> Connection) {
        @Volatile
        var line: Connection? = null

        @Volatile
        var visit = Visit()

        @Volatile
        var screen: Screen? = null

        /** Its line has been cut, whether or not it knows it. */
        var going = false

        val job: Job = scope.launch {
            try {
                world.neighborhood.visit(table!!) { reached ->
                    connected.incrementAndGet()
                    val guest = Guest(world.clock)
                    line = reached

                    coroutineScope {
                        val watching = launch {
                            guest.visit.collectLatest { now ->
                                seen(now)
                                now.place?.link?.let { link -> link.snapshots.collect { screen = Screen(link, it) } }
                            }
                        }

                        try {
                            guest.join(through(reached), name, key)
                        } finally {
                            withContext(NonCancellable) { watching.cancelAndJoin() }
                            seen(guest.visit.value)
                        }
                    }
                }
            } catch (gone: IOException) {
                // Nothing was promised to it
            }
        }

        val live get() = job.isActive

        private fun seen(now: Visit) {
            val at = now.place
            val given = now.key
            visit = now

            if (at != null && given != null) {
                val name = at.me
                val before = named.putIfAbsent(given, name)

                if (before == null && !name.startsWith(id)) faults += "$this was given a seat of $name's"
                if (before != null && before != name) faults += "$this has the key of $before and the seat of $name"
                if (name.codePointCount(0, name.length) > 24 || name.any { it.isISOControl() || it == '\u2028' }) faults += "$this is shown as $name"
            }
        }

        override fun toString() = "$id${if (key != null) " with a key" else ""}"
    }

    fun play(): Tally {
        try {
            open()
            repeat(random.nextInt(1, 4)) { if (shown < enough) playAGame() }
            settled()
            close()
        } catch (over: Over) {
            say("the night ends early")
        } catch (failure: Throwable) {
            scope.cancel()
            left.complete()
            throw AssertionError("Night $seed of ${game.name}: ${failure.message}\n  ${log.joinToString("\n  ")}", failure)
        }
        scope.cancel()

        return Tally(nights = 1, deals.size, finished, if (finished > 0) setOf(game.name) else emptySet(), endless, deals.values.sumOf { it.latest }, troubles)
    }

    private fun open() {
        scope.launch {
            world.neighborhood.open(MutableStateFlow(Sign("Host", game.name)), ::serve) {
                try {
                    left.join()
                } finally {
                    room.close()
                }
            }
        }
        scope.launch { table = world.neighborhood.tables.first { it.isNotEmpty() }.first() }
        demand { if (table == null) "the table never opened" else null }
    }

    private suspend fun serve(line: Connection) {
        val end = HostEnd(line, world).also(ends::add)

        try {
            room.serve(end)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (thrown: Throwable) {
            faults += thrown.stackTraceToString()
        } finally {
            end.served = false
        }
    }

    private fun close() {
        val here = sittings.filter { it.live && it.visit.place != null }
        val quiet = complaint() == null
        ends.forEach { it.stalled.value = false }
        say("closes the table")
        if (random.nextBoolean()) left.complete() else left.cancel()

        demand {
            val going = (sittings.map { it.job } + lurkers).count { it.isActive }
            val unheard = here.filter { quiet && it.visit.parted != Parting.ENDED }

            when {
                going > 0 -> "$going still at a table that closed"
                unheard.isNotEmpty() -> "$unheard never heard the table close, but ${unheard.map { it.visit.parted }}"
                else -> wrong()
            }
        }
        unasked()?.let { throw AssertionError(it) }
    }

    /** Waits until everything has come to rest, with every phone showing what is so. */
    private fun settled() {
        ends.forEach { it.stalled.value = false }
        demand(::complaint)
    }

    /** Whatever the host was waiting to do, it does now. */
    private fun waited() = repeat(timers.size) { timers.remove()() }

    private fun demand(complaint: () -> String?) {
        world.settle { faults.peek() ?: complaint() }?.let { throw AssertionError(it) }
    }

    private fun complaint(): String? {
        val place = place
        val deal = if (place.match == null) null else deals.values.last()
        val live = sittings.filter { it.live }

        // On real threads a line that has gone down takes a while to be missed, at either end
        val lines = ends.count { it.served }
        when {
            sittings.any { it.going && it.live } || ends.any { it.going && it.served } -> return "a line that was cut still has someone on it"
            arriving.get() > 0 -> return "someone who lurks has yet to arrive"
            // Someone may be gone before the host comes to their line, and still have asked it for a seat
            sittings.any { it.job.isCancelled && !it.job.isCompleted } || ends.size < connected.get() -> return "the host has yet to come to a line"
            lines != live.size + lurkers.count { it.isActive } -> return "$lines lines are served, for $live and the lurkers"
        }

        val isOnTheHost = game.isPlayedOnTheHost(rules.playedBy(game, place.players.size))

        for (sitting in live) {
            val at = sitting.visit.place ?: return "$sitting is neither seated nor turned away"
            val name = at.me

            when {
                sitting.visit.parted != null -> return "$sitting parted, and is still here"
                at.players != place.players || at.host != place.host -> return "$sitting takes the table for ${at.players} with ${at.host}, not ${place.players} with ${place.host}"
                at.away != place.away -> return "$sitting takes ${at.away} to be away, not ${place.away}"
                at.watchers != place.watchers || at.free != place.free -> return "$sitting takes ${at.watchers} to watch for ${at.free} seats, not ${place.watchers} for ${place.free}"
                at.guide != place.guide -> return "$sitting is told to play by ${at.guide}, not ${place.guide}"
                name != named[sitting.visit.key] -> return "$sitting is in the seat of $name"
                (at.link == null) != (deal == null) -> return "$sitting has ${at.link} when the host has ${place.match}"
            }

            if (deal != null) {
                val screen = sitting.screen?.takeIf { it.link === at.link } ?: return "$sitting shows no game"
                val real = at.seat?.takeUnless { isOnTheHost }?.let { deal.snapshot(deal.latest, it) } ?: deal.watching(deal.latest)
                if (!screen.now.saysWhat(real)) return "$sitting shows ${screen.now.version} when the table is at ${real?.version}"
                if (screen.now.run { handled.keys != view.piles.filter { it.isHandled && it.pieces.isNotEmpty() }.mapNotNull { it.holder }.toSet() }) return "$sitting sees ${screen.now.handled} in ${screen.now.view}"
            }
        }
        live.mapNotNull { sitting -> sitting.screen?.now?.handled.takeIf { deal != null } }.distinct().takeIf { it.size > 1 }?.let {
            // The host tells of them only so often, and may be waiting to
            waited()
            return "hands lie one way to some and another to others: $it"
        }

        val everyone = live.map { it.visit.place!! } + place
        val taken = everyone.mapNotNull { it.seat?.index }
        val watching = everyone.filter { it.seat == null }.map { it.me }
        val away = if (isOnTheHost) emptySet() else place.players.indices.minus(taken).map(::Seat).toSet()
        when {
            place.players.size > most -> return "${place.players} are too many"
            place.watchingGuests.size > MOST_WATCHERS -> return "${place.watchers} are too many to watch"
            place.watchers.sorted() != watching.sorted() -> return "${place.watchers} are said to watch, but $watching do"
            place.watchers.any { it in place.players } -> return "${place.watchers} watch a table of ${place.players}"
            deal == null && place.free > 0 && place.waiting.isNotEmpty() -> return "${place.waiting} watch with ${place.free} seats free"
            place.guide != game.guide(rules.playedBy(game, place.players.size)) -> return "the host is told to play by ${place.guide}, not $rules"
            place.away != away -> return "seats $taken are held, and ${place.away} away"
            taken.distinct() != taken -> return "seats $taken are held twice"
            deal == null && taken.size != place.players.size -> return "${place.players} are at the table, but only $live are here"
        }

        if (deal != null) {
            goneWithout.filter { it.deal == deal && it.seat !in place.away }.forEach { it.until = minOf(it.until, deal.latest) }

            val screens = hostScreens.ifEmpty { return "the host shows no game" }
            for (screen in screens) {
                val shown = (screen.link.seat?.let { deal.snapshot(deal.latest, it) } ?: deal.watching(deal.latest))!!
                if (!screen.now.saysWhat(shown)) return "the host shows ${screen.now.version} to ${screen.link.seat} when the table is at ${shown.version}"
            }
            val real = deal.snapshot(deal.latest, Seat(0))!!
            screens.first().now.hold?.awaiting?.takeUnless { place.away.containsAll(it) }?.let { return "the game holds for $it, when ${place.away} are away" }
            if (real.outcome == null && real.toAct.isEmpty() && timers.isEmpty()) return "it waits on nobody, and it is not over: $real"
        }

        return wrong()
    }

    /** Nobody is told of a version that changed nothing for them, and while the game holds, they are offered nothing. */
    private fun Snapshot.saysWhat(real: Snapshot?) = real != null && copy(version = real.version, handled = emptyMap(), replaysFrom = null, replaysAt = Duration.ZERO) == real.held(hold)

    private fun wrong() = ends.firstNotNullOfOrNull { it.wrong(deals, named.keys) }

    /** A move that was made though nobody asked for it, or that was made twice, but by the host for a seat it went on without. */
    private fun unasked(): String? {
        val byHost = hostAsked.groupBy { (_, it) -> it.match to it.move.asked }
        val byGuests = ends.flatMap { end -> end.asked().map { end to it } }.groupBy { (_, it) -> it.match to it.move.asked }

        // Each asking accounts for one move
        val used = Collections.newSetFromMap(IdentityHashMap<Any, Boolean>())
        for ((match, deal) in deals) {
            val lastMoved = mutableMapOf<Seat, Int>()

            for (version in 1..deal.latest) {
                // What happened by itself was nobody's move
                val (seat, move) = deal.moveTo(version) ?: continue
                // A move answers what its seat saw since it last moved, unless more of that may be on its way, or where moves stand alone, anything since the deal. One who watches asks for none
                val answers = (if (game.movesStandAlone) 0 else lastMoved.getOrDefault(seat, 0)) until version
                val asked = (byHost[match to move.asked].orEmpty().asSequence().filter { (by, it) -> by == seat && it.seen in answers } +
                    byGuests[match to move.asked].orEmpty().asSequence().filter { (end, it) -> it.seen in answers && end.seats.getOrDefault(match, seat) == seat })
                    .firstOrNull { it !in used }

                val isStoodIn = goneWithout.any { it.deal == deal && it.seat == seat && version in it.since..it.until }
                if (asked == null && !isStoodIn) return "match $match: nobody in $seat asked for $move, made to $version"
                asked?.let { used += it }
                if (deal.offered(version - 1, seat).none { it.covers(move) }) return "match $match: $seat was not offered $move, made to $version"
                if (!move.isOngoing) lastMoved[seat] = version
            }
        }

        return null
    }

    /** This but for how long what it stops had run, which the host makes no more than it can have. */
    private val Move.asked get() = if (this is Move.Press) copy(after = 0) else this

    private fun arrive(key: String? = null, through: (Connection) -> Connection = { it }): Sitting {
        val id = "n${++arrivals}."
        val name = id + listOf("", "x".repeat(100), "\n\u0000\u2028 tail", "😀".repeat(30), " ".repeat(40) + "z", "\uD83D").random(random)
        say("$id arrives${if (key != null) " with the key of ${named[key]}" else ""}")

        return Sitting(id, key, name, through).also { sittings += it }
    }

    /** Has someone arrive while nothing else is happening, when what the host should answer is known. */
    private fun arriveAlone(key: String? = null) {
        settled()
        val before = place
        val held = key?.let { before.players.indexOf(named[it]) } ?: -1
        val sitting = arrive(key)
        settled()

        val got = sitting.visit.run { parted ?: place?.seat ?: place?.watching?.let { IN_LINE } }
        val expected = when {
            held >= 0 -> Seat(held)
            before.match == null && before.players.size < most -> Seat(before.players.size)
            // Whoever is in line but away keeps a place in it that the host does not show, and needs room to watch to come back to it
            key != null && named[key] in before.watchers || before.watchingGuests.size < MOST_WATCHERS -> IN_LINE
            before.match != null -> Parting.UNDER_WAY
            else -> Parting.FULL
        }
        if (got != expected) throw AssertionError("$sitting should have got $expected, not ${sitting.visit}")

        // One that comes back by a key it was given before may be who it was
        val name = sitting.visit.place?.me ?: return
        if (if (held >= 0) name != named[key] else !name.startsWith(sitting.id) && name != named[key]) throw AssertionError("$sitting is $name at ${place.players} with ${place.watchers} watching")
    }

    private fun arrive(key: String?, alone: Boolean) {
        if (alone) arriveAlone(key) else arrive(key)
    }

    /** The keys to seats whose guests are not here. */
    private fun awayKeys(): List<String> {
        val here = sittings.filter { it.live }.mapNotNull { it.visit.key }

        return named.filter { (key, name) -> key !in here && name in place.players }.keys.sortedBy { named[it] }
    }

    private fun anyKey(): String? = named.entries.sortedBy { it.value }.randomOrNull(random)?.key

    /** The host's own player sits the next game out, or plays. */
    private fun hostPicks() {
        val pick = Pick(sitsOut = random.nextInt(3) == 0)
        say("the host makes the pick $pick")
        room.pick(place.host, pick)
    }

    /** As many as the table seats at the game. */
    private val most get() = game.seated(seatsMore).last

    /** The host now and then has more play than the game is meant for, or no longer. */
    private fun hostSeatsMore() {
        if (!game.canSeatMore) return

        seatsMore = random.nextInt(4) == 0
        say("the host seats ${if (seatsMore) "more" else "no more"} than the game is meant for")
        room.seatMore(seatsMore)
    }

    private fun fillTheTable() {
        // A few past what it is meant for are as good as many, and quicker
        val wanted = game.sizes.filter { it <= minOf(most, game.usualMost + 3) }.random(random)

        repeat(50) {
            if (random.nextDouble() < troubled) trouble()
            if (place.match != null) gather()
            settled()
            val here = place.players.size
            if (here >= wanted) return
            if (random.nextBoolean()) arriveAlone(anyKey().takeIf { random.nextInt(4) == 0 }) else repeat(wanted - here + random.nextInt(3)) { arrive() }
        }
        throw AssertionError("the table never filled: ${place.players}")
    }

    private fun deal(): Boolean {
        val quiet = complaint() == null
        val here = sittings.count { it.live } + if (place.sitsOut) 0 else 1
        // Those in line are dealt in while the game has seats
        val seated = minOf(here, most)
        val before = screens().map { it.second.link }
        val isWaited = here == 1 && place.players.size > 1
        val dealt = room.deal()
        if (dealt) {
            val match = place.match.hashCode()
            deals[match] = game.deal!!
            place.links.forEach { hostLinks[it] = match }
        }
        say("the host deals: $dealt")

        if (quiet && dealt != (game.isFor(seated) && !isWaited)) throw AssertionError("$here are here, and dealing said $dealt")
        if (quiet && dealt && place.players.size != seated) throw AssertionError("$here are here, and ${place.players} were dealt in")

        oldLinks += before
        if (dealt && random.nextDouble() < troubled) {
            // Taps meant for the game before, landing in this one
            val moves = seats(place.players.size).associateWith { game.deal!!.offered(0, it) }
            world.pass(random.nextInt(40))
            before.forEach { link -> moves[link.seat]?.randomOrNull(random)?.let { ask(link, it, seen = 0) } }
        }

        return dealt
    }

    private fun gather() {
        say("the host puts the game away")
        room.gather()
    }

    private fun playAGame() {
        if (place.match == null || random.nextBoolean()) {
            if (place.match != null) gather()
            hostPicks()
            hostSeatsMore()
            fillTheTable()
        }
        if (!deal()) {
            gather()
            return
        }

        val dealt = deals.size
        // Someone who comes to watch, once a game even on a calm night
        var watcherComes = random.nextInt(1, 40)
        while (deals.size - dealt < 3) {
            if (random.nextDouble() < troubled) trouble()
            if (random.nextInt(50) == 0) settled()

            val deal = deals.values.last()
            if (place.match == null) return
            if (hostScreen?.now?.outcome != null) {
                settled()
                finished++
                say("a game ends after ${deal.latest} moves")
                if (random.nextInt(3) == 0) deal()
                if (deals.values.last() === deal) return
            }
            if (deal.latest > LONGEST || shown > enough) {
                endless++
                return gather()
            }

            shown += screens().size
            if (!everyonePlays()) {
                settled()
                waitOnTheAway()
            }
            if (--watcherComes == 0) arriveAlone()
        }
        gather()
    }

    /** Each screen following the game, by its seat, or none where it watches. */
    private fun screens(): List<Pair<Seat?, Screen>> = buildList {
        hostScreens.forEach { add(it.link.seat to it) }
        for (sitting in sittings) {
            val at = sitting.visit.place
            sitting.screen?.takeIf { sitting.live && it.link === at?.link }?.let { add(at!!.seat to it) }
        }
    }

    /** Some of those who may speak in private do, saying whom it is for, which [HostEnd] holds the host to. */
    private fun someConfide() = screens().forEach { (seat, screen) ->
        val confides = screen.now.view.confides
        if (confides.isNotEmpty() && random.nextInt(4) == 0) screen.link.confide((confides + seat!!).joinToString(" ") { "${it.index}" }, confides)
    }

    /** Everyone with a move to make makes one, or most do. Answers whether anyone had one. */
    private fun everyonePlays(): Boolean {
        someConfide()
        val able = screens().filter { (_, screen) -> screen.now.moves.isNotEmpty() && !screen.now.hasGoneHome }.shuffled(random)

        for ((seat, screen) in able) {
            if (random.nextInt(8) == 0 || screen.now.isIdle(seat) && random.nextInt(8) > 0) continue
            val move = screen.now.sensibleMove(random)!!
            ask(screen.link, move, screen.now.version)
            if (troubled > 0 && random.nextInt(10) == 0) ask(screen.link, move, screen.now.version)
            if (hasty == 0) world.pass(random.nextInt(30))
        }
        for ((seat, screen) in screens()) {
            if (seat in screen.now.handled && random.nextBoolean()) screen.link.handle { lies -> lies.put(lies.order.shuffled(random), lies.order.filterTo(mutableSetOf()) { random.nextBoolean() }) }
        }
        // Whom the game waits on the longest is nudged by everyone at once, of whom the host lets one
        for ((_, screen) in screens()) screen.link.nudge()
        if (random.nextBoolean()) waited()
        world.pass(if (hasty == 1) random.nextInt(60) else 10_000)

        return able.isNotEmpty()
    }

    private fun ask(link: SeatLink, move: Move, seen: Int) {
        hostLinks[link]?.let { match -> hostAsked += link.seat to Asked(match, seen, move) }
        link.play(move, seen)
    }

    /**
     * The game waits on someone who is not here, or holds for them: they come back with their key, or the host gives them up, as it must
     * where they left before they were told one.
     */
    private fun waitOnTheAway() {
        val screen = hostScreen ?: return
        val away = awayKeys()
        val holds = screen.now.hold?.awaiting.orEmpty()
        val waiting = holds.isNotEmpty() || screen.now.toAct.any { seat -> screens().none { it.first == seat } }
        if (!waiting || screen.now.outcome != null) return

        when {
            away.isNotEmpty() && random.nextInt(8) > 0 -> away.forEach { arriveAlone(it) }
            holds.isNotEmpty() && random.nextBoolean() -> {
                say("the host goes on without them")
                deals.values.last().let { deal -> goneWithout += holds.map { GoneWithout(deal, it, since = deal.latest) } }
                room.goOnWithout(holds)
            }
            random.nextBoolean() -> gather()
            else -> if (!deal()) gather()
        }
    }

    private fun trouble() {
        troubles++
        val live = sittings.filter { it.live }
        val someone = live.randomOrNull(random)
        val alone = random.nextBoolean()

        when (random.nextInt(20)) {
            0, 1 -> someone?.let { cut(it) }
            2 -> someone?.let { leave(it) }
            3, 4, 5 -> arrive(awayKeys().randomOrNull(random), alone)
            6 -> someone?.let {
                // Back before the host knows it went
                if (random.nextBoolean()) leave(it) else cut(it)
                it.visit.key?.let { key -> arrive(key) }
            }
            7 -> arrive(someone?.visit?.key, alone)
            8 -> arrive("made up", alone)
            9 -> repeat(random.nextInt(1, 7)) { arrive() }
            10 -> {
                val other = arrive(through = ::OtherVersion)
                settled()
                if (other.visit.parted != Parting.OTHER_VERSION) throw AssertionError("$other of another version got ${other.visit}")
            }
            11, 12 -> someone?.let { babble(it) }
            13 -> lurk()
            14 -> {
                cutAll()
                if (alone) awayKeys().forEach { arrive(it) }
            }
            15 -> meddle()
            16 -> when (random.nextInt(6)) {
                0 -> {
                    gather()
                    if (random.nextBoolean()) deal()
                }
                1 -> deal()
                2 -> if (random.nextInt(4) == 0) {
                    close()
                    throw Over()
                }
                else -> ends.filter { it.served }.randomOrNull(random)?.let { end ->
                    say("the host's end of a line is cut")
                    end.going = true
                    scope.launch { end.close() }
                }
            }
            17 -> if (world.neighborhood is TestNeighborhood) ends.randomOrNull(random)?.let { it.stalled.value = true }
            18 -> {
                // Someone who is gone as soon as they ask
                val brief = arrive(anyKey())
                world.pass(random.nextInt(20))
                if (random.nextBoolean()) leave(brief) else cut(brief)
            }
            19 -> ends.filter { it.served }.randomOrNull(random)?.let { end ->
                val words = nonsense().filter { it.length < TOO_LONG && "parted" !in it }
                scope.launch { words.forEach { end.babble(it) } }
            }
        }

        if (alone) settled() else world.pass(random.nextInt(40))
    }

    private fun cut(sitting: Sitting) {
        say("the line of $sitting is cut")
        sitting.line?.let { line ->
            sitting.going = true
            scope.launch { line.close() }
        }
    }

    private fun leave(sitting: Sitting) {
        say("$sitting leaves")
        sitting.job.cancel()
    }

    private fun cutAll() {
        say("every line is cut")
        sittings.filter { it.live }.forEach(::cut)
    }

    /** A device that connects, says anything but what it should, and stays. */
    private fun lurk() {
        val words = nonsense()
        say("someone lurks")
        arriving.incrementAndGet()
        lurkers += scope.launch {
            try {
                world.neighborhood.visit(table!!) { line ->
                    connected.incrementAndGet()
                    arriving.decrementAndGet()
                    words.forEach { line.send(it) }
                    line.incoming.collect()
                }
            } catch (gone: IOException) {
                // Nothing was promised to it
            }
        }
    }

    private fun babble(sitting: Sitting) {
        val words = nonsense()
        say("$sitting babbles")
        val line = sitting.line ?: return
        // A network cuts off whoever sends more than any message comes to
        sitting.going = sitting.going || (world.neighborhood !is TestNeighborhood && words.any { it.length >= TOO_LONG })
        scope.launch { words.forEach { line.send(it) } }
    }

    private fun nonsense(): List<String> = List(random.nextInt(1, 6)) {
        val (match, seen) = (deals.keys + 0 + 1).random(random) to random.nextInt(-1, (deals.values.lastOrNull()?.latest ?: 0) + 3)
        val move = screens().flatMap { it.second.now.moves }.randomOrNull(random)

        when (random.nextInt(14)) {
            0 -> ""
            1 -> "not a message"
            2 -> "{}"
            3 -> "[".repeat(20_000)
            4 -> "{\"type\":\"play\",\"match\":$match,\"seen\":$seen,\"move\":" + "[".repeat(5_000) + "]".repeat(5_000) + "}"
            5 -> "x".repeat(TOO_LONG)
            6 -> """{"type":"play","match":99999999999,"seen":-1,"move":null}"""
            7 -> """{"type":"play","match":$match,"seen":$seen,"move":{"type":"play","from":{"name":"hand","seat":-7},"positions":[3,1],"to":{"name":""}}}"""
            8 -> """{"type":"parted","why":"ENDED"}"""
            9 -> """{"type":"join","protocol":$PROTOCOL,"wire":$TABLE_WIRE,"name":12,"key":{}}"""
            10 -> """{"type":"heard","call":${random.nextInt(-1, 9)}}"""
            11 -> """{"type":"play","match":$match,"seen":$seen,"move":${move?.let { Json.encodeToString(Move.serializer(), it) }},"after":${random.nextLong()}}"""
            else -> """{"type":"play","match":$match,"seen":$seen,"move":${move?.let { Json.encodeToString(Move.serializer(), it) }}}"""
        }
    }

    /** Moves nobody should be let make: on an old link, against an old snapshot or one yet to be, or that belong to another. */
    private fun meddle() {
        val screens = screens()
        val screen = screens.randomOrNull(random)?.second ?: return
        val move = screens.flatMap { it.second.now.moves }.randomOrNull(random) ?: return

        repeat(random.nextInt(1, 5)) {
            ask(if (random.nextBoolean()) screen.link else (oldLinks + screen.link).random(random), move, screen.now.version + random.nextInt(-6, 4))
        }
    }

    private fun say(what: String) {
        log += what
        if (log.size > 60) log.removeFirst()
    }

    private companion object {
        // Moves in one game, past which it is put away
        const val LONGEST = 4_000

        // Characters in one message, more than a network takes
        const val TOO_LONG = 300_000

        // What someone who is let in to watch got
        const val IN_LINE = "a place in line"
    }
}
