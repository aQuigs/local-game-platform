package com.sqftware.gamenight.games.magicalathlete

/** What has just happened in a race, for every power to make of what it will. */
sealed interface Event {
    /** Everyone is on Start, before the first turn. */
    data object Started : Event

    /** [who] rolled [face] for its main move, and keeps it. */
    data class Rolled(val who: Int, val face: Int) : Event

    /** [who] started a move on one side of [other] and ended it on the other. */
    data class Passed(val who: Int, val other: Int) : Event

    /** [who] came to a space, by itself or [together] with another that did at the same time. */
    data class Stopped(val who: Int, val together: Boolean) : Event

    data class Ended(val who: Int, val from: Int) : Event

    /** The power of [who] made a difference. */
    data class Happened(val who: Int) : Event
}

/** What is yet to happen in a race: by the power of the racer [by], or where that is null by a roll, the track or what a power has done before. It [says] so as it does. */
sealed interface Deed {
    val by: Int?

    /** Each moves so many [steps], all at once. In a main move, those that [helped] added to it. It may go [along] with another that has just moved. */
    data class Goes(val steps: Map<Int, Int>, override val by: Int?, val says: String, val helped: List<Int> = emptyList(), val along: Int? = null) : Deed

    /** What comes of a move is seen to, once everyone who may go along has said whether they do. */
    data class Lands(val events: List<Event>) : Deed {
        override val by get() = null
    }

    /** Each is put on the space it is given, all at once. */
    data class Warps(val to: Map<Int, Int>, override val by: Int, val says: String) : Deed

    data class Trips(val who: List<Int>, override val by: Int?) : Deed

    /** It takes so many bronze chips, or gives them back. */
    data class Earns(val who: Int, val chips: Int, override val by: Int?) : Deed

    data class Leaves(val who: Int, override val by: Int) : Deed

    /** It has no main move this turn, and if it is because it had tripped, it stands up instead. */
    data class Stays(val who: Int, override val by: Int?, val says: String) : Deed

    /** It has the next turn: one more, or where that is not [extra], in place of all those before it. */
    data class GoesNext(override val by: Int, val extra: Boolean) : Deed

    /** What Genius said it would roll was wrong. */
    data class Misses(override val by: Int, val guess: Int) : Deed

    /** Its player decides what to do with its [power], which is lost on it once it has another: for a Suckerfish, on which move to go along. */
    data class Asks(override val by: Int, val power: Racer, val move: Followed? = null) : Deed
}

/** A move that [who] made, on which another may go along. */
data class Followed(val who: Int, val from: Int, val to: Int)

/** What a player says, or points at, to choose something. */
internal sealed interface Pick {
    data class Says(val word: String) : Pick

    /** A racer: by touching it, or where there is a [word], by that once it is touched. */
    data class At(val runner: Int, val word: String? = null) : Pick

    data class To(val space: Int) : Pick

    data class Card(val racer: Racer) : Pick

    data class Face(val face: Int) : Pick

    data class Roll(val runner: Int) : Pick
}

internal class Option(val pick: Pick, val does: Race.() -> Race)

/**
 * What a racer can do that others cannot: nothing here, but for what each has of its own in this file's neighbor. [Race.powerOf] says which one a runner has
 * now, who is `me` to it.
 */
internal abstract class Power {
    /** Whether it counts only the spaces that nobody else is on as it moves. */
    open val skipsTaken: Boolean get() = false

    /** Whether nobody else can be on its space, but for Start. */
    open val standsAlone: Boolean get() = false

    /** Whether others can only finish by moving as far as they need and no farther. */
    open val wantsExact: Boolean get() = false

    /** Whether it can go along with one that moves off its space. */
    open val follows: Boolean get() = false

    /** Whether its player may say what it is about to roll. */
    open val guesses: Boolean get() = false

    /** What happens before the race. */
    open fun readies(race: Race, me: Runner): List<Deed> = emptyList()

    /** What happens as its first turn starts. */
    open fun starts(race: Race, me: Runner): List<Deed> = emptyList()

    /** What happens before each of its main moves. */
    open fun before(race: Race, me: Runner): List<Deed> = emptyList()

    /** What its player can choose where they are [asked], and whether they may also choose nothing. */
    open fun options(race: Race, me: Runner, asked: Deed.Asks): List<Option> = emptyList()

    open val isOptional: Boolean get() = true

    /** What its player can do in place of rolling for its main move. */
    open fun instead(race: Race, me: Runner): List<Option> = emptyList()

    /** Whether it skips its main move. */
    open fun skips(race: Race, me: Runner): Boolean = false

    /** How often in a turn it lets [mover] roll again. */
    open fun rerolls(me: Runner, mover: Runner): Int = 0

    /** What else its player can use a roll of [face] for. */
    open fun uses(face: Int): List<Use> = emptyList()

    /** What it adds to the main move that [mover] is about to make. */
    open fun adds(race: Race, me: Runner, mover: Runner): Int = 0

    /** What it makes of anything that happens in the race. */
    open fun answers(race: Race, me: Runner, event: Event): List<Deed> = emptyList()
}
