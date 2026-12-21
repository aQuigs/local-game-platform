package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.later

private val me = Seat(0)

/** The island with its oasis and nothing else on it. */
private val bareDesert get() = TradersBarbarians.first(Scenario.CARAVANS).bare

/** With a camel more on the first path there is for one, or the first of those [at] a corner. */
private fun CatanState.camel(at: Corner? = null) = led { joined(places(island).keys.first { at == null || at in it.ends }, island) }

internal val caravanning: Illustration get() = Illustration(
    later { bareDesert.caravanning },
    "The first camel goes on a path that an arrow of the oasis points to. The next in its caravan goes on either of the two paths ahead of it.",
)

private val CatanState.caravanning: List<Scene> get() = listOf(this to "It starts at an arrow", camel() to "And goes on, or another starts").map { (state, told) ->
    val voting = state.copy(phase = Leading(me))
    val oasis = island.barren.single()
    val near = oasis.corners.flatMap(island::sidesAt).flatMap { it.ends }.flatMap(island::sidesAt).map(Piles::path)

    Scene(voting.part((near + (oasis.beside + oasis).map(Piles::tile)).toSet()), told, goes = voting.own.reach(voting))
}

internal val passing: Illustration get() = Illustration(later { bareDesert.passing }, "A road with a camel on it counts as 2 roads. A settlement with a camel on two of its paths is worth 2 points, and a city 3.")

private val CatanState.passing: List<Scene> get() {
    val led = camel()
    val (on, at) = led.caravans.camels.entries.single()
    val both = led.camel(at)
    val along = (at.hexes.map(Piles::tile) + both.caravans.camels.keys.flatMap { listOf(Piles.path(it), Piles.side(it)) } + Piles.corner(at)).toSet()

    val road = led.copy(routes = mapOf(on to Laid(me, Build.ROAD)))
    val built = listOf(false, true).map { isCity -> both.copy(buildings = mapOf(at to Building(me, isCity = isCity))) }

    return listOf(Scene(road.part(along), "${road.longestRoad(me)} for the Longest Road")) + built.map { Scene(it.part(along), "${it.publicPoints(me)} points") }
}
