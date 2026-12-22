package com.sqftware.gamenight.games.netrunner

/** When a card may be used, or is worth turning up, apart from its player's own turn. The last is as the Runner exposes a card. */
enum class Moment { TURN_STARTS, APPROACH, ENCOUNTER, SUCCESS, EXPOSE }

/** Credits that come back each turn, and what they may be spent on. */
class Recurring(val many: Int, val pays: (Spending) -> Boolean)

/** Something a card in play does for a price, whenever its player likes in their own turn if it takes clicks, or at some [moments]. */
class Ability(
    val says: String,
    val clicks: Int = 0,
    val credits: Int = 0,
    val counters: Int = 0,
    val isTrashed: Boolean = false,
    val moments: Set<Moment> = emptySet(),
    val can: Table.(Thing) -> Boolean = { true },
    val does: suspend Doing.(Thing) -> Unit,
)

/** How an icebreaker breaks lines of ice that is one of [kind], or of any where it is null, once it is as strong. */
class Breaker(
    val kind: String?,
    /** What it pays for up to so [many] lines. */
    val price: Int,
    val many: Int = 1,
    /** What it pays to be so much [stronger], for one encounter or all of a run. */
    val boost: Int = 0,
    val stronger: Int = 0,
    val lasts: Boolean = false,
    /** What it pays to weaken the ice by one, which has to have no strength left. */
    val weakens: Int? = null,
    /** Whether an encounter it is used in costs it a counter, or itself. */
    val wearsOut: Boolean = false,
)

/** What a card does, beyond the numbers printed on it. */
class Does {
    // What it changes for as long as it is active

    var memory = 0
    var link = 0
    var handSize = 0
    var recurring: Recurring? = null

    /** What it changes of a thing, by itself and that thing. */
    var changesStrength: (Table.(me: Thing, thing: Thing) -> Int)? = null
    var changesRezCost: (Table.(me: Thing, thing: Thing) -> Int)? = null
    var changesRequirement: (Table.(me: Thing, agenda: Thing) -> Int)? = null
    var changesInstallCost: (Table.(card: Card) -> Int)? = null
    var taxesSteals = 0

    // How it comes into play, and what it is like there

    var canPlay: Table.() -> Boolean = { true }
    var play: (suspend Doing.() -> Unit)? = null

    /** Where alone it may be installed, by the spots there are for it. */
    var installsOn: (Table.(Spot) -> Boolean)? = null
    var isAdvanced = false
    var growsAsAdvanced = false

    /** Credits put on it at first, without which it is trashed. */
    var stock = 0

    /** How much memory the programs hosted on it may take. */
    var hosts: Int? = null
    var breaker: Breaker? = null
    val abilities = mutableListOf<Ability>()

    /** Whether it must be given something up to be rezzed. */
    var forfeits = false

    // What makes it do something

    var onInstalled: (suspend Doing.(me: Thing) -> Unit)? = null

    /** When its player's turn begins, before the rest of theirs if it [beginsFirst]. */
    var beginsFirst = false
    var onTurn: (suspend Doing.(me: Thing) -> Unit)? = null

    /** Another card of its side was installed, played, or an agenda was scored or stolen. */
    var onInstall: (suspend Doing.(new: Thing) -> Unit)? = null
    var onPlayed: (suspend Doing.(card: Card) -> Unit)? = null
    var onAgenda: (suspend Doing.() -> Unit)? = null
    var onScored: (suspend Doing.(me: Thing) -> Unit)? = null
    var onTurnScoredIn: (suspend Doing.() -> Unit)? = null
    var onSuccess: (suspend Doing.(me: Thing) -> Unit)? = null

    /** Something to do instead of looking at any card, which it may offer. It is not a [Thing] while it is being played. */
    var insteadOfAccess: (Table.() -> Boolean)? = null
    var instead: (suspend Doing.(me: Thing?) -> Unit)? = null
    var moreOfRnd: ((me: Thing) -> Int)? = null

    /** The Runner meets the ice, which it is, or was told of. True if they pass it by. */
    var bypasses: (suspend Doing.(me: Thing, ice: Thing) -> Boolean)? = null
    var onEncounter: (suspend Doing.() -> Unit)? = null

    /** The Runner looks at it. It is not a [Thing] in the deck or the hand. */
    var onAccess: (suspend Doing.(thing: Thing?) -> Unit)? = null

    /** Whether they have to show it to the Corp, even out of its deck. */
    var isRevealed = false

    /** What it keeps from happening. */
    var prevents: Prevention? = null

    /** Whether the ice it is hosted on is trashed once that has no strength left. */
    var eatsHost = false

    /** When it matters whether it is face up. */
    val matters = mutableSetOf<Moment>()

    fun uses(says: String, clicks: Int = 0, credits: Int = 0, counters: Int = 0, isTrashed: Boolean = false, at: Set<Moment> = emptySet(), can: Table.(Thing) -> Boolean = { true }, does: suspend Doing.(Thing) -> Unit) {
        abilities += Ability(says, clicks, credits, counters, isTrashed, at, can, does)
    }

    fun plays(can: Table.() -> Boolean = { true }, does: suspend Doing.() -> Unit) {
        canPlay = can
        play = does
    }
}

/** What may come to the Runner, and be kept from them. */
enum class Harm { NET, MEAT, TAG, TRASH }

/** That a card keeps up to so [many] of a [harm] away, for a [price] or, where there is none, by being trashed. It may be only the [first][isFirst] of a turn. */
class Prevention(val harm: Harm, val many: Int = 1, val price: Int? = null, val isFirst: Boolean = false)
