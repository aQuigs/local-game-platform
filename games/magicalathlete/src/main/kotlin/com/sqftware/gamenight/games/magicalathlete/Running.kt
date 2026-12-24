package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.with
import kotlin.math.absoluteValue
import kotlin.math.sign
import kotlin.random.Random

internal fun Race.saying(what: String) = copy(said = Notice(what))

/** With [deeds] to do before anything else that is waiting. */
internal fun Race.going(vararg deeds: Deed) = copy(queue = deeds.toList() + queue)

private fun Race.turning(change: Turn.() -> Turn) = copy(turn = turn.change())

/** Everything a race has to settle before the first turn of it. */
internal fun Race.readied(): Race = copy(queue = inOrder.flatMap { it.held.power.readies(this, it) }).settled()

/** [me] has the power of [taken] from here on, along with what that does before a race. */
internal fun Race.taking(me: Runner, taken: Racer): Race {
    val now = with(me.id) { copy(held = taken) }.saying("$me has the power of $taken")

    return now.going(*taken.power.readies(now, now.runners[me.id]).toTypedArray())
}

/** What a player is asked, once it is next. */
internal val Race.asked get() = queue.firstOrNull() as? Deed.Asks

/** A Copycat with more than one racer in the lead to have the power of, that has yet to pick. It has none before the race. */
internal val Race.picking get() = racing.takeIf { turn.stage != Stage.READY }.orEmpty().firstOrNull { runner -> runner.held == Racer.COPYCAT && toCopy(runner).let { leaders -> leaders.size > 1 && leaders.none { it.id == runner.copies } } }

/** Whether Egg is to pick one of the next cards of the deck, which are yet to be turned up. */
private val Race.isDrawing get() = drawn.isEmpty() && deck.isNotEmpty() && asked?.power == Racer.EGG

private const val DRAWN = 3

private fun Race.optionsFor(asks: Deed.Asks): List<Option> = runners[asks.by].takeIf { it.isRacing && heldBy(it) == asks.power }?.let { asks.power.power.options(this, it, asks) }.orEmpty()

/** Those of the player whose turn it is that have yet to have theirs. */
private val Race.ready get() = racing.filter { it.seat == mover.seat && it.id !in gone }

/** Everything that [seat] may do now. */
internal fun Race.optionsOf(seat: Seat): List<Option> {
    val picking = picking
    val asked = asked

    return when {
        isOver -> emptyList()
        duel != null -> duelling(duel, seat)
        picking != null -> if (picking.seat != seat) emptyList() else toCopy(picking).map { other -> Option(Pick.At(other.id)) { with(picking.id) { copy(copies = other.id) }.saying("$picking copies $other") } }
        asked != null -> if (runners[asked.by].seat != seat) emptyList() else answers(asked)
        queue.isNotEmpty() || mover.seat != seat -> emptyList()
        turn.stage == Stage.CHOOSING -> ready.map { Option(Pick.At(it.id)) { begun(it) } }
        turn.stage == Stage.ROLLING -> mainMoves()
        turn.stage == Stage.ROLLED -> uses()
        else -> emptyList()
    }
}

private fun Race.answers(asked: Deed.Asks): List<Option> {
    val none = Option(Pick.Says(if (asked.power == Racer.SUCKERFISH) "Stay" else "Not now")) { this }
    val all = optionsFor(asked) + listOf(none).filter { asked.power.power.isOptional }

    return all.map { option -> Option(option.pick) { option.does(copy(queue = queue.drop(1))) } }
}

/** A roll for each that has yet to, or one of both dice where one player has both racers. */
private fun Race.duelling(duel: Duel, seat: Seat): List<Option> {
    val rollers = listOf(duel.by, duel.against).filter { runners[it].seat == seat && it !in duel.rolled }

    return rollers.take(1).map { first ->
        Option(Pick.Roll(first)) { rollers.fold(this) { race, id -> race.thrown().let { (now, face) -> now.copy(duel = now.duel?.run { copy(rolled = rolled + (id to face)) }) } } }
    }
}

/** What the racer whose turn it is may do for its main move, which most can only roll for. */
private fun Race.mainMoves(): List<Option> {
    if (mover.isTripped) return listOf(Option(Pick.Says("Stand up")) { turning { copy(stage = Stage.ENDING) }.done(standing) })
    val guesses = if (powerOf(mover).guesses) (Die.faces - setOfNotNull(turn.guess)).map { Option(Pick.Face(it)) { turning { copy(guess = it) }.saying("$mover says it will roll a $it") } } else emptyList()

    return guesses + powerOf(mover).instead(this, mover) + Option(Pick.Roll(turn.up)) { rolled() }
}

/** What the racer that has just rolled may do with that: roll again, by its own power or another's, use it otherwise, or keep it. Nothing where it can only keep it. */
private fun Race.uses(): List<Option> {
    val face = checkNotNull(turn.face)
    val again = racing.filter { powerOf(it).rerolls(it, mover) > (turn.rerolled[it.id] ?: 0) }.map { from -> Option(Pick.Says(if (from.id == turn.up) "Reroll" else "Reroll by $from")) { rolledAgain(from) } }
    // One that is about to lose its move has no other use for it
    val isLost = face == 1 && racing.any { it.id != turn.up && powerOf(it) == Inchworm }
    val others = if (isLost) emptyList() else powerOf(mover).uses(face).map { use -> Option(Pick.Says(checkNotNull(use.word))) { using(use) } }

    return if (again.isEmpty() && others.isEmpty()) emptyList() else again + others + Option(Pick.Says("Keep the $face")) { using(Use(face)) }
}

/** Whether it waits for a player. */
internal val Race.isWaiting: Boolean get() = when {
    isOver -> false
    duel != null -> duel.rolled.size < 2
    picking != null -> true
    asked != null -> optionsFor(checkNotNull(asked)).isNotEmpty()
    queue.isNotEmpty() -> false
    else -> turn.stage == Stage.CHOOSING && ready.size > 1 || turn.stage == Stage.ROLLING || turn.stage == Stage.ROLLED && uses().isNotEmpty()
}

/** As it goes on by itself with nothing for anyone to see, up to where a player has something to say or something is to be seen. */
private tailrec fun Race.settled(): Race = when {
    isOver -> copy(queue = emptyList(), later = emptyList(), duel = null)
    isDrawing -> copy(drawn = deck.take(DRAWN), deck = deck.drop(DRAWN)).settled()
    isWaiting || duel != null -> this
    queue.isEmpty() -> staged().settled()
    asked != null -> copy(queue = queue.drop(1)).settled()
    queue.first() is Deed.Lands -> copy(queue = queue.drop(1)).told((queue.first() as Deed.Lands).events).settled()
    else -> this
}

/** The next thing to be seen, or null while it waits for a player or is over. */
internal fun Race.onward(): Race? {
    if (isOver || isWaiting) return null
    if (duel != null) return copy(duel = null, queue = queue + Deed.Asks(duel.by, Racer.DUELIST)).done(duel.deed(this)).settled()

    val rest = copy(queue = queue.drop(1))
    // Where this has happened with everyone just as they are, and nobody has rolled since, it would go on forever
    val now = runners.map { it.space to it.isTripped } to queue.first()
    if (now in trail) return rest.settled().let { it.onward() ?: it }

    return rest.copy(trail = trail + now).done(queue.first()).settled()
}

/** As [option] leaves it. */
internal fun Race.after(option: Option): Race = option.does(copy(walked = emptyMap(), cause = null)).settled()

/** On to the next stage, with whatever comes of that. */
private fun Race.staged(): Race = when (turn.stage) {
    Stage.READY -> turning { copy(stage = Stage.CHOOSING) }.told(listOf(Event.Started))
    // It may have been eaten before its first turn
    Stage.CHOOSING -> ready.singleOrNull()?.let { begun(it) } ?: passedOn()
    Stage.BEFORE -> beforeMainMove()
    Stage.ROLLING -> error("Nobody has rolled")
    Stage.ROLLED -> using(Use(checkNotNull(turn.face)))
    Stage.MOVING -> mainMove()
    Stage.ENDING -> when {
        later.isNotEmpty() -> copy(queue = later, later = emptyList())
        mover.isRacing -> turning { copy(stage = Stage.ENDED) }.told(listOf(Event.Ended(turn.up, turn.from)))
        else -> passedOn()
    }
    Stage.ENDED -> passedOn()
}

private fun Race.begun(runner: Runner): Race {
    val starts = if (runner.hasRun) emptyList() else powerOf(runner).starts(this, runner)

    return with(runner.id) { copy(hasRun = true) }.copy(turn = Turn(runner.id, Stage.BEFORE, from = runner.space, ledAlone = leaders.singleOrNull()?.id == runner.id), gone = gone + runner.id, next = null, queue = starts, trail = emptySet())
}

/** Its power does what it does before a main move, once each turn, though a Copycat may have another by then. Then it rolls, unless its power skips that. */
private fun Race.beforeMainMove(): Race {
    val held = heldBy(mover)

    return when {
        !mover.isRacing -> turning { copy(stage = Stage.ENDING) }
        held !in turn.used -> turning { copy(used = used + held) }.copy(queue = held.power.before(this, mover))
        !mover.isTripped && held.power.skips(this, mover) -> turning { copy(stage = Stage.ENDING) }.going(Deed.Stays(turn.up, turn.up, "$mover leads alone, and takes a nap"))
        else -> turning { copy(stage = Stage.ROLLING) }
    }
}

private val Race.standing get() = Deed.Stays(turn.up, null, "$mover stands up again")

private fun Race.thrown(): Pair<Race, Int> = Random(seed).let { random -> random.nextInt(1, 7).let { copy(seed = random.nextLong(), rolls = rolls + 1, trail = emptySet()) to it } }

private fun Race.rolled(): Race = thrown().let { (now, face) -> now.turning { copy(stage = Stage.ROLLED, face = face) }.saying("$mover rolls a $face") }

/** By the power of [from], which if it is a Dicemonger's own then moves before the roll is used. */
private fun Race.rolledAgain(from: Runner): Race {
    val again = turning { copy(rerolled = rerolled + (from.id to (rerolled[from.id] ?: 0) + 1)) }.rolled().told(listOf(Event.Happened(from.id)))

    return if (from.id == turn.up) again else again.going(Deed.Goes(mapOf(from.id to 1), null, "$from moves 1"))
}

/** Its player is done with the roll, or skipped it for something that is a main move too. */
internal fun Race.using(use: Use): Race =
    turning { copy(use = use, stage = Stage.MOVING) }.told(listOfNotNull(turn.face?.let { Event.Rolled(turn.up, it) }, use.word?.let { Event.Happened(turn.up) }))

/** Its power does [deed] in place of a main move. */
internal fun Race.insteadOfMoving(deed: Deed): Race = turning { copy(stage = Stage.ENDING) }.going(deed)

/** What it rolled or has instead, and what every power adds to that. */
private fun Race.mainMove(): Race {
    val ending = turning { copy(stage = Stage.ENDING) }
    val use = turn.use?.takeIf { mover.isRacing } ?: return ending
    // It may have since it rolled
    if (mover.isTripped) return ending.going(standing)

    val added = inOrder.map { it to powerOf(it).adds(this, it, mover) }.filter { (_, steps) -> steps != 0 }
    val steps = use.steps + added.sumOf { it.second }
    val sum = if (added.isEmpty() && use.steps == turn.face) "" else added.joinToString("", "${use.steps}", " = $steps") { (_, more) -> " ${if (more < 0) "−" else "+"} ${more.absoluteValue}" }
    // The pull of a Party Animal and what it adds are one power
    val helped = added.map { it.first.id }.filter { it != turn.up || powerOf(mover) != PartyAnimal }
    val move = Deed.Goes(mapOf(turn.up to steps), null, "$mover moves ${if (steps < 0) "back ${-steps}" else "$steps"}", helped)

    return ending.turning { copy(sum = sum) }.going(*listOfNotNull(move, Deed.Trips(listOf(turn.up), null).takeIf { use.trips }).toTypedArray())
}

/** To whoever is to go next, a racer at a time and then a player at a time. */
private fun Race.passedOn(): Race {
    val sent = next?.takeIf { runners[it.by].isRacing }

    return when {
        sent != null -> copy(gone = if (sent.extra) gone else runners.filter { it.seat == runners[sent.by].seat }.map { it.id }.toSet()).comingTo(runners[sent.by]).begun(runners[sent.by])
        ready.isNotEmpty() -> turning { copy(stage = Stage.CHOOSING) }
        else -> (inOrder.firstOrNull { it.seat != mover.seat } ?: inOrder.first()).let { copy(gone = emptySet()).comingTo(it) }
    }
}

/** It is the turn of whoever has [runner], who picks anew for a Copycat. */
private fun Race.comingTo(runner: Runner) = copy(turn = Turn(runner.id, Stage.CHOOSING), runners = runners.map { if (it.seat == runner.seat) it.copy(copies = null) else it })

/** With what comes of [events], all of which happened at once: first the spaces, ahead of anything that is waiting, and after that each power, from whoever's turn it is on clockwise. */
private fun Race.told(events: List<Event>): Race {
    val stopped = events.filterIsInstance<Event.Stopped>().map { it.who }
    val marked = inOrder.filter { it.id in stopped }.mapNotNull { runner ->
        when (val mark = track.marks[runner.space]) {
            is Mark.Arrow -> Deed.Goes(mapOf(runner.id to mark.steps), null, "The arrow moves $runner ${if (mark.steps < 0) "back" else "on"} ${mark.steps.absoluteValue}")
            Mark.Rock -> Deed.Trips(listOf(runner.id), null).takeIf { !runner.isTripped }
            Mark.Star -> Deed.Earns(runner.id, 1, null)
            null -> null
        }
    }
    val answers = inOrder.flatMap { runner -> events.flatMap { powerOf(runner).answers(this, runner, it) } }
    // However many come to a Duelist at once, it is asked once, and never between a roll and its move
    val (asks, others) = answers.withIndex().partition { it.value is Deed.Asks }
    val asked = asks.distinctBy { it.value }.filter { it.value !in queue + later }
    val isRolled = turn.stage == Stage.ROLLED || turn.stage == Stage.MOVING

    return copy(
        queue = marked + queue + (if (isRolled) others else (others + asked).sortedBy { it.index }).map { it.value },
        later = later + if (isRolled) asked.map { it.value } else emptyList(),
    )
}

/** [deed] done, unless whoever's power it is of has left the race. */
private fun Race.done(deed: Deed): Race {
    if (deed.by?.let { runners[it].isRacing } == false) return copy(walked = emptyMap(), cause = null)
    val now = copy(walked = emptyMap(), cause = deed.by)
    val happened = listOfNotNull(deed.by?.let(Event::Happened))

    return when (deed) {
        is Deed.Goes -> now.moved(deed)
        is Deed.Warps -> now.saying(deed.says).put(deed.to.filterKeys { runners[it].isRacing }, isMove = false, happened)
        is Deed.Trips -> {
            val tripped = deed.who.map(runners::get).filter { it.isRacing && !it.isTripped }

            if (tripped.isEmpty()) now else tripped.fold(now) { race, runner -> race.with(runner.id) { copy(isTripped = true) } }
                .saying(deed.by?.let { "${runners[it]} trips ${tripped.map { "$it" }.listed()}" } ?: "${tripped.first()} trips").told(happened)
        }
        is Deed.Earns -> {
            val seat = runners[deed.who].seat

            now.copy(bronze = bronze.with(seat, (bronze[seat.index] + deed.chips).coerceAtLeast(0))).saying("${runners[deed.who]} ${if (deed.chips > 0) "gets" else "loses"} ${points(deed.chips.absoluteValue)}").told(happened)
        }
        is Deed.Leaves -> if (!runners[deed.who].isRacing) now else now.with(deed.who) { copy(out = runners.count { it.out != null }) }.saying("${runners[deed.by]} eats ${runners[deed.who]}!").told(happened).lastOneIn()
        is Deed.Stays -> now.with(deed.who) { copy(isTripped = isTripped && deed.by != null) }.turning { copy(use = null) }.saying(deed.says).told(happened)
        is Deed.GoesNext -> if (!deed.extra && deed.by == following) now else now.copy(next = deed).saying("${runners[deed.by]} ${if (deed.extra) "was right, and goes again" else "goes next"}").told(happened)
        is Deed.Misses -> now.saying("${runners[deed.by]} said ${deed.guess}, and was wrong").told(happened)
        is Deed.Asks, is Deed.Lands -> error("$deed is nothing to see")
    }
}

internal fun points(count: Int) = if (count == 1) "1 point" else "$count points"

/** Whoever has the next turn if nothing changes that, or null where its player has more than one racer to choose from. */
private val Race.following: Int? get() = next?.by ?: ready.ifEmpty { inOrder.firstOrNull { it.seat != mover.seat }?.let { next -> racing.filter { it.seat == next.seat } }.orEmpty() }.singleOrNull()?.id

/** Where [runner] comes to in so many [steps], by which spaces, and how many taken spaces it did not count. */
private class Way(race: Race, runner: Runner, steps: Int) {
    val by = mutableListOf(runner.space)
    var skipped = 0

    /** Whether it would have gone on past the finish. */
    val overshoots: Boolean

    init {
        var left = steps.absoluteValue

        while (left > 0 && by.last() + steps.sign in START..FINISH) {
            by += by.last() + steps.sign
            if (race.powerOf(runner).skipsTaken && by.last() in START + 1 until FINISH && race.othersOn(by.last(), runner).isNotEmpty()) skipped++ else left--
        }

        overshoots = left > 0 && by.last() == FINISH
    }
}

private fun Race.moved(deed: Deed.Goes): Race {
    val ways = deed.steps.filterKeys { runners[it].isRacing }.mapValues { (id, steps) -> Way(this, runners[id], steps) }
    if (ways.isEmpty() && deed.steps.isNotEmpty()) return this

    // By who has everyone else finish exactly
    val held = ways.filterValues { it.overshoots }.keys.mapNotNull { id -> whose { wantsExact }.firstOrNull { it.id != id }?.let { id to it.id } }.toMap()
    val going = ways - held.keys
    val happened = listOfNotNull(deed.by) + deed.helped + held.values + going.flatMap { (id, way) -> List(way.skipped) { id } }
    val says = if (held.isEmpty()) deed.says else "${held.keys.map { "${runners[it]}" }.listed()} would go too far to finish, and can't move"

    val now = saying(says).put(going.mapValues { it.value.by.last() }, isMove = true, happened.map(Event::Happened), deed.along)
    val crowd = if (turn.stage == Stage.BEFORE && deed.by == turn.up) now.othersOn(now.mover.space, now.mover).size else turn.crowd

    return now.turning { copy(crowd = crowd) }.copy(walked = going.mapValues { it.value.by.toList() }.filter { (id, by) -> now.runners[id].space == by.last() })
}

/** With each racer on the space it is given, and nobody left on that of one that stands alone, and all that comes of that. One may have come [along] with another. */
private fun Race.put(to: Map<Int, Int>, isMove: Boolean, happened: List<Event>, along: Int? = null): Race {
    val (now, kept) = to.entries.fold(this) { race, (id, space) -> race.with(id) { copy(space = space) } }.apart()
    val moved = inOrder.map { it.id }.filter { now.runners[it].space != runners[it].space }
    val together = (moved + listOfNotNull(along)).groupBy { now.runners[it].space }.values.filter { it.size > 1 }.flatten()

    val events = moved.flatMap { id ->
        val (from, at) = runners[id].space to now.runners[id].space
        // Whoever was ahead of it and is behind it now, or the other way around, though it was only then put there
        val passed = if (isMove && id in to) now.racing.filter { it.id !in to && (runners[it.id].space - from).sign * (it.space - at).sign < 0 } else emptyList()

        passed.map { Event.Passed(id, it.id) } + Event.Stopped(id, id in together)
    }
    val follows = moved.filter { isMove && it in to }.flatMap { id -> now.whose { follows }.filter { it.id != id && it.space == runners[id].space }.map { Deed.Asks(it.id, Racer.SUCKERFISH, Followed(id, runners[id].space, now.runners[id].space)) } }

    val finished = moved.filter { now.runners[it].space == FINISH }.fold(now) { race, id -> race.finished(id) }.lastOneIn()
    val all = events + happened + kept.map(Event::Happened)
    val waiting = finished.queue.map { deed -> if (deed is Deed.Lands && along in together) Deed.Lands(deed.events.map { if (it is Event.Stopped && it.who == along) it.copy(together = true) else it }) else deed }

    val landed = finished.copy(queue = waiting)

    // A Copycat picks from those now in the lead before what this sets off
    return if (follows.isEmpty() && landed.picking == null) landed.told(all) else landed.copy(queue = follows + Deed.Lands(all) + waiting)
}

/** With whoever shares a space with one that stands alone put behind it, until nobody does, and who that was the power of each time. The one that has that power as its own comes before a Copycat. */
private fun Race.apart(): Pair<Race, List<Int>> {
    var now = this
    val kept = mutableListOf<Int>()

    while (true) {
        val alone = now.whose { standsAlone }.filter { it.space in START + 1 until FINISH }.sortedBy { it.held == Racer.COPYCAT }.firstOrNull { now.othersOn(it.space, it).isNotEmpty() } ?: return now to kept

        now = now.othersOn(alone.space, alone).fold(now) { race, other -> race.with(other.id) { copy(space = space - 1) } }
        kept += alone.id
    }
}

/** With the next place for [id]. If that is the first, a Mastermind that knew has the second. */
private fun Race.finished(id: Int): Race {
    if (isOver) return this
    val won = with(id) { copy(place = places.size + 1) }.copy(places = places + id).saying("${runners[id]} is ${if (places.isEmpty()) "first" else "second"}!")
    val knew = racing.firstOrNull { it.predicted == id && powerOf(it) == Mastermind }?.takeIf { places.isEmpty() } ?: return won

    return won.with(knew.id) { copy(place = place ?: 2) }.copy(places = listOf(id, knew.id)).saying("${runners[id]} is first, as $knew predicted!")
}

/** The last racer left has the next place at once. */
private fun Race.lastOneIn(): Race = racing.singleOrNull()?.takeIf { places.size < 2 }?.let { finished(it.id) } ?: this

/** What comes of it once both have rolled. */
private fun Duel.deed(race: Race): Deed {
    val winner = if (rolled.getValue(by) >= rolled.getValue(against)) by else against

    return Deed.Goes(mapOf(winner to 2), by, "${race.runners[winner]} wins the duel, and moves 2")
}
