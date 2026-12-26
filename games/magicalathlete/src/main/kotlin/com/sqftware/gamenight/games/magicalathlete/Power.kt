package com.sqftware.gamenight.games.magicalathlete

import kotlinx.serialization.Serializable

/** What has just happened in a race, for every power to make of what it will. */
@Serializable
sealed interface Event {
    /** Everyone is on Start, before the first turn. */
    @Serializable
    data object Started : Event

    /** [who] rolled [face] for its main move, and keeps it. */
    @Serializable
    data class Rolled(val who: Int, val face: Int) : Event

    /** [who] started a move on one side of [other] and ended it on the other. */
    @Serializable
    data class Passed(val who: Int, val other: Int) : Event

    /** [who] came to a space, by itself or [together] with another that did at the same time. */
    @Serializable
    data class Stopped(val who: Int, val together: Boolean) : Event

    @Serializable
    data class Ended(val who: Int, val from: Int) : Event

    /** The power of [who] made a difference. */
    @Serializable
    data class Happened(val who: Int) : Event
}

/** What is yet to happen in a race: by the power of the racer [by], or where that is null by a roll, the track or what a power has done before. It [says] so as it does. */
@Serializable
sealed interface Deed {
    val by: Int?

    /** Each moves so many [steps], all at once. In a main move, those that [helped] added to it. It may go [along] with another that has just moved. */
    @Serializable
    data class Goes(val steps: Map<Int, Int>, override val by: Int?, val says: String, val helped: List<Int> = emptyList(), val along: Int? = null) : Deed

    /** What comes of a move or of the start is seen to, once a Copycat has picked and everyone who may go along has said whether they do. */
    @Serializable
    data class Lands(val events: List<Event>) : Deed {
        override val by get() = null
    }

    /** Each is put on the space it is given, all at once. */
    @Serializable
    data class Warps(val to: Map<Int, Int>, override val by: Int, val says: String) : Deed

    @Serializable
    data class Trips(val who: List<Int>, override val by: Int?) : Deed

    /** It takes so many bronze chips, or gives them back. */
    @Serializable
    data class Earns(val who: Int, val chips: Int, override val by: Int?) : Deed

    @Serializable
    data class Leaves(val who: Int, override val by: Int) : Deed

    /** It has no main move this turn, and if that is by no power but because it had tripped, it stands up instead. */
    @Serializable
    data class Stays(val who: Int, override val by: Int?, val says: String) : Deed

    /** It has the next turn: one more, or where that is not [extra], in place of all those before it. */
    @Serializable
    data class GoesNext(override val by: Int, val extra: Boolean) : Deed

    /** Its player decides what to do with its [power], which is lost on it once it has another: for a Suckerfish, on which move to go along. */
    @Serializable
    data class Asks(override val by: Int, val power: Racer, val move: Followed? = null) : Deed
}

/** A move that [who] made, on which another may go along. */
@Serializable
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

    /** What happens before the race. */
    open fun readies(race: Race, me: Runner): List<Deed> = emptyList()

    /** What happens before each of its main moves, or only the first, before which it [has not run][Runner.hasRun]. */
    open fun before(race: Race, me: Runner): List<Deed> = emptyList()

    /** What its player is [asked], and can choose, and whether they may also choose nothing. */
    open fun question(race: Race, me: Runner, asked: Deed.Asks): String = "Whose power does $me have?"

    open fun options(race: Race, me: Runner, asked: Deed.Asks): List<Option> = emptyList()

    open val isOptional: Boolean get() = true

    /** What its player can do before rolling for its main move, or in place of that. */
    open fun instead(race: Race, me: Runner): List<Option> = emptyList()

    /** How often in a turn it lets [mover] roll again. */
    open fun rerolls(me: Runner, mover: Runner): Int = 0

    /** What else its player can use a roll of [face] for. */
    open fun uses(face: Int): Use? = null

    /** What it adds to the main move that [mover] is about to make. */
    open fun adds(race: Race, me: Runner, mover: Runner): Int = 0

    /** What it makes of anything that happens in the race. */
    open fun answers(race: Race, me: Runner, event: Event): List<Deed> = emptyList()
}
