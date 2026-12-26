package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.table.Seat
import kotlinx.serialization.Serializable

/** What someone may pick. */
@Serializable
sealed interface Option {
    @Serializable
    data class Who(val seat: Seat) : Option

    @Serializable
    data class Word(val text: String) : Option

    /** An event that lies on the table, or in the hand of its [holder]. */
    @Serializable
    data class Card(val event: Event, val holder: Seat? = null) : Option
}

/** An [event] that [by] drew or played, to answer a [deed] if there was one, as it is played on with what its questions were [answered] so far. */
@Serializable
data class Case(val event: Event, val by: Seat, val answered: List<Option> = emptyList(), val each: Map<Seat, Option> = emptyMap(), val deed: Deed? = null) {
    val step: Int get() = answered.size
    val last: Option? get() = answered.lastOrNull()

    /** Whom the last answer, or the one [at] a step, was. */
    fun who(at: Int = answered.lastIndex): Seat = (answered[at] as Option.Who).seat

    fun isLast(word: String): Boolean = last == Option.Word(word)

    /** Those of [each] who said [word]. */
    fun whoSaid(word: String): Set<Seat> = each.filterValues { it == Option.Word(word) }.keys

    fun told(option: Option, each: Map<Seat, Option> = emptyMap()): Case = copy(answered = answered + option, each = each)
}

/** Why something is asked. */
@Serializable
sealed interface Matter {
    @Serializable
    data class Of(val case: Case) : Matter

    /** Several contributed the most. */
    @Serializable
    data object Tie : Matter

    /** Several could have the next seat on the rocket, or it is the Executor's to give. */
    @Serializable
    data object Seat : Matter

    /** Whom the first to get a seat throws overboard. */
    @Serializable
    data object Overboard : Matter

    /** Whether [accused] did what [event] forbids. */
    @Serializable
    data class Charge(val event: Event, val accused: com.sqftware.gamenight.table.Seat) : Matter
}

/** When a question is settled. */
enum class Settling {
    /** By the first to answer. */
    FIRST,

    /** Once each has answered for themselves. */
    EACH,

    /** By most votes, all cast at once, and again in a tie. */
    MOST,

    /** Once everyone agrees. */
    ALL,
}

/** Something to be settled before play goes on. */
@Serializable
sealed interface Ask {
    /** Whoever can settle it. */
    val awaited: Set<Seat>

    /** Whoever of them has yet to decide. */
    val deciding: Set<Seat> get() = awaited

    /** Whether any one of several settles it, so that nobody in particular holds it up. */
    val isAnyones: Boolean get() = false

    /** What it is about, if that is an event under way. */
    val case: Case? get() = null

    /** A public event lies open while [Case.by] reads it aloud. */
    @Serializable
    data class Read(override val case: Case) : Ask {
        override val awaited get() = setOf(case.by)
    }

    /** One of the [options] is to be picked by those [of] whom it is [asks]ed, who have been [tied] so often. Once a vote is in, everyone sees it for so many seconds more, in which it may still be swayed to [outcome]. One that [isForOthers] nobody picks themselves for, but where there are only two. */
    @Serializable
    data class Pick(
        val matter: Matter,
        val of: Set<Seat>,
        val options: List<Option>,
        val settling: Settling,
        val asks: String,
        val picks: Map<Seat, Option> = emptyMap(),
        val tied: Int = 0,
        val outcome: Option? = null,
        val wait: Int = 0,
        val isForOthers: Boolean = false,
    ) : Ask {
        override val case get() = (matter as? Matter.Of)?.case
        override val awaited get() = if (outcome != null) emptySet() else if (settling == Settling.ALL) of else of - picks.keys
        override val deciding get() = if (outcome != null) emptySet() else of - picks.keys
        override val isAnyones get() = settling == Settling.FIRST && of.size > 1

        fun optionsFor(seat: Seat): List<Option> = if (isForOthers && options.size > 2) options - Option.Who(seat) else options
    }

    /** Tokens go one at a time, so many more from or to each that [owed] says: to the bag, to themselves from any of those [with], or to any of those. With a [token], only of that. */
    @Serializable
    data class Tokens(override val case: Case, val way: Way, val owed: Map<Seat, Int>, val with: Set<Seat> = emptySet(), val token: Token? = null, val mayStop: Boolean = false) : Ask {
        override val awaited get() = owed.keys
        override val isAnyones get() = way == Way.LOOT
    }

    /** A nuke that [by] launched lands on [at] in so many seconds. */
    @Serializable
    data class Falling(val by: Seat, val at: Seat, val wait: Int = 5) : Ask {
        override val awaited get() = emptySet<Seat>()
    }
}

enum class Way {
    DISCARD,
    TAKE,

    /** As [TAKE], but by everyone at once until nothing is left. */
    LOOT,
    GIVE,
}
