package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.wonBy
import kotlinx.serialization.Serializable

/** What goes on at the board. [bands] has those of the seats that have taken a Citadel, [hoard] is what the Dragon has, and [dragon] where it lies, once it does. */
@Serializable
data class World(val bands: Map<Seat, Band> = emptyMap(), val hoard: Purse = Purse(warriors = 2, gold = 6), val dragon: Space? = null) {
    /** Where each thing is that moves on the board. */
    val standing get() = bands.values.map { it.at } + dragon
}

/** How far a turn has come. */
@Serializable
sealed interface Phase {
    /** Everyone takes a Citadel, all at once. */
    @Serializable
    data object Choosing : Phase

    /** The pawn may step about, and elsewhere instead, until a key is pressed. It was on the space [from] when the turn began. */
    @Serializable
    data class Stepping(val from: Space) : Phase

    /** The tower has so many [beats] yet to show, and then comes [next]. */
    @Serializable
    data class Showing(val beats: List<Beat>, val next: Phase) : Phase

    /** So many [brigands] are left before the next round. In the last battle, [besiegers] are the warriors that it began with. */
    @Serializable
    data class Battle(val brigands: Int, val besiegers: Int? = null, val isRetreating: Boolean = false) : Phase

    /** The Wizard waits to be told whom to curse. */
    @Serializable
    data object Cursing : Phase

    /** [goods] are in view in the Bazaar, where each has its first price among [prices] and this one's has been [haggled] down by so much. So many as [count] are asked for. */
    @Serializable
    data class Trading(val goods: Goods, val prices: Map<Goods, Int>, val haggled: Int = 0, val count: Int = 0) : Phase {
        val price get() = prices.getValue(goods) - haggled
        val sum get() = price * count
    }

    /** The tower asks whether [offered] is the key of the riddle that comes [at] that place, of which the first is 0. */
    @Serializable
    data class Riddle(val offered: Key, val at: Int) : Phase

    /** The Dragon is to be set down. */
    @Serializable
    data object Banishing : Phase

    @Serializable
    data object TurnOver : Phase

    /** With the [score] of whoever has won, or none where a player alone has lost. */
    @Serializable
    data class Over(val score: Int?) : Phase
}

@Serializable
data class DarkTowerState(
    val rules: Rules,
    val players: Int,
    /** Feeds all that the tower draws next, and moves on with every use. */
    val seed: Long,
    /** Whoever goes first, and so begins each round. */
    val first: Seat,
    /** How many are in the Dark Tower. */
    val brigands: Int,
    /** The two keys that open it, in order. */
    val riddle: List<Key>,
    val now: Beat = Beat(world = World()),
    /** How many beats have been. */
    val shown: Int = 0,
    val turn: Seat = first,
    val round: Int = 1,
    val phase: Phase = Phase.Choosing,
) {
    val seats get() = seats(players)
    val isAlone get() = players == 1

    val world get() = now.world
    val band get() = world.bands.getValue(turn)

    /** Whether the player may call a retreat, which the next round then begins with. */
    val canRetreat get() = phase is Phase.Showing && now.isFought

    /** Whether the tower stands over the board. It stays where it is for what is only heard of it, for a moment. */
    val isTowerOut get() = when (phase) {
        Phase.Choosing, is Phase.Stepping, Phase.Banishing, is Phase.Over -> false
        is Phase.Showing -> now.isOut
        else -> true
    }

    val outcome: Outcome? get() = (phase as? Phase.Over)?.let { wonBy(setOf(turn), players) }

    /** As its seat has changed the board itself, or with something else [said] for all to hear. */
    fun with(world: World = this.world, said: Notice? = null) = copy(now = now.copy(world = world, said = said ?: now.said, heard = said ?: now.heard))
}

internal fun World.with(seat: Seat, band: Band) = copy(bands = bands + (seat to band))
