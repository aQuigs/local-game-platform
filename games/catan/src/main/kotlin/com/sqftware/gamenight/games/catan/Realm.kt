package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlinx.serialization.Serializable

/** On its [hex], what the land there yields goes 2 for 1 to its [seat], for which it is worth a point. */
@Serializable
data class Merchant(val seat: Seat, val hex: Hex)

/** All that Cities & Knights adds to an island. */
@Serializable
data class Realm(
    /** How far the cities of each seat have come in each area, of 5 levels. */
    val levels: List<Map<Area, Int>>,
    /** Which city has the metropolis of an area, once one does. */
    val metropolises: Map<Area, Corner> = emptyMap(),
    /** The cities with walls. */
    val walls: Set<Corner> = emptySet(),
    val knights: Map<Corner, Knight> = emptyMap(),
    /** How many spaces the barbarians' ship has come, and whether it has ever landed, before which nobody moves the robber. */
    val ship: Int = 0,
    val hasLanded: Boolean = false,
    /** The progress cards yet to be drawn, the next first. */
    val decks: Map<Area, List<Print>>,
    /** The cards that each seat has in front of it for good, each worth a point. */
    val laid: List<List<Print>>,
    val merchant: Merchant? = null,
    /** The cards the mover has played in its part, and what they do for the rest of it: so many improvements cost a card less, and the bank takes 2 of any of the [fleets]. */
    val played: List<Print> = emptyList(),
    val cranes: Int = 0,
    val fleets: Set<Resource> = emptySet(),
) : Own {
    override val dice get() = 3
    override val needsDice get() = true
    override val leastCost get() = 1

    /** The seat whose city has the metropolis of [area]. */
    fun founder(state: CatanState, area: Area) = metropolises[area]?.let { state.buildings.getValue(it).seat }

    override fun points(state: CatanState, seat: Seat) = 2 * metropolises.keys.count { founder(state, it) == seat } + laid[seat.index].size + if (merchant?.seat == seat) 1 else 0

    override fun used(state: CatanState, seat: Seat, build: Build) = when (build) {
        Build.WALL -> walls.count { state.buildings.getValue(it).seat == seat }
        Build.KNIGHT, Build.STRONG_KNIGHT, Build.MIGHTY_KNIGHT -> knights.values.count { it.seat == seat && it.build == build }
        else -> 0
    }

    override fun holder(corner: Corner) = knights[corner]?.seat

    override fun told(state: CatanState, seat: Seat) = "Knights" to state.strength(seat)

    override fun army(state: CatanState, seat: Seat) = state.strength(seat)

    override fun robbing(state: CatanState) = if (hasLanded) super.robbing(state) else state.copy(phase = Phase.Playing)

    /** Two more for each city with walls. */
    override fun safe(state: CatanState, seat: Seat) = 7 + 2 * used(state, seat, Build.WALL)

    /** A city makes one card of some goods in place of the second of what the land yields. */
    override fun yields(building: Building, terrain: Terrain) = if (building.isCity && terrain.commodity != null) listOf(terrain.resource, terrain.commodity) else super.yields(building, terrain)

    override fun ratio(state: CatanState, seat: Seat, resource: Resource): Int {
        val isTraded = resource in fleets || resource.isCommodity && state.hasAbility(seat, Area.TRADE) || merchant?.let { it.seat == seat && state.island.terrain.getValue(it.hex).resource == resource } == true

        return if (isTraded) 2 else super.ratio(state, seat, resource)
    }

    override fun unfolded(state: CatanState) = state.eventful()

    override fun pause(state: CatanState) = state.eventPause() ?: super.pause(state)

    override fun spots(state: CatanState) = state.recruiting() + state.promoting() + state.walling()

    /** Never one made mighty. */
    override fun seconds(state: CatanState, seat: Seat, built: Build) = when (built) {
        Build.KNIGHT -> state.recruiting(seat)
        Build.STRONG_KNIGHT, Build.MIGHTY_KNIGHT -> state.promoting(seat)
        else -> emptyList()
    }

    override fun reach(state: CatanState): Set<PileId> = (state.marching().values.flatten() + (state.phase as? Posting)?.places.orEmpty()).mapTo(mutableSetOf(), Piles::corner)

    override fun choices(state: CatanState): List<Choice<CatanState>> = with(state) {
        if (hasRolled) progress() + activating() + acting() + improving() else progress()
    }

    /** Any of its knights on the board, for as many as its rank. */
    override fun partings(state: CatanState): List<Choice<CatanState>> = with(state) { knightsOf(turn).map { (corner, knight) -> corner.touched.then { dismissing(corner).withLongestRoad().parted(knight.rank) } } }

    override fun ask(state: CatanState) = if (state.isPlenty(state.turn)) "End your turn with 4 progress cards" else ""

    /** With no more than 4 progress cards in hand, and what lasts only that long over. */
    override fun partOver(state: CatanState): CatanState = with(state) {
        if (isPlenty(turn)) copy(phase = Returning(setOf(turn), then = null)) else ruled { copy(played = emptyList(), cranes = 0, fleets = emptySet(), knights = knights.mapValues { it.value.rested }) }.turnOver()
    }

    override fun played(state: CatanState, seat: Seat) = laid[seat.index] + if (seat == state.turn) played else emptyList()
}

internal val CatanState.realm get() = own as Realm

internal fun CatanState.ruled(change: Realm.() -> Realm) = copy(own = realm.change())

/** With a [card] before [seat] for good, for a point. */
internal fun CatanState.laying(card: Print, seat: Seat) = ruled { copy(laid = laid.with(seat, laid[seat.index] + card)) }
