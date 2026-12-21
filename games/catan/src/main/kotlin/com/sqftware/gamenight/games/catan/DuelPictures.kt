package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.later

private val me = Seat(0)

private fun bareForTwo(rules: Rules) = Catan.start(2, rules, seed = 0).bare

internal val seconding: Illustration get() = Illustration(later { listOf(bareForTwo(Rules.DEFAULT).seconding) }, "Once you have built a road, you place one for another color, beside its settlement or its other roads.")

/** A road that the mover has just built, and where one may go for another color. */
private val CatanState.seconding: Scene get() {
    val hexes = listOf(3, 4, 8).map(island.land.toList()::get)
    val (home, theirs) = hexes[0].corners[0] to hexes[2].corners[3]
    val built = copy(buildings = mapOf(home to Building(me), theirs to Building(neutrals.first())), routes = mapOf(hexes[0].sides[0] to Laid(me, Build.ROAD)), phase = Seconding(Build.ROAD, Phase.Playing))
    val spot = built.spots.first { spot -> hexes[2].sides.any { Piles.side(it) == spot.to } }
    val shown = (hexes.map(Piles::tile) + listOf(home, theirs).map(Piles::corner) + hexes.flatMap { it.sides }.map(Piles::side)).toSet()

    return Scene(built.part(shown), goes = built.spots.mapTo(mutableSetOf()) { it.to } intersect shown, next = spot.effect().part(shown))
}

/** What settlements earn by these [rules], which [described] tells. */
internal fun earning(rules: Rules, described: String) = Illustration(later { bareForTwo(rules).earnings }, described)

/** A settlement on the coast, at a harbor if there is any, and one by each kind of land that earns trade tokens, with how many. */
private val CatanState.earnings: List<Scene> get() {
    fun earned(corner: Corner) = earning(me, corner).duel!!.tokens[me.index] - duel!!.tokens[me.index]
    fun scene(hex: Hex, corner: Corner, where: String, also: PileId? = null) =
        Scene(copy(buildings = mapOf(corner to Building(me)), robber = null).part(setOfNotNull(Piles.tile(hex), Piles.corner(corner), also)), "$where: ${earned(corner)}")

    val (inland, coastal) = island.corners.partition { it.hexes.all(island.land::contains) }
    val harbor = island.harbors.keys.firstOrNull()
    val coast = harbor?.ends?.first() ?: coastal.first()
    val homes = island.open.filter { hex -> !island.terrain.getValue(hex).isNumbered }.distinctBy(island.terrain::getValue)
        .mapNotNull { hex -> hex.corners.firstOrNull { it in inland && earned(it) > 0 }?.let { scene(hex, it, island.terrain.getValue(hex).title) } }

    return listOf(scene(coast.hexes.first(island.land::contains), coast, "Coast", harbor?.let(Piles::harbor))) + homes
}
