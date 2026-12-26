package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable

/** What only one scenario has going on, and its rules for that. */
@Serializable
sealed interface Own {
    /** The points [seat] has from it, which everyone can see. */
    fun points(state: CatanState, seat: Seat): Int = 0

    /** What everyone is told that [seat] has so many of. */
    fun told(state: CatanState, seat: Seat): Pair<String, Int>? = null

    /** What a [hex] of [terrain] looks like, if not as all land of its kind. */
    fun tile(hex: Hex, terrain: Terrain): Token? = null

    /** The [state] with what came of the move that whoever's turn it was [before] has made, once that is paid for, which may have passed the turn on. */
    fun reached(state: CatanState, before: CatanState): CatanState = state

    /** Where a neutral [seat] may have the like of what the mover has [built], if that is a piece of this. */
    fun seconds(state: CatanState, seat: Seat, built: Build): List<Spot> = emptyList()

    /** The [state] once the mover has put a piece of a [build] on the board for a neutral color. */
    fun seconded(state: CatanState, build: Build): CatanState = state

    /** What comes next by itself of a roll, once everyone has seen how things lie, until the lands have given what they do. */
    fun unfolded(state: CatanState): CatanState = state.produced()

    /** How many dice a turn starts with, of which the first two say what the lands give. */
    val dice: Int get() = 2

    /** Whether those say more than that, so that they roll even where a card does. */
    val needsDice: Boolean get() = false

    /** How long everyone sees how things lie before that. */
    fun pause(state: CatanState): Duration = 1500.milliseconds

    /** Everyone places what they start with, from the [first] on. */
    fun founding(state: CatanState, first: Seat): CatanState = state.settingUp(first, next = first)

    /** What [building] gets for each time that a hex of [terrain] beside it yields, with none for whatever its player likes. */
    fun yields(building: Building, terrain: Terrain): List<Resource?> = List(if (building.isCity) 2 else 1) { terrain.resource }

    /** The hexes that yield nothing for now, and where nobody settles or builds a road. */
    val conquered: Set<Hex> get() = emptySet()

    /** Whether [seat] neither settles nor builds a road by this [hex]. */
    fun isShut(state: CatanState, seat: Seat, hex: Hex): Boolean = hex in conquered

    /** The hexes that others may stand in the middle of, whose number lies lower for that. */
    val stands: Set<Hex> get() = emptySet()

    /** Whether only ships turn up what is hidden, and no road does. */
    val isWary: Boolean get() = false

    /** How many cards [seat] may hold on a 7 without giving any back. */
    fun safe(state: CatanState, seat: Seat): Int = 7

    /** How many of [resource] the bank takes from [seat] for one, if no harbor does better. */
    fun ratio(state: CatanState, seat: Seat, resource: Resource): Int = 4

    /** How many cards the bank takes from [seat] for a gold each, in its part. */
    fun sales(seat: Seat): Int = 0

    /** What comes of a development card that the mover has paid for. */
    fun bought(state: CatanState): CatanState = state.drawing().copy(notice = Notice("buys a development card", state.turn))

    /** The knight among its development cards. */
    val knight: Print get() = Print.KNIGHT

    /** How many knights [seat] has that count for an event. */
    fun army(state: CatanState, seat: Seat): Int = state.knights[seat.index]

    /** What a card that only it has does once the mover has played it, if it does anything now. */
    fun unusual(state: CatanState, card: Print): CatanState? = null

    /** What a knight the mover has played does, if it does anything. */
    fun knighted(state: CatanState): CatanState? = robbing(state.withLargestArmy())

    /** What a 7 or such a knight has the mover do. Where there is no robber, anyone may be robbed, wherever they have built. */
    fun robbing(state: CatanState): CatanState = if (state.scenario.hasRobber) state.robbing() else state.stealing(state.seats)

    /** How many trade tokens a settlement on this [corner] brings for something that only this has. */
    fun tokens(state: CatanState, corner: Corner): Int = 0

    /** What trade tokens send the robber home by, or whoever there is in its place, unless there is none to send. */
    fun banishing(state: CatanState): Choice<CatanState>? = with(state) {
        Say.banish.then { copy(robber = island.home, notice = Notice("sends the robber away", turn)) }.takeIf { scenario.hasRobber && robber !in island.deserts && robber != island.home }
    }

    /** What the mover may give up for trade tokens. */
    fun partings(state: CatanState): List<Choice<CatanState>> = with(state) {
        if (knights[turn.index] == 0) emptyList() else listOf(Say.part.then { copy(knights = knights.with(turn, knights[turn.index] - 1), largest = null).withLargestArmy().parted(FOR_A_KNIGHT) })
    }

    /** How many a road on [side] counts as for the Longest Road. */
    fun length(side: Side): Int = 1

    /** Where the ships of [seat] have come to something, which ends a route there as a building of its own does. */
    fun landings(state: CatanState, seat: Seat): Set<Corner> = emptySet()

    /** The only places for the next ship of [seat], whoever has built where they begin, if not every one by its others will do. */
    fun course(state: CatanState, seat: Seat): List<Side>? = null

    /** Where a road goes only as a bridge. */
    val crossings: Set<Side> get() = emptySet()

    /** Where [seat] may settle though nobody else does. */
    fun foothold(seat: Seat): Corner? = null

    /** Who holds a [corner] that nothing is built on. */
    fun holder(corner: Corner): Seat? = null

    /** Where nobody may start. */
    val closed: Set<Corner> get() = emptySet()

    /** How many of its pieces of a [build] [seat] has put to a use of this. */
    fun used(state: CatanState, seat: Seat, build: Build): Int = 0

    /** What else than the usual the mover may put on the board once it has rolled, for its cost. */
    fun spots(state: CatanState): List<Spot> = emptyList()

    /** The fewest cards that anything a seat may build takes. */
    val leastCost: Int get() = 2

    /** Where else than to one of those something may be moved. */
    fun reach(state: CatanState): Set<PileId> = emptySet()

    /** What else the mover may do in its turn. */
    fun choices(state: CatanState): List<Choice<CatanState>> = emptyList()

    /** What the mover is told of that. */
    fun ask(state: CatanState): String = ""

    /** What comes of the mover's ending its part. */
    fun partOver(state: CatanState): CatanState = state.turnOver()

    /** The cards that lie before [seat] whatever it plays, beside any awards. */
    fun lasting(seat: Seat): List<Print> = emptyList()

    /** The cards that [seat] has played and that everyone still sees, for good or for a while, as the one that the mover is in the midst of. */
    fun played(state: CatanState, seat: Seat): List<Print> = listOfNotNull((state.underWay as? Phase.Progress)?.card?.takeIf { seat == state.turn })

    /** Whether the mover may move the pirate, where there is one. */
    fun freesPirate(state: CatanState): Boolean = true

    /** What the pirate may take from [victim] in place of a card, if there is anything. */
    fun loot(state: CatanState, victim: Seat): Choice<CatanState>? = null

    /** How [seat] has won, on its own turn, as the last word on it, if it has. */
    fun won(state: CatanState, seat: Seat): String? = if (state.points(seat) >= state.winning) "wins with ${state.points(seat)} points" else null

    /** How the game has ended before anyone won it so, if it has. */
    fun ended(state: CatanState): Ending? = null
}

/** With the last [word]. */
class Ending(val outcome: Outcome, val word: Notice)

/** Most have nothing. */
@Serializable
data object Plain : Own
