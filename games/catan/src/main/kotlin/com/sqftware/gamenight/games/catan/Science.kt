package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.then

private val TREATMENT = listOf(ORE, ORE, GRAIN)

/** The numbers that the Inventor leaves where they are. */
private val FIXED = setOf(2, 6, 8, 12)

/** What each science card is for. */
internal val SCIENCE = mapOf(
    Print.ALCHEMIST to Use({ true }) { copy(phase = Brewing()) },
    Print.CRANE to Use({ Area.entries.any(::mayImprove) }) { ruled { copy(cranes = cranes + 1) } },
    Print.ENGINEER to Placed("Build a free city wall") { if (left(turn, Build.WALL) > 0) walling() else emptyList() },
    Print.INVENTOR to Use({ true }) { copy(phase = Inventing) },
    Print.IRRIGATION to harvest(Terrain.FIELDS),
    Print.MEDICINE to Placed("Choose a settlement to make a city", TREATMENT) {
        if (left(turn, Build.CITY) > 0) cityCorners.map { corner -> Spot(Build.CITY, Piles.corner(corner)) { withCity(corner) } } else emptyList()
    },
    Print.MINING to harvest(Terrain.MOUNTAINS),
    Print.ROADS to Use({ left(turn, Build.ROAD) > 0 && laying(Build.ROAD).isNotEmpty() }) { copy(phase = Phase.RoadBuilding(minOf(2, left(turn, Build.ROAD)))) },
    Print.SMITH to Use({ smithing().isNotEmpty() }) { copy(phase = Smithing(left = 2)) },
)

/** Two cards for each hex of [terrain] that the mover has built beside, or what the bank has of them. */
private fun harvest(terrain: Terrain): Use {
    val resource = terrain.resource!!
    fun CatanState.due() = minOf(bank(resource), 2 * island.terrain.count { (hex, it) -> it == terrain && turn in builtBy(hex) })

    return Use({ due() > 0 }) { gaining(turn, List(due()) { resource }) }
}

/** The mover says what each of the two numbered dice shows, the [first] of them once it has, and the last then rolls. */
internal data class Brewing(val first: Int? = null) : Using {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        Die.faces.map { face -> Move.Say("$face").then { if (first == null) copy(phase = Brewing(face)) else thrown(1).run { copy(dice = listOf(first, face) + dice) }.lying() } }
    }

    override fun ask(state: CatanState, seat: Seat) = if (first == null) "Set the yellow die" else "Set the red die"
}

/** Two numbers change places. */
internal data object Inventing : Using {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        val open = island.numbers.filterValues { it !in FIXED }.toList()

        open.flatMapIndexed { at, (one, number) ->
            open.drop(at + 1).filter { it.second != number }.map { (other, its) ->
                Move.Swap(Piles.number(one), 0, Piles.number(other), 0).then {
                    copy(island = island.copy(numbers = island.numbers + (one to its) + (other to number)), phase = Phase.Playing, notice = Notice("swaps a $number and ${if (its == 11) "an" else "a"} $its", turn))
                }
            }
        }
    }

    override fun ask(state: CatanState, seat: Seat) = "Swap two numbers"
}

private fun CatanState.smithing() = promoting().filter { left(turn, it.build) > 0 }

/** So many knights are still [left] to promote for free. */
internal data class Smithing(val left: Int) : Using {
    override fun spots(state: CatanState) = state.smithing().map { spot -> spot.then { now, build -> now.copy(notice = Notice(build.told, now.turn)).run { if (left > 1 && smithing().isNotEmpty()) copy(phase = Smithing(left - 1)) else copy(phase = Phase.Playing) } } }

    override fun choices(state: CatanState, seat: Seat) = listOf(Say.done.then { state.copy(phase = Phase.Playing) })

    override fun ask(state: CatanState, seat: Seat) = if (left == 1) "Promote another knight" else "Promote up to 2 knights"
}
