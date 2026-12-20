package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.later

private val me = Seat(0)

/** The rivers' island with nothing built on it, for whoever has orange, since blue is hard to see on a river. */
private val bareRivers get() = TradersBarbarians.first(Rules.DEFAULT.with(TradersBarbarians.scenario, Scenario.RIVERS.number)).bare.run { copy(colors = colors.reversed()) }

internal val bridging: Illustration get() = Illustration(
    later { bareRivers.bridging },
    "Two lands with a river through both. A road along one of them earns 1 gold, a settlement at a corner 1, and a bridge over the river where they meet 3.",
)

private val CatanState.bridging: List<Scene> get() {
    val crossing = own.crossings.first { side -> side.hexes.all { own.tile(it) != null && island.terrain[it] != Terrain.SWAMP } }
    val beside = crossing.hexes.first().sides.first { side -> side !in own.crossings && crossing.ends.any(side.ends::contains) }

    return listOf(
        earning("Road", crossing, copy(routes = mapOf(beside to Laid(me, Build.ROAD)))),
        earning("Settlement", crossing, copy(buildings = mapOf(crossing.ends.first() to Building(me)))),
        earning("Bridge", crossing, copy(routes = mapOf(crossing to Laid(me, Build.ROAD)))),
    )
}

/** The lands that meet at a [crossing] with what is [built] there, and the gold it earns. */
private fun CatanState.earning(caption: String, crossing: Side, built: CatanState): Scene {
    val places = crossing.hexes.map(Piles::tile) + built.routes.keys.map(Piles::side) + built.buildings.keys.map(Piles::corner)

    return Scene(built.part(places.toSet()), caption, next = coins(own.reached(built, this).gold(me)))
}

private fun coins(count: Int) = TableView(List(count) { at -> beside("coin $at", coinToken, column = at * TOKEN) })

internal val spending: Illustration get() = Illustration(later { listOf(Scene(coins(2), "Any 1 of these", next = gained(Resource.RAW.map { it.card }))) }, "2 gold buys 1 brick, lumber, wool, grain or ore.")

internal val standing: Illustration get() = Illustration(
    later { bareRivers.standing },
    "The most gold brings a tile worth 1 point, and the least one worth 2 points less than none.",
)

private val CatanState.standing: List<Scene> get() {
    val told = copy(hands = listOf(5, 3, 1).map { List(it) { Resource.GOLD } })

    return listOf("The most" to seats.first(), "The least" to seats.last()).map { (caption, seat) ->
        Scene(TableView(listOf(beside("gold", coinToken).copy(counts = listOf(told.gold(seat))))), caption, next = TableView(listOf(beside("tile", told.settler(seat)!!, wide = 2 * TOKEN))))
    }
}
