package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.later

private val me = Seat(0)

/** The island with its oasis and nothing else on it. */
private val bareDesert get() = TradersBarbarians.first(Scenario.CARAVANS).bare

/** With a camel more on the first path there is for one. */
private fun CatanState.camel() = led { places(island).entries.first().let { (on, to) -> joined(on, to) } }

internal val caravanning: Illustration get() = Illustration(
    later { bareDesert.caravanning },
    "The first camel goes on a path that an arrow of the oasis points to. The next in its caravan goes on either of the two paths ahead of it.",
)

private val CatanState.caravanning: List<Scene> get() = listOf(this to "It starts at an arrow", camel() to "And goes on, or another starts").map { (state, told) ->
    val voting = state.copy(phase = Leading(me))
    val oasis = island.barren.single()
    val near = (island.sides intersect oasis.corners.flatMap(island::sidesAt).flatMap { side -> side.ends.flatMap(island::sidesAt) }.toSet()).map(Piles::path)

    Scene(voting.part((near + (oasis.beside + oasis).map(Piles::tile)).toSet()), told, goes = voting.own.reach(voting))
}

internal val passing: Illustration get() = Illustration(later { bareDesert.passing }, "A road with a camel on it counts as 2 roads. A settlement with a camel on two of its paths is worth 2 points, and a city 3.")

private val CatanState.passing: List<Scene> get() {
    val led = camel()
    val (on, at) = led.caravans.camels.entries.single()
    val both = led.led { places(island).entries.first { (side) -> at in side.ends }.let { (side, to) -> joined(side, to) } }
    val along = at.hexes.map(Piles::tile) + both.caravans.camels.keys.flatMap { listOf(Piles.path(it), Piles.side(it)) } + Piles.corner(at)

    val road = led.copy(routes = mapOf(on to Laid(me, Build.ROAD)))
    val settled = both.copy(buildings = mapOf(at to Building(me)))
    val city = both.copy(buildings = mapOf(at to Building(me, isCity = true)))

    return listOf(Scene(road.part(along.toSet()), "${road.longestRoad(me)} for the Longest Road")) + listOf(settled, city).map { Scene(it.part(along.toSet()), "${it.publicPoints(me)} points") }
}
