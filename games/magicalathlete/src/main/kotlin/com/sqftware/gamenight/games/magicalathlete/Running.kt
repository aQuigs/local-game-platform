package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.signed
import com.sqftware.gamenight.table.with
import kotlin.math.absoluteValue
import kotlin.math.sign
import kotlin.random.Random

internal fun Race.saying(what: String) = copy(said = Notice(what))

/** With [deeds] to do before anything else that is waiting. */
internal fun Race.going(vararg deeds: Deed) = copy(queue = deeds.toList() + queue)

internal fun Race.turning(change: Turn.() -> Turn) = copy(turn = turn.change())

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
internal val Race.picking get() = racing.firstOrNull { turn.stage != Stage.READY && heldBy(it) == Racer.COPYCAT && toCopy(it).size > 1 }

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
        turn.stage == Stage.CHOOSING -> ready.takeIf { it.size > 1 }.orEmpty().map { Option(Pick.At(it.id)) { begun(it) } }
        turn.stage == Stage.ROLLING -> mainMoves()
        turn.stage == Stage.ROLLED -> uses()
        else -> emptyList()
    }
}

/** What the power that asks has its player choose from, which is nothing once its racer has another. */
internal fun Race.answers(asked: Deed.Asks): List<Option> {
    val me = runners[asked.by]
    val power = asked.power.power
    val options = if (me.isRacing && heldBy(me) == asked.power) power.options(this, me, asked) else emptyList()
    if (options.isEmpty()) return emptyList()
    val none = Option(Pick.Says(if (asked.move == null) "Not now" else "Stay")) { this }

    return (options + listOf(none).filter { power.isOptional }).map { option -> Option(option.pick) { option.does(copy(queue = queue.drop(1))) } }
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
    if (mover.isTripped) return listOf(Option(Pick.Says(MagicalAthlete.standUp.word)) { turning { copy(stage = Stage.ENDING) }.done(standing) })

    return powerOf(mover).instead(this, mover) + Option(Pick.Roll(turn.up)) { rolled() }
}

/** What the racer that has just rolled may do with that: roll again, by its own power or another's, use it otherwise, or keep it. Nothing where it can only keep it. */
private fun Race.uses(): List<Option> {
    val face = checkNotNull(turn.face)
    val again = racing.filter { powerOf(it).rerolls(it, mover) > (turn.rerolled[it.id] ?: 0) }.map { from -> Option(Pick.Says(if (from.id == turn.up) "Reroll" else "Reroll by $from")) { rolledAgain(from) } }
    // One that is about to lose its move to another has no other use for it
    val isLost = racing.any { other -> powerOf(other).answers(this, other, Event.Rolled(turn.up, face)).any { it is Deed.Stays && it.who == turn.up } }
    val others = listOfNotNull(powerOf(mover).uses(face).takeUnless { isLost }).map { use -> Option(Pick.Says(checkNotNull(use.word))) { using(use) } }

    return if (again.isEmpty() && others.isEmpty()) emptyList() else again + others + Option(Pick.Says("Keep the $face")) { using(Use(face)) }
}

/** Whether it waits for a player. */
internal val Race.isWaiting get() = seats(bronze.size).any { optionsOf(it).isNotEmpty() }

/** As it goes on by itself with nothing for anyone to see, up to where a player has something to say or something is to be seen. */
private tailrec fun Race.settled(): Race = when {
    isOver -> copy(queue = emptyList(), later = emptyList(), duel = null)
    isWaiting || duel != null -> this
    queue.isEmpty() -> staged().settled()
    asked != null -> copy(queue = queue.drop(1)).settled()
    queue.first() is Deed.Lands -> copy(queue = queue.drop(1)).told((queue.first() as Deed.Lands).events).settled()
    else -> this
}

/** The next thing to be seen, or null while it waits for a player or is over. */
internal fun Race.onward(): Race? {
    if (isOver || isWaiting) return null
    if (duel != null) return copy(duel = null).done(duel.deed(this)).settled()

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
    Stage.READY -> turning { copy(stage = Stage.CHOOSING) }.going(Deed.Lands(listOf(Event.Started)))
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

private fun Race.begun(runner: Runner) = copy(turn = Turn(runner.id, Stage.BEFORE, from = runner.space), gone = gone + runner.id, next = null, queue = emptyList(), trail = emptySet())

/** Its power does what it does before a main move, once each turn, though a Copycat may have another by then. Then it rolls. */
private fun Race.beforeMainMove(): Race {
    val held = heldBy(mover)

    return when {
        !mover.isRacing -> turning { copy(stage = Stage.ENDING) }
        held !in turn.used -> with(turn.up) { copy(hasRun = true) }.turning { copy(used = used + held) }.copy(queue = held.power.before(this, mover))
        else -> turning { copy(stage = Stage.ROLLING) }
    }
}

private val Race.standing get() = Deed.Stays(turn.up, null, "$mover stands up again")

private fun Race.thrown(): Pair<Race, Int> = Random(seed).let { random -> Die.faces.random(random).let { copy(seed = random.nextLong(), rolls = rolls + 1, trail = emptySet()) to it } }

private fun Race.rolled(): Race = thrown().let { (now, face) -> now.turning { copy(stage = Stage.ROLLED, face = face) }.saying("$mover rolls a $face") }

/** By the power of [from], which if it is a Dicemonger's own then moves before the roll is used. */
private fun Race.rolledAgain(from: Runner): Race {
    val again = turning { copy(rerolled = rerolled + (from.id to (rerolled[from.id] ?: 0) + 1)) }.rolled().copy(cause = from.id).told(listOf(Event.Happened(from.id)))

    return if (from.id == turn.up) again else again.going(Deed.Goes(mapOf(from.id to 1), null, "$from moves 1"))
}

/** Its player is done with the roll, or skipped it for something that is a main move too. */
internal fun Race.using(use: Use): Race =
    turning { copy(use = use, stage = Stage.MOVING) }.copy(cause = turn.up.takeIf { use.word != null }).told(listOfNotNull(turn.face?.let { Event.Rolled(turn.up, it) }, use.word?.let { Event.Happened(turn.up) }))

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
    // Beside the die, if it rolled one
    val tally = when (turn.face) {
        null, steps -> ""
        use.steps -> (steps - use.steps).signed
        else -> "= $steps"
    }
    // The pull of a Party Animal and what it adds are one power
    val helped = added.map { it.first.id }.filter { it != turn.up || powerOf(mover) != PartyAnimal }
    val move = Deed.Goes(mapOf(turn.up to steps), null, "$mover moves ${if (steps < 0) "back ${-steps}" else "$steps"}", helped)

    return ending.turning { copy(tally = tally) }.going(*listOfNotNull(move, Deed.Trips(listOf(turn.up), null).takeIf { use.trips }).toTypedArray())
}

/** To whoever is to go next, a racer at a time and then a player at a time. */
private fun Race.passedOn(): Race {
    val sent = next?.takeIf { runners[it.by].isRacing }

    return when {
        sent != null -> copy(gone = if (sent.extra) gone else runners.filter { it.seat == runners[sent.by].seat }.map { it.id }.toSet()).comingTo(runners[sent.by]).begun(runners[sent.by])
        ready.isNotEmpty() -> turning { copy(stage = Stage.CHOOSING) }
        else -> copy(gone = emptySet()).comingTo(afterThem)
    }
}

/** The first of the next player's, or of the same one's again if nobody else is left. */
private val Race.afterThem get() = inOrder.firstOrNull { it.seat != mover.seat } ?: inOrder.first()

/** Whether [runner] would have the next turn anyway, or its player would and could give it to it. */
private fun Race.isNext(runner: Runner) = if (next != null) next.by == runner.id else if (ready.isNotEmpty()) ready.singleOrNull() == runner else afterThem.seat == runner.seat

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
    val asks = mutableSetOf<Deed>()
    // However many come to a Duelist at once, it is asked once
    val answers = inOrder.flatMap { runner -> events.flatMap { powerOf(runner).answers(this, runner, it) } }.filter { it !is Deed.Asks || it !in queue + later && asks.add(it) }
    // And never between a roll and its move
    val (held, now) = answers.partition { it is Deed.Asks && (turn.stage == Stage.ROLLED || turn.stage == Stage.MOVING) }

    return copy(queue = marked + queue + now, later = later + held)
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

            now.copy(bronze = bronze.with(seat, bronze[seat.index] + deed.chips)).saying("${runners[deed.who]} ${if (deed.chips > 0) "gets" else "loses"} ${points(deed.chips.absoluteValue)}").told(happened)
        }
        is Deed.Leaves -> if (!runners[deed.who].isRacing) now else now.with(deed.who) { copy(out = runners.count { it.out != null }) }.saying("${runners[deed.by]} eats ${runners[deed.who]}!").told(happened).lastOneIn()
        is Deed.Stays -> now.with(deed.who) { copy(isTripped = isTripped && deed.by != null) }.turning { copy(use = null, stage = if (stage == Stage.BEFORE) Stage.ENDING else stage) }.saying(deed.says).told(happened)
        is Deed.GoesNext -> if (!deed.extra && isNext(runners[deed.by])) now else now.copy(next = deed).saying("${runners[deed.by]} ${if (deed.extra) "was right, and goes again" else "goes next"}").told(happened)
        is Deed.Asks, is Deed.Lands -> error("$deed is nothing to see")
    }
}

internal fun points(count: Int) = "${Count(count, "point", "points")}"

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
    // One that an arrow is about to move from there too has no need to go along
    val carried = queue.filterIsInstance<Deed.Goes>().filter { it.by == null }.flatMap { it.steps.keys }
    val follows = moved.filter { isMove && it in to }.flatMap { id ->
        now.whose { follows }.filter { it.id != id && it.id !in carried && it.space == runners[id].space }.map { Deed.Asks(it.id, now.heldBy(it), Followed(id, runners[id].space, now.runners[id].space)) }
    }

    val finished = moved.filter { now.runners[it].space == FINISH }.fold(now) { race, id -> race.finished(id) }.lastOneIn()
    val all = events + happened + kept.map(Event::Happened)
    // What comes of a move along with another is seen to with what comes of that, in the order that racers act
    val landing = if (along == null) null else finished.queue.filterIsInstance<Deed.Lands>().firstOrNull()
    val landed = Deed.Lands(landing?.events.orEmpty().map { if (it is Event.Stopped && it.who == along && along in together) it.copy(together = true) else it } + all)

    return finished.copy(queue = follows + if (landing == null) listOf(landed) + finished.queue else finished.queue.map { if (it === landing) landed else it })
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
    // By who leads now that this one has finished, and of two that knew, the one whose own power it is
    val knew = (won.racing + won.runners[id]).filter { it.predicted == id && won.powerOf(it) == Mastermind }.minByOrNull { it.held == Racer.COPYCAT }?.takeIf { places.isEmpty() } ?: return won

    return won.with(knew.id) { copy(place = place ?: 2) }.copy(places = listOf(id, knew.id)).saying("${runners[id]} is first, as $knew predicted!")
}

/** The last racer left has the next place at once. */
private fun Race.lastOneIn(): Race = racing.singleOrNull()?.takeIf { places.size < 2 }?.let { finished(it.id) } ?: this
