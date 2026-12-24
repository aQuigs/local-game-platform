package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.table.Seat

/** What someone may pick. */
sealed interface Option {
    data class Who(val seat: Seat) : Option

    data class Word(val text: String) : Option

    /** An event that lies on the table, or where it [isHeld] in someone's hand, the one at [position] of theirs. */
    data class Card(val event: Event, val holder: Seat? = null, val position: Int = 0) : Option
}

/** An [event] that [by] drew or played, to answer a [deed] if there was one, as it is played on with what its questions were [answered] so far. One [isLater] that has lain on the table since. */
data class Case(val event: Event, val by: Seat, val answered: List<Option> = emptyList(), val each: Map<Seat, Option> = emptyMap(), val isLater: Boolean = false, val deed: Deed? = null) {
    val step: Int get() = answered.size
    val last: Option? get() = answered.lastOrNull()

    /** Whom the last answer, or the one [at] a step, was. */
    fun who(at: Int = answered.lastIndex): Seat = (answered[at] as Option.Who).seat

    fun isLast(word: String): Boolean = last == Option.Word(word)

    fun told(option: Option, each: Map<Seat, Option> = emptyMap()): Case = copy(answered = answered + option, each = each)
}

/** Why something is asked. */
sealed interface Matter {
    data class Of(val case: Case) : Matter

    /** Several contributed the most. */
    data object Tie : Matter

    /** Several could have the next seat on the rocket, or it is the Executor's to give. */
    data object Seat : Matter

    /** Whom the first to get a seat throws overboard. */
    data object Overboard : Matter

    /** Whether [accused] did what [event] forbids. */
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
sealed interface Ask {
    /** Whoever can settle it. */
    val awaited: Set<Seat>

    /** Whoever holds it up by not deciding, and can be counted down for it. */
    val stalling: Set<Seat> get() = awaited

    /** What it is about, if that is an event. */
    val case: Case? get() = null

    /** A public event lies open while [Case.by] reads it aloud. */
    data class Read(override val case: Case) : Ask {
        override val awaited get() = setOf(case.by)
        override val stalling get() = if (case.event.isSlow) emptySet() else awaited
    }

    /** One of the [options] is to be picked by those [of] whom it is [asks]ed, who have been [tied] so often. Once a vote is in, everyone sees it for so many seconds more, in which it may still be swayed to [outcome]. */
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
    ) : Ask {
        override val case get() = (matter as? Matter.Of)?.case
        override val awaited get() = if (outcome != null) emptySet() else if (settling == Settling.ALL) of else of - picks.keys
        override val stalling get() = if (outcome != null || case?.event?.isSlow == true) emptySet() else of - picks.keys

        val isVote: Boolean get() = settling == Settling.MOST || settling == Settling.ALL

        /** What [seat] may pick. Nobody votes for their own anthem, but where there are only two. */
        fun optionsFor(seat: Seat): List<Option> = if (settling == Settling.MOST && case?.event == Event.SONG_OF_MY_PEOPLE && options.size > 2) options - Option.Who(seat) else options
    }

    /** Tokens go one at a time, so many more from or to each that [owed] says: to the bag, to themselves from any of those [with], or to any of those. With a [token], only of that. */
    data class Tokens(override val case: Case, val way: Way, val owed: Map<Seat, Int>, val with: Set<Seat> = emptySet(), val token: Token? = null, val mayStop: Boolean = false) : Ask {
        override val awaited get() = owed.keys
        override val stalling get() = if (way == Way.LOOT) emptySet() else awaited
    }

    /** A nuke that [by] launched lands on [at] in so many seconds. */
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
