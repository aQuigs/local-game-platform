package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seats
import kotlin.random.Random

private val SEEDS = (1..6).associateWith { face -> generateSequence(0L) { it + 1 }.first { Die.faces.random(Random(it)) == face } }

/** A race at the start of the first one's turn, with each at its space, and a seat for each unless there are only so many [players]. */
internal fun race(vararg at: Pair<Racer, Int>, track: Track = Track.MILD_MILE, players: Int = at.size, tripped: Set<Racer> = emptySet(), deck: List<Racer> = emptyList(), champions: List<Racer> = emptyList()): Race {
    val each = at.size / players
    val runners = at.mapIndexed { id, (racer, space) -> Runner(id, Seat(id / each), racer, space = space, isTripped = racer in tripped, hasRun = true) }

    return Race(track, runners, bronze = List(players) { 0 }, deck = deck, champions = champions, seed = 0, turn = Turn(0, Stage.CHOOSING)).after(Option(Pick.Says("")) { this }).goingOn()
}

/** Each step of what happens by itself, up to where a player is asked something. */
internal fun Race.steps(): List<Race> = generateSequence(this) { it.onward() }.toList()

internal fun Race.goingOn() = steps().last()

internal fun Race.options() = seats(bronze.size).flatMap { optionsOf(it) }

internal fun Race.words() = options().mapNotNull { (it.pick as? Pick.Says)?.word }

/** With this picked, but nothing that comes of it yet. */
internal fun Race.picking(pick: Pick): Race = after(options().singleOrNull { it.pick == pick } ?: error("$pick is not among ${options().map { it.pick }}"))

internal fun Race.say(word: String) = picking(Pick.Says(word)).goingOn()

internal fun Race.touch(racer: Racer) = after(options().single { (it.pick as? Pick.At)?.runner == runner(racer).id }).goingOn()

/** The next roll comes to [face]. */
internal fun Race.loaded(face: Int) = copy(seed = SEEDS.getValue(face))

internal fun Race.roll(face: Int) = loaded(face).let { now -> now.after(now.options().first { it.pick is Pick.Roll }).goingOn() }

internal fun Race.runner(racer: Racer) = runners.first { it.racer == racer }

internal operator fun Race.get(racer: Racer) = runner(racer).space

internal fun Race.bronzeOf(racer: Racer) = bronze[runner(racer).seat.index]

/** Each of these has said who will win. */
internal fun Race.predicting(vararg who: Pair<Racer, Racer>) = copy(runners = runners.map { it.copy(predicted = who.toMap()[it.racer]?.let { won -> runner(won).id }) })

/** At the start of the race, which this one starts. */
internal fun Race.starting(first: Racer) = copy(turn = Turn(runner(first).id, Stage.READY), gone = emptySet()).readied().goingOn()
