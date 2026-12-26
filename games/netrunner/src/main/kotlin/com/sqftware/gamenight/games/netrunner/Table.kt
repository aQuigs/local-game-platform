package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.Seat
import kotlinx.serialization.Serializable

/** Where a card in play lies. */
@Serializable
sealed interface Spot {
    /** A remote server, or the root of a central one. */
    @Serializable
    data class Root(val server: Int) : Spot

    /** Protecting a server. The last installed is the outermost. */
    @Serializable
    data class Ice(val server: Int) : Spot
    @Serializable
    data object Rig : Spot

    /** Hosted on the card of that number. */
    @Serializable
    data class On(val number: Int) : Spot
    @Serializable
    data class Scored(val by: Side) : Spot

    /** Before the player whose identity it is. */
    @Serializable
    data object Before : Spot
}

/** The central servers. A remote one has the first number after these that is free. */
const val HQ = 0
const val RND = 1
const val ARCHIVES = 2
val Int.isRemote: Boolean get() = this > ARCHIVES
val Int.serverName: String get() = listOf("HQ", "R&D", "Archives").getOrNull(this) ?: "Server ${this - ARCHIVES}"

/** A card in play. It has a new [number] each time it is installed, so what was aimed at it before finds it gone. */
@Serializable
data class Thing(
    val number: Int,
    val card: Card,
    val at: Spot,
    /** Whether it is face up, which is what makes it active. */
    val isUp: Boolean = true,
    val advanced: Int = 0,
    /** Its virus, power or agenda counters, of which no card has two kinds. */
    val counters: Int = 0,
    /** Those on it to be taken, or to pay for what it says. */
    val credits: Int = 0,
    /** The number of the piece of ice it was installed for. */
    val aim: Int? = null,
    /** What was done to it until the turn ends: strength it was given, and the card that made it ice of every kind. */
    val lent: Int = 0,
    val everyKindBy: Card? = null,
    /** The number of the turn in which it was scored. */
    val scoredIn: Int? = null,
) {
    val does: Does get() = card.does
    val isIce: Boolean get() = at is Spot.Ice

    /** Whether its text counts. An agenda that was stolen is only worth its points. */
    val isActive: Boolean get() = isUp && at != Spot.Scored(Side.RUNNER)
    val server: Int? get() = when (at) {
        is Spot.Root -> at.server
        is Spot.Ice -> at.server
        else -> null
    }

    /** Whether it is ice of that [kind]. */
    fun isOf(kind: String): Boolean = kind in card.words || everyKindBy != null
}

/** A card in a trash pile. One of the Corp's is face down there if the Runner has not seen it. */
@Serializable
data class Trashed(val card: Card, val isUp: Boolean = true)

/** What a side has but for its cards in play. */
@Serializable
data class Player(
    val credits: Int = 5,
    val hand: List<Card> = emptyList(),
    /** The first of it is on top. */
    val deck: List<Card> = emptyList(),
    /** The last of it is on top. */
    val trash: List<Trashed> = emptyList(),
)

/** What happened in a turn that some card asks about, or does only the first time. [INSTALLED] is not of a resource. */
enum class Mark { RAN, SUCCEEDED, SUCCEEDED_ON_HQ, SCORED, INSTALLED, NET_HURT }

@Serializable
data class Turn(val side: Side, val clicks: Int = 0, val marks: Set<Mark> = emptySet(), /** Those of the turn before. */ val before: Set<Mark> = emptySet(), val number: Int = 1)

/** The Runner meeting a piece of [ice]. */
@Serializable
data class Encounter(
    val ice: Int,
    val broken: Set<Int> = emptySet(),
    /** Strength the ice has gained or lost, and that breakers have gained, until it is over. */
    val change: Int = 0,
    val boosts: Map<Int, Int> = emptyMap(),
    /** Lines that a breaker, by its number, may still break for what was paid. */
    val spare: Map<Int, Int> = emptyMap(),
    /** The line that does what it says now. */
    val firing: Int? = null,
    /** The net damage that the Runner takes unless they break all of it. */
    val unlessBroken: Int = 0,
)

/** What the ice before made of the next that the Runner meets: so much [stronger], with net damage [unlessBroken]. */
@Serializable
data class Harder(val stronger: Int, val unlessBroken: Int)

/** The card the Runner looks at, which is the [thing] of that number if it was installed. */
@Serializable
data class Access(val card: Card, val thing: Int? = null)

@Serializable
data class Run(
    val server: Int,
    /** Money for this run alone. */
    val credits: Int = 0,
    /** What the card that began it says of it. */
    val bypasses: Boolean = false,
    val more: Int = 0,
    val trashesAll: Boolean = false,
    val endsOnHq: Boolean = false,
    /** The number of the ice the Runner is at, or null at the server itself, and those of the ice still to come, the innermost first. */
    val at: Int? = null,
    val ahead: List<Int> = emptyList(),
    val encounter: Encounter? = null,
    val boosts: Map<Int, Int> = emptyMap(),
    val next: Harder? = null,
    /** What it costs more to steal here by cards that were trashed since. */
    val herrings: Int = 0,
    val access: Access? = null,
    val isOver: Boolean = false,
    val isSuccessful: Boolean = false,
)

/** Who won, and how. */
@Serializable
data class End(val winner: Side, val how: String)

@Serializable
data class Table(
    val corp: Player,
    val runner: Player,
    /** In the order they were installed. */
    val things: List<Thing>,
    val turn: Turn,
    val tags: Int = 0,
    val brain: Int = 0,
    val badPublicity: Int = 0,
    /** The event or operation that is doing what it says. */
    val playing: Card? = null,
    /** How strong the trace is that the Runner is asked to meet. */
    val trace: Int? = null,
    /** The number of an agenda that was just scored or stolen, for both to see. */
    val won: Int? = null,
    /** What the Runner is installing, while it is asked where, or what makes room for it. */
    val installing: Card? = null,
    val run: Run? = null,
    /** An installed card that is shown to both for a moment. */
    val exposed: Int? = null,
    /** The identity of each side that has picked one, until both have, which comes before anything else. */
    val opening: Map<Side, Card>? = null,
    val asked: Asked? = null,
    val end: End? = null,
    val born: Int,
    val seed: Long,
    /** Which side each seat plays. */
    val sides: List<Side> = Side.entries,
) {
    operator fun get(side: Side): Player = if (side == Side.CORP) corp else runner
    operator fun get(number: Int): Thing? = things.firstOrNull { it.number == number }
    fun thing(number: Int): Thing = checkNotNull(this[number]) { "Nothing in play is number $number" }

    fun side(seat: Seat): Side = sides[seat.index]
    fun seat(side: Side): Seat = Seat(sides.indexOf(side))

    fun with(side: Side, change: Player.() -> Player): Table = if (side == Side.CORP) copy(corp = corp.change()) else copy(runner = runner.change())
    fun with(thing: Thing, change: Thing.() -> Thing): Table = copy(things = things.map { if (it.number == thing.number) it.change() else it })

    // Asked for many times for each view, so each is worked out once
    val active: List<Thing> by lazy(LazyThreadSafetyMode.PUBLICATION) { things.filter { it.isActive } }
    val servers: List<Int> by lazy(LazyThreadSafetyMode.PUBLICATION) { (listOf(HQ, RND, ARCHIVES) + things.mapNotNull { it.server }).distinct().sorted() }

    fun activeOf(side: Side): List<Thing> = active.filter { it.card.side == side }
    fun ice(server: Int): List<Thing> = things.filter { it.at == Spot.Ice(server) }
    fun root(server: Int): List<Thing> = things.filter { it.at == Spot.Root(server) }
    fun hostedOn(thing: Thing): List<Thing> = things.filter { it.at == Spot.On(thing.number) }

    /** The cards that do something to that [ice] from elsewhere, for as long as they say, which both have to remember. */
    fun marking(ice: Thing): List<Card> = things.filter { it.aim == ice.number }.map { it.card } + listOfNotNull(ice.everyKindBy)
    fun scored(by: Side): List<Thing> = things.filter { it.at == Spot.Scored(by) }
    fun points(side: Side): Int = scored(side).sumOf { it.card.points }

    /** Those of it that are up are the Runner's to know too. */
    val faceDown: List<Thing> get() = things.filter { !it.isUp }
    val rig: List<Thing> get() = things.filter { it.card.side == Side.RUNNER && it.at != Spot.Before }
    val programs: List<Thing> get() = rig.filter { it.card.kind == Kind.PROGRAM }

    /** The programs with virus counters on them. */
    val viruses: List<Thing> get() = programs.filter { it.card.isVirus && it.counters > 0 }

    /** The ice that the Runner is meeting, unless it is gone. */
    val met: Thing? get() = run?.encounter?.let { this[it.ice] }

    /** Where a new remote server goes. */
    val nextServer: Int get() = generateSequence(ARCHIVES + 1) { it + 1 }.first { it !in servers }

    // What is printed, and what the cards in play make of it

    fun identity(side: Side): Thing? = things.firstOrNull { it.at == Spot.Before && it.card.side == side }

    private fun changed(how: (Does) -> (Table.(Thing, Thing) -> Int)?, thing: Thing): Int = active.sumOf { by -> how(by.does)?.invoke(this, by, thing) ?: 0 }

    fun strength(thing: Thing): Int {
        val meeting = run?.encounter
        val always = (thing.card.strength ?: 0) + thing.lent + changed(Does::changesStrength, thing)
        if (!thing.isIce) return always + (run?.boosts?.get(thing.number) ?: 0) + (meeting?.boosts?.get(thing.number) ?: 0)

        return always + (if (thing.does.growsAsAdvanced) thing.advanced else 0) + (meeting?.takeIf { it.ice == thing.number }?.change ?: 0)
    }

    fun priceToRez(thing: Thing): Int = maxOf((thing.card.cost ?: 0) + changed(Does::changesRezCost, thing), 0)

    /** How many tokens it takes to score it. */
    fun requirement(agenda: Thing): Int = maxOf(agenda.card.advance + changed(Does::changesRequirement, agenda), 0)

    /** What is paid to steal an agenda from [server], on top of nothing. */
    fun priceToSteal(server: Int): Int = root(server).filter { it.isActive }.sumOf { it.does.taxesSteals } + (run?.herrings ?: 0)

    fun canAdvance(thing: Thing): Boolean = thing.server != null && (thing.card.kind == Kind.AGENDA || thing.does.isAdvanced)

    fun handSize(side: Side): Int = HAND + active.filter { it.card.side == side }.sumOf { it.does.handSize } - if (side == Side.RUNNER) brain else 0

    val link: Int get() = active.filter { it.card.side == Side.RUNNER }.sumOf { it.card.link + it.does.link }
    val memory: Int get() = MEMORY + active.sumOf { it.does.memory }

    /** What the programs in play take up, but for those hosted where theirs does not count. */
    val memoryUsed: Int get() = rig.filterNot { isOnDaemon(it.at) }.sumOf { it.card.memory }
    fun isOnDaemon(spot: Spot): Boolean = spot is Spot.On && this[spot.number]?.does?.hosts != null

    /** How much room for programs a [daemon] has. */
    fun room(daemon: Thing): Int = (daemon.does.hosts ?: 0) - hostedOn(daemon).sumOf { it.card.memory }

    /** All that [side] could pay for that, their own pool last. */
    fun funds(side: Side, what: Spending): Int = this[side].credits + purses(side, what).sumOf { it.credits } + if (side == Side.RUNNER) run?.credits ?: 0 else 0

    /** The cards whose recurring credits may be spent on that. */
    fun purses(side: Side, what: Spending): List<Thing> = activeOf(side).filter { it.credits > 0 && it.does.recurring?.pays?.invoke(what) == true }

    /** Whether any card of the Corp's deck is so, which the Runner knows as well, whatever lies face down. */
    fun corpMayHave(what: (Card) -> Boolean): Boolean = deckOf(checkNotNull(identity(Side.CORP)).card).any(what)

    companion object {
        const val WINS_AT = 7
        const val HAND = 5
        const val MEMORY = 4
    }
}

/** What money is spent on, since some may be spent on little else. */
sealed interface Spending {
    data class Installs(val card: Card) : Spending
    data class Uses(val card: Card) : Spending
    data object Tags : Spending
    data object Trace : Spending
    data object Else : Spending
}

/** The deck that comes with an [identity]: every card of its faction, and all of its side that are of none. */
fun deckOf(identity: Card): List<Card> = decks.getValue(identity)

private val decks: Map<Card, List<Card>> by lazy {
    allCards.filter { it.kind == Kind.IDENTITY }.associateWith { identity ->
        allCards.filter { it.kind != Kind.IDENTITY && it.side == identity.side && (it.faction == identity.faction || it.faction == Faction.NEUTRAL) }.flatMap { card -> List(card.copies) { card } }
    }
}
