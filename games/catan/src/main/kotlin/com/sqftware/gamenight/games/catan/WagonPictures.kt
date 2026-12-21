package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.later

private val me = Seat(0)

/** The island with its trade hexes and nothing built on it, no barbarians, and a coin in every hand. */
private val bareRoads get() = TradersBarbarians.first(Scenario.WAGONS).bare.run { copy(hands = hands.map { listOf(Resource.GOLD) }, own = wagoning.copy(barbarians = emptySet())) }

/** Where each ware goes. */
internal val goods: Illustration get() = Illustration(
    later { with(bareRoads) { Ware.entries.map { ware -> Scene(tokens(listOf(wareToken(ware))), ware.way, next = part(setOf(Piles.tile(market(ware.wanted))))) } } },
    Ware.entries.joinToString("; ", postfix = ".") { it.way },
)

private val Ware.way get() = "${capitalized(name)} to the ${wanted.title.lowercase()}"

private fun CatanState.market(terrain: Terrain) = island.plazas.keys.first { island.terrain[it] == terrain }

internal val driving: Illustration get() = Illustration(
    later { bareRoads.driving },
    "A path without a road takes 2 points, and one with a road 1. Someone else's road also costs 1 gold, which they get. A barbarian there takes 2 more points.",
)

/** A path between two lands, along which the mover's wagon can go. */
private val CatanState.way get() = island.sides.first { side -> side.hexes.size == 2 && side.hexes.all(island.numbers::contains) }

private val CatanState.driving: List<Scene> get() {
    val mine = copy(routes = mapOf(way to Laid(me, Build.ROAD)))

    return listOf(
        this to "No road",
        mine to "A road of yours",
        copy(routes = mapOf(way to Laid(Seat(1), Build.ROAD))) to "Someone else's",
        mine.carted { copy(barbarians = setOf(way)) } to "A barbarian on your road",
    ).map { (state, on) ->
        val (points, tolls) = state.step(way)
        val out = state.hauling(me, Wagon(way.ends.first())).copy(phase = Hauling(points))

        Scene(out.along(), listOfNotNull("$on: $points ${if (points == 1) "point" else "points"}", "1 gold".takeIf { tolls.isNotEmpty() }).joinToString(" and "), goes = setOf(Piles.stop(way.ends.last())))
    }
}

private fun CatanState.along() = part((way.hexes.map(Piles::tile) + way.ends.map(Piles::stop) + Piles.side(way) + Piles.path(way)).toSet())

/** Each card of a baggage train. What it costs is on its back, which lies on the table until it is bought. */
internal val trains: Illustration get() = Illustration(
    later { Train.entries.map { Scene(gained(listOf(PrintedCard(it.card))), if (it == Train.FIRST) "To start with" else "") } },
    Train.entries.joinToString(" ") { train ->
        "Card ${train.ordinal + 1} has ${train.points} points for your wagon and ${train.gold} gold for a delivery" +
            (if (train == Train.FIRST) "" else ", drives off a barbarian on ${(train.drives..6).joinToString(" or ")}, and costs ${train.cost.counted}") + "."
    },
)
