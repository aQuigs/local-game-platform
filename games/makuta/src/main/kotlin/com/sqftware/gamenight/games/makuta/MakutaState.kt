package com.sqftware.gamenight.games.makuta

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.choices
import com.sqftware.gamenight.table.seats
import kotlinx.serialization.Serializable

/** How far the turn of a seat has come. Its Toa stays where it stands until the turn is over, unless it steps back from a Rahi. */
@Serializable
sealed interface Phase {
    /** It picks its Toa, each seat in turn from the first. */
    @Serializable
    data object Choosing : Phase

    @Serializable
    data object Starting : Phase

    /** Its Toa may go to any of [targets], each by way of the space before it, after a [roll] or flying with Kanohi Miru. */
    @Serializable
    data class Moving(val targets: Map<Spot, Spot>, val roll: Int? = null) : Phase

    /** It takes what lies where it stands, and goes [again] if it beat a Rahi for it. */
    @Serializable
    data class Taking(val again: Boolean) : Phase

    /** It has more than it may keep, and puts one of them on the start. */
    @Serializable
    data class Forfeiting(val again: Boolean) : Phase

    /** It may take one of the tokens face down on the start. */
    @Serializable
    data object Gleaning : Phase

    /** With Kanohi Akaku it has come to another Toa, and looks at what they carry to take one. */
    @Serializable
    data object Stealing : Phase

    /** It turns [section] about beyond the portal it stands on, to the first of the [turns] that it fits at, and lays it. */
    @Serializable
    data class Laying(val section: Section, val turns: List<Int>) : Phase {
        val turn get() = turns.first()
    }

    /** It has come to a Rahi from [back], and rolls against it. */
    @Serializable
    data class Fighting(val back: Spot) : Phase

    /**
     * It rolled [roll] and showed [shown] against what was [against] it, a Rahi it came to from [back] or Makuta beyond its gate. Carrying nothing, the
     * highest a die has beats any Rahi: the real rules can wall every Toa in behind Rahi that the white die never beats, and then nobody wins.
     */
    @Serializable
    data class Fought(val back: Spot?, val roll: Int, val shown: List<Held>, val total: Int, val against: Int, val isTop: Boolean) : Phase {
        val isWon get() = total > against || back != null && isTop
    }

    /** It lost to a Rahi it came to from [back], and the seat on its left puts one of its tokens under it. */
    @Serializable
    data class Losing(val back: Spot) : Phase

    /** It stands on a gate, whose lock it may turn over first. */
    @Serializable
    data object AtGate : Phase

    /** It challenges Makuta from its gate: it turns the temple with the white die, and then rolls against his [Challenging.power]. */
    @Serializable
    data object Turning : Phase

    @Serializable
    data class Challenging(val power: Int) : Phase

    /** Makuta beat it: the seat on its left takes one of its tokens to the start, and then puts its Toa where it likes. */
    @Serializable
    data object Defeated : Phase

    @Serializable
    data object Placing : Phase
}

@Serializable
data class MakutaState(
    val turn: Seat,
    /** Feeds each roll and moves on with every use. */
    val seed: Long,
    /** Each seat's, once chosen. */
    val toa: List<Toa?>,
    /** The sections still face down, the next to lay first. */
    val pile: List<Section>,
    /** What is yet to be put face down on each kind of space as its section is laid, the next first. */
    val unplaced: Map<Ground, List<Disc>>,
    /** Which way the temple is turned, in sixths clockwise from its first color facing down. */
    val temple: Int,
    val island: Island = Island(),
    /** What lies on each space, from the bottom: a token, a Rahi over what was lost to it, or a lock. */
    val on: Map<Spot, List<Disc>> = emptyMap(),
    /** The gates whose locks are face up. */
    val opened: Set<Spot> = emptySet(),
    /** What lies face down on the start. */
    val returned: List<Held> = emptyList(),
    val at: List<Spot> = List(toa.size) { landing },
    val held: List<List<Held>> = List(toa.size) { emptyList() },
    val die: Dice = Dice.WHITE,
    val face: Int? = null,
    val rolls: Int = 0,
    val phase: Phase = Phase.Choosing,
    val winner: Seat? = null,
) {
    val seats get() = seats(toa.size)

    /** Those that have chosen their Toa. */
    val chosen get() = seats.filter { toa[it.index] != null }

    /** The seat on the left of whoever's turn it is, who takes from them when they lose. */
    val left get() = turn.after(toa.size)

    /** Where the Toa whose turn it is stands. */
    val here get() = at[turn.index]

    /** Whoever is to move now. */
    val mover get() = when (phase) {
        is Phase.Losing, Phase.Defeated, Phase.Placing -> left
        else -> turn
    }

    val lair: Hex? get() = island.laid.entries.firstOrNull { it.value.section == Section.MAKUTA }?.key

    fun toaOf(seat: Seat) = checkNotNull(toa[seat.index])

    fun heldBy(seat: Seat) = held[seat.index]

    fun pawnsOn(spot: Spot) = chosen.filter { at[it.index] == spot }

    /** The Rahi on top where the Toa whose turn it is stands. */
    val rahi get() = on.getValue(here).last() as Rahi

    /** The die that [seat] rolls to move and in a challenge. */
    fun dieOf(seat: Seat) = when {
        Mask.KAUKAU in heldBy(seat) -> Dice.GREEN
        Mask.KAKAMA in heldBy(seat) -> Dice.RED
        else -> Dice.WHITE
    }

    /** Whether [seat] holds the three keys that the face-up lock on [gate] takes. */
    fun opens(seat: Seat, gate: Spot) = gate in opened && (on[gate]?.single() as Lock).opensTo(heldBy(seat).filterIsInstance<Key>())

    /**
     * The spaces a Toa may be put on or fly to: those that a path joins to the start. The rules allow any space, but some boards have pockets
     * that no path leaves, and once every board is laid, a Toa in one could never get back, nor anyone end the game.
     */
    val mainland get() = island.steps(landing).keys

    /** Where Makuta's beaten challenger may be put: any space of the [mainland] without a token or Toa, but the start and a gate. */
    fun free() = mainland.filter { on[it].isNullOrEmpty() && pawnsOn(it).isEmpty() && it != landing && island.ground(it) != Ground.GATE }

    /** How strong Makuta is against a Toa on [gate], by the color of his temple that faces it. */
    fun powerAt(gate: Spot) = powers[((island.way(gate)!! + 3) - temple).mod(6)]
}

/** The spaces of a Toa's card, each for one of what it carries: as many of each kind as it may keep, as printed. */
internal val card: List<Held> = List(4) { Mask.HAU } + List(2) { Elder.NUJU } + List(3) { Key.ANY }

/** Of [held], the positions of those to put one of on the start, where there are more than may be kept: more than its [card] has spaces for, or both of Kakama and Kaukau. */
fun List<Held>.excess(): List<Int> {
    fun of(most: Int? = null, kind: (Held) -> Boolean) = indices.filter { kind(this[it]) } to (most ?: card.count(kind))

    return listOf(of { it is Key }, of { it is Mask }, of { it is Elder }, of(1) { it == Mask.KAKAMA || it == Mask.KAUKAU })
        .firstOrNull { (those, most) -> those.size > most }?.first.orEmpty()
}

/** The fewest of [held] that bring a [roll] to more than [against], or failing that to as much where a tie [counts], and of those the least: none where nothing does. */
fun fewest(held: List<Held>, toa: Toa, roll: Int, against: Int, counts: Boolean): List<Held> {
    val helping = held.filter { it.bonus(toa) > 0 }
    fun total(shown: List<Held>) = roll + shown.sumOf { it.bonus(toa) }
    val ways = (listOf(emptyList<Held>()) + helping.choices().map { it.map(helping::get) }).sortedWith(compareBy<List<Held>>({ it.size }, { total(it) }))

    return ways.firstOrNull { total(it) > against } ?: ways.firstOrNull { counts && total(it) == against }.orEmpty()
}
