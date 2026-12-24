package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.games.magicalathlete.Event.Ended
import com.sqftware.gamenight.games.magicalathlete.Event.Happened
import com.sqftware.gamenight.games.magicalathlete.Event.Passed
import com.sqftware.gamenight.games.magicalathlete.Event.Rolled
import com.sqftware.gamenight.games.magicalathlete.Event.Started
import com.sqftware.gamenight.games.magicalathlete.Event.Stopped
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.listed
import kotlin.math.absoluteValue
import kotlin.math.sign

private fun Runner.goes(steps: Int, by: Runner? = this) = Deed.Goes(mapOf(id to steps), by?.id, "$racer moves $steps")

/** With [who] on its space, whoever of the two has just come to it, and nobody else there. */
private fun Race.isPairedBy(event: Stopped) = !event.together && runners[event.who].let { it.isRacing && othersOn(it.space, it).size == 1 }

internal object Alchemist : Power() {
    override fun uses(face: Int) = if (face <= 2) Use(4, "Move 4") else null
}

internal object BabaYaga : Power() {
    override fun answers(race: Race, me: Runner, event: Event): List<Deed> {
        val stopped = (event as? Stopped)?.takeIf { !it.together }?.let { race.runners[it.who] } ?: return emptyList()
        val met = if (stopped.id == me.id) race.othersOn(me.space, me) else listOf(stopped).filter { it.space == me.space }

        return met.filter { !it.isTripped }.map { it.id }.ifEmpty { null }?.let { listOf(Deed.Trips(it, me.id)) }.orEmpty()
    }
}

internal object Banana : Power() {
    override fun answers(race: Race, me: Runner, event: Event) =
        if (event is Passed && event.other == me.id && !race.runners[event.who].isTripped) listOf(Deed.Trips(listOf(event.who), me.id)) else emptyList()
}

internal object Blimp : Power() {
    override fun adds(race: Race, me: Runner, mover: Runner) = if (mover.id != me.id) 0 else if (race.turn.from < SECOND_CORNER) 3 else -1
}

internal object Centaur : Power() {
    override fun answers(race: Race, me: Runner, event: Event) = if (event is Passed && event.who == me.id) {
        listOf(Deed.Goes(mapOf(event.other to -2), me.id, "$me kicks ${race.runners[event.other]} back 2"))
    } else {
        emptyList()
    }
}

internal object Cheerleader : Power() {
    override fun before(race: Race, me: Runner) = listOf(Deed.Asks(me.id, Racer.CHEERLEADER))

    override fun question(race: Race, me: Runner, asked: Deed.Asks) = "Move last place 2, then you 1?"

    override fun options(race: Race, me: Runner, asked: Deed.Asks) = listOf(
        Option(Pick.Says("Cheer")) {
            val cheered = last

            going(Deed.Goes(cheered.associate { it.id to 2 }, me.id, "$me cheers on ${cheered.map { "$it" }.listed()}"), me.goes(1, by = null))
        },
    )
}

internal object Coach : Power() {
    override fun adds(race: Race, me: Runner, mover: Runner) = if (mover.space == me.space) 1 else 0
}

/** It has the power of whoever leads, which is what [Race.powerOf] says. This is what it has while it leads alone, or has yet to pick. */
internal object Copycat : Power()

internal object Dicemonger : Power() {
    override fun rerolls(me: Runner, mover: Runner) = 1
}

internal object Duelist : Power() {
    override fun answers(race: Race, me: Runner, event: Event): List<Deed> {
        val isMet = when (event) {
            // On its player's own turn it is asked before its main move
            Started -> me.seat != race.mover.seat
            is Stopped -> event.who == me.id || race.runners[event.who].space == me.space
            else -> false
        }

        return if (isMet && race.othersOn(me.space, me).isNotEmpty()) listOf(Deed.Asks(me.id, Racer.DUELIST)) else emptyList()
    }

    override fun before(race: Race, me: Runner) = listOf(Deed.Asks(me.id, Racer.DUELIST))

    override fun question(race: Race, me: Runner, asked: Deed.Asks) = "Duel a racer on your space?"

    /** It may duel again as long as it is not alone. */
    override fun options(race: Race, me: Runner, asked: Deed.Asks) = race.othersOn(me.space, me).map { other ->
        Option(Pick.At(other.id)) { copy(duel = Duel(me.id, other.id), queue = queue + asked).saying("$me challenges $other to a duel!") }
    }
}

/** What comes of it once both have rolled. */
internal fun Duel.deed(race: Race): Deed {
    val winner = if (rolled.getValue(by) >= rolled.getValue(against)) by else against

    return Deed.Goes(mapOf(winner to 2), by, "${race.runners[winner]} wins the duel, and moves 2")
}

internal object Egg : Power() {
    override fun readies(race: Race, me: Runner) = listOf(Deed.Asks(me.id, Racer.EGG))

    override fun options(race: Race, me: Runner, asked: Deed.Asks) = race.deck.take(3).map { taken -> Option(Pick.Card(taken)) { copy(deck = deck.drop(3)).taking(me, taken) } }

    override val isOptional get() = false
}

internal object FlipFlop : Power() {
    override fun instead(race: Race, me: Runner) = (race.racing - me).map { other ->
        Option(Pick.At(other.id, "Swap")) { insteadOfMoving(Deed.Warps(mapOf(me.id to other.space, other.id to me.space), me.id, "$me swaps spaces with $other")) }
    }
}

internal object Genius : Power() {
    override fun instead(race: Race, me: Runner) = (Die.faces - setOfNotNull(race.turn.guess)).map { face ->
        Option(Pick.Face(face)) { turning { copy(guess = face) }.saying("$me says it will roll a $face") }
    }

    override fun answers(race: Race, me: Runner, event: Event) = if (event is Rolled && event.who == me.id && race.turn.guess != null) {
        listOf(if (event.face == race.turn.guess) Deed.GoesNext(me.id, extra = true) else Deed.Goes(emptyMap(), me.id, "$me said ${race.turn.guess}, and was wrong"))
    } else {
        emptyList()
    }
}

internal object Gunk : Power() {
    override fun adds(race: Race, me: Runner, mover: Runner) = if (mover.id == me.id) 0 else -1
}

internal object Hare : Power() {
    override fun adds(race: Race, me: Runner, mover: Runner) = if (mover.id == me.id) 2 else 0

    override fun before(race: Race, me: Runner) =
        if (race.leaders.singleOrNull() == me && !me.isTripped) listOf(Deed.Stays(me.id, me.id, "$me leads alone, and takes a nap")) else emptyList()
}

internal object Heckler : Power() {
    override fun answers(race: Race, me: Runner, event: Event) =
        if (event is Ended && (race.runners[event.who].space - event.from).absoluteValue <= 1) listOf(me.goes(2)) else emptyList()
}

internal object HugeBaby : Power() {
    override val standsAlone get() = true
}

internal object Hypnotist : Power() {
    override fun before(race: Race, me: Runner) = listOf(Deed.Asks(me.id, Racer.HYPNOTIST))

    override fun question(race: Race, me: Runner, asked: Deed.Asks) = "Warp a racer to your space?"

    override fun options(race: Race, me: Runner, asked: Deed.Asks) = race.racing.filter { it.space != me.space }.map { other ->
        Option(Pick.At(other.id)) { going(Deed.Warps(mapOf(other.id to me.space), me.id, "$me warps $other to its space")) }
    }
}

internal object Inchworm : Power() {
    override fun answers(race: Race, me: Runner, event: Event) = if (event is Rolled && event.who != me.id && event.face == 1) {
        listOf(Deed.Stays(event.who, me.id, "${race.runners[event.who]} rolled a 1, so $me goes instead"), me.goes(1, by = null))
    } else {
        emptyList()
    }
}

internal object Lackey : Power() {
    override fun answers(race: Race, me: Runner, event: Event) = if (event is Rolled && event.who != me.id && event.face == 6) listOf(me.goes(2)) else emptyList()
}

internal object Leaptoad : Power() {
    override val skipsTaken get() = true
}

internal object Legs : Power() {
    override fun instead(race: Race, me: Runner) = listOf(Option(Pick.Says("Move 5")) { using(Use(5, "Move 5")) })
}

internal object LovableLoser : Power() {
    override fun before(race: Race, me: Runner) = if (race.last.singleOrNull()?.id == me.id) listOf(Deed.Earns(me.id, 1, me.id)) else emptyList()
}

internal object Magician : Power() {
    override fun rerolls(me: Runner, mover: Runner) = if (mover.id == me.id) 2 else 0
}

internal object Mastermind : Power() {
    override fun before(race: Race, me: Runner) = if (me.hasRun) emptyList() else listOf(Deed.Asks(me.id, Racer.MASTERMIND))

    override fun question(race: Race, me: Runner, asked: Deed.Asks) = "Which racer will win?"

    override fun options(race: Race, me: Runner, asked: Deed.Asks) = race.racing.map { other ->
        Option(Pick.At(other.id)) { with(me.id) { copy(predicted = other.id) }.saying("$me predicts that $other will win") }
    }

    override val isOptional get() = false
}

internal object Mouth : Power() {
    override fun answers(race: Race, me: Runner, event: Event) =
        if (event is Stopped && event.who == me.id && race.isPairedBy(event)) listOf(Deed.Leaves(race.othersOn(me.space, me).single().id, me.id)) else emptyList()
}

internal object PartyAnimal : Power() {
    override fun before(race: Race, me: Runner): List<Deed> {
        val steps = (race.racing - me).associate { it.id to (me.space - it.space).sign }.filterValues { it != 0 }

        return listOf(Deed.Goes(steps, me.id, if (steps.isEmpty()) "$me has everyone here already" else "Everyone moves 1 toward $me"))
    }

    override fun adds(race: Race, me: Runner, mover: Runner) = if (mover.id == me.id) race.turn.crowd else 0
}

internal object RocketScientist : Power() {
    override fun uses(face: Int) = Use(face * 2, "Move ${face * 2} and trip", trips = true)
}

internal object Romantic : Power() {
    override fun answers(race: Race, me: Runner, event: Event) = if (event is Stopped && race.isPairedBy(event)) listOf(me.goes(2)) else emptyList()
}

internal object Scoocher : Power() {
    override fun answers(race: Race, me: Runner, event: Event) = if (event is Happened && event.who != me.id) listOf(me.goes(1)) else emptyList()
}

internal object Sisyphus : Power() {
    override fun readies(race: Race, me: Runner) = listOf(Deed.Earns(me.id, 4, me.id))

    override fun answers(race: Race, me: Runner, event: Event) = if (event is Rolled && event.who == me.id && event.face == 6) {
        listOfNotNull(
            Deed.Stays(me.id, null, "$me rolled a 6!"),
            Deed.Warps(mapOf(me.id to START), me.id, "$me warps back to Start"),
            Deed.Earns(me.id, -1, null).takeIf { race.bronze[me.seat.index] > 0 },
        )
    } else {
        emptyList()
    }
}

internal object Skipper : Power() {
    override fun answers(race: Race, me: Runner, event: Event) = if (event is Rolled && event.face == 1) listOf(Deed.GoesNext(me.id, extra = false)) else emptyList()
}

internal object Stickler : Power() {
    override val wantsExact get() = true
}

internal object Suckerfish : Power() {
    override val follows get() = true

    override fun question(race: Race, me: Runner, asked: Deed.Asks) = "Go along with ${asked.move?.let { race.runners[it.who] }}?"

    override fun options(race: Race, me: Runner, asked: Deed.Asks): List<Option> {
        val (who, from, to) = checkNotNull(asked.move)
        val followed = race.runners[who]

        return if (me.space != from) emptyList() else listOf(Option(Pick.Says("Follow $followed")) { going(Deed.Goes(mapOf(me.id to to - from), me.id, "$me goes along with $followed", along = who)) })
    }
}

internal object ThirdWheel : Power() {
    override fun before(race: Race, me: Runner) = listOf(Deed.Asks(me.id, Racer.THIRD_WHEEL))

    override fun question(race: Race, me: Runner, asked: Deed.Asks) = "Warp to two other racers?"

    override fun options(race: Race, me: Runner, asked: Deed.Asks) = race.racing.groupBy { it.space }.filter { (space, there) -> there.size == 2 && space != me.space }.keys.map { space ->
        Option(Pick.To(space)) { going(Deed.Warps(mapOf(me.id to space), me.id, "$me makes it three")) }
    }
}

internal object Twin : Power() {
    override fun readies(race: Race, me: Runner) = listOf(Deed.Asks(me.id, Racer.TWIN))

    override fun options(race: Race, me: Runner, asked: Deed.Asks) = race.champions.map { taken -> Option(Pick.Card(taken)) { taking(me, taken) } }
}
