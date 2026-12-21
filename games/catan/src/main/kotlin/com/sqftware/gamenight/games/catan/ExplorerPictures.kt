package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.later
import kotlin.math.abs

private val me = Seat(0)

/** The map of a scenario with nothing built on it, once its first player, whose color stands out at sea, has rolled. */
private fun outward(scenario: Scenario) = ExplorersPirates.first(scenario).bare.run { copy(colors = colors.reversed()) }

/** The first of them without ships. */
private val openSea get() = outward(Scenario.LAND_HO).charted { copy(ships = emptyMap(), basins = emptyMap()) }

internal val settledLands: Illustration get() = openSea.yields("a harbor settlement", "one card too")

internal val outfitting: Illustration get() = Illustration(
    later { bareIsland.building.dropLast(1) + openSea.outfitting },
    "A road goes on from your roads, and a settlement goes at the far end of two. A harbor settlement goes where a settlement is on the coast, a ship on a side of a hex at sea beside it, and a settler in it or in a ship beside it.",
)

/** The coast by a settlement, by a harbor settlement in its place, and with a ship by that. */
private val CatanState.outfitting: List<Scene> get() {
    val home = harbor
    val quay = copy(buildings = mapOf(home to Building(me, isCity = true)))
    val around = setOf(Piles.corner(home)) + home.hexes.map(Piles::tile) + island.sidesAt(home).map(Piles::ship)

    return listOf(copy(buildings = mapOf(home to Building(me))) to Build.HARBOR_SETTLEMENT, quay to Build.VESSEL, quay.launched(quay.berths().first()) to Build.SETTLER).map { (state, build) ->
        Scene(state.part(around), build.title, goes = state.spots.filter { it.build == build }.mapTo(mutableSetOf()) { it.to })
    }
}

/** A corner of the coast with two hexes at sea by it, toward what is hidden. */
private val CatanState.harbor get() = island.corners.filter { corner -> corner.hexes.count(island.sea::contains) == 2 }.maxBy { it.x }

internal val voyaging: Illustration get() = Illustration(
    later { listOf(openSea.voyaging) },
    "A ship may go to any side of a hex that is up to 4 sides away over the sea, but not on past a hidden hex.",
)

private val CatanState.voyaging: Scene get() {
    val from = island.seaways.filter { it.hexes.size == 2 && it.hexes.all(island.sea::contains) && it.around.none(island.fog::contains) }.minBy { abs(it.ends.sumOf { end -> end.y }) }
    val start = launched(from).copy(phase = Sailing())
    val goes = start.sailed().keys
    val seen = island.seaways.filter { Piles.ship(it) in goes }.flatMap { it.around }.map(Piles::tile) + goes + Piles.ship(from)

    return Scene(start.part(seen.toSet()), goes = goes)
}

/** What each move of a ship comes to, by where it goes. */
private fun CatanState.sailed(): Map<PileId, CatanState> = Sailing().choices(this, me).mapNotNull { choice -> (choice.move as? Move.Play)?.let { it.to to choice.effect(it) } }.toMap()

internal val discovering: Illustration get() = Illustration(
    later { listOf(openSea.discovering) },
    "A ship comes to a corner of a hidden hex, which turns up as a forest with a number.",
)

private val CatanState.discovering: Scene get() {
    val (hex, from, to) = nearing { island.hidden.getValue(it).first == Terrain.FOREST }

    return voyage(from, Piles.ship(to), sees = hex)
}

/** A hidden hex [like this][isIt], a side that a ship can come from, and another on from there at whose end it finds that hex and nothing else. */
private fun CatanState.nearing(isIt: (Hex) -> Boolean): Triple<Hex, Side, Side> = island.seaways.filter { it.around.none(island.fog::contains) }.firstNotNullOf { from ->
    from.ends.flatMap(island::sidesAt).filter { it != from && it in island.seaways }.firstNotNullOfOrNull { to -> to.around.singleOrNull(island.fog::contains)?.takeIf(isIt)?.let { Triple(it, from, to) } }
}

/** A ship with what is in its [hold], [from] where it lies to what it goes [to], and what comes of that, with what is around it and what it [sees] besides. */
private fun CatanState.voyage(from: Side, to: PileId, hold: List<Cargo> = emptyList(), sees: Hex? = null): Scene {
    val before = launched(from, hold)
    val seen = (from.around + listOfNotNull(sees)).flatMap { listOf(Piles.tile(it), Piles.number(it), Piles.crews(it)) }.toSet() + Piles.ship(from) + to

    return Scene(before.copy(phase = Sailing()).part(seen), next = before.sailed().getValue(to).part(seen), goes = setOf(to), takes = setOf(Piles.ship(from)))
}

internal val settlingAbroad: Illustration get() = Illustration(
    later { listOf(openSea.settlingAbroad) },
    "A ship with a settler lies beside a corner of a forest. The settler goes to that corner as a settlement, and the ship is gone.",
)

private val CatanState.settlingAbroad: Scene get() {
    val (hex, _, by) = nearing { island.hidden.getValue(it).first == Terrain.FOREST }

    return copy(island = island.explored(hex)).voyage(by, Piles.corner(by.ends.single { it in hex.corners }), listOf(Cargo.SETTLER))
}

internal val stowing: Illustration get() = Illustration(
    later { listOf(openSea.stowing) },
    "A harbor settlement has a settler in it, and an empty ship lies beside it. The ship goes to the harbor settlement, and then the settler is in the ship.",
)

private val CatanState.stowing: Scene get() =
    copy(buildings = mapOf(harbor to Building(me, isCity = true))).charted { copy(basins = mapOf(harbor to listOf(Cargo.SETTLER))) }.run { voyage(berths().last(), Piles.corner(harbor)) }

internal val storming: Illustration get() = Illustration(
    later { listOf(outward(Scenario.PIRATE_LAIRS).meeting(Terrain.GOLD, Cargo.CREW) { copy(lairs = mapOf(it to Lair(listOf(Seat(1), Seat(2))))) }) },
    "A ship with a crew lies beside a pirate lair with two crews, and lands the third.",
)

/** A ship with this in its hold comes to a hex that turned out to be this, with what is [there]. */
private fun CatanState.meeting(terrain: Terrain, vararg hold: Cargo, there: Explorers.(Hex) -> Explorers): Scene {
    val (hex, _, by) = nearing { true }
    val found = copy(island = island.copy(terrain = island.terrain + (hex to terrain), hidden = island.hidden - hex)).charted { there(hex) }

    return found.voyage(by, Piles.number(hex), hold.toList())
}

/** A ship at a dock of the council's island, for whoever waits there. */
private fun CatanState.delivering(vararg hold: Cargo): Scene {
    val council = island.council!!
    val by = island.docks.flatMap(island::sidesAt).first { it in island.seaways && it !in council.sides && it.around.none(island.land::contains) }

    return voyage(by, Piles.number(council), hold.toList())
}

internal val netting: Illustration get() = Illustration(
    later { outward(Scenario.FISH).run { listOf(meeting(Terrain.SHOAL) { copy(shoals = mapOf(it to Shoal(5, hasHaul = true))) }.copy(caption = "An empty ship catches the fish"), delivering(Cargo.HAUL).copy(caption = "At a dock, the council takes them")) } },
    "An empty ship beside a shoal with fish takes them aboard. A ship with fish at a dock, a corner with an anchor on the council's island, leaves them there.",
)

internal val bartering: Illustration get() = Illustration(
    later { outward(Scenario.SPICES).run { listOf(meeting(Terrain.JUNGLE, Cargo.CREW) { copy(villages = mapOf(it to SpiceVillage(Boon.VOYAGE))) }.copy(caption = "A crew stays, for a spice sack"), delivering(Cargo.SACK).copy(caption = "At a dock, the council takes it")) } },
    "A ship with a crew beside a village leaves the crew there and has a spice sack in its place. A ship with a sack at a dock of the council's island leaves it there.",
)

/** Each kind of village by itself. */
internal val helping: Illustration get() = Illustration(
    later { listOf(Boon.VOYAGE to "1 farther", Boon.GOLD to "Sell 1 card", Boon.FIVE to "5 wins too").map { (boon, caption) -> Scene(TableView(listOf(pile(PileId("village"), "", boon.token, bare(0, 0, 34, 30), PieceKind.SECTION))), caption) } },
    "Each village has a sign for how it helps: a ship and +1, a card for a gold, or a die that drives a pirate ship off.",
)

/** The card of each mission, and those of whoever is farthest on them. */
internal val List<Mission>.goals: Illustration get() = Illustration(
    later { map { Scene(TableView(listOf(pile(PileId("mission"), "", it.token, bare(0, 0, 46, 30), PieceKind.SECTION))), if (size == 1) "Points for each step" else it.title) } + Scene(tokens(map { it.award }), "1 more point") },
    joinToString(" ") { "The card${if (size == 1) "" else " of ${it.title}"} has a coin for each point you have in all after each step: ${it.points.drop(1).joinToString()}." } + " ${if (size == 1) "Another card is" else "Another card for each is"} worth 1 more point.",
)

internal val prowling: Illustration get() = Illustration(
    later { listOf(openSea.prowling) },
    "A pirate ship is on a hex at sea, and a ship of someone else's pays to come to any of the 6 sides of that.",
)

private val CatanState.prowling: Scene get() {
    val hex = island.sea.filter { it.beside.none(island.fog::contains) }.maxBy { it.beside.count(island.sea::contains) }
    val raided = charted { copy(raider = Raider(Seat(1), hex)) }
    val from = hex.corners.flatMap(island::sidesAt).first { it !in hex.sides && it.hexes.all(island.sea::contains) }
    val seen = (hex.beside + hex).filter(island.terrain::contains).map(Piles::tile) + Piles.number(hex) + hex.sides.map(Piles::ship) + Piles.ship(from)

    return Scene(raided.launched(from).copy(phase = Sailing(), hands = hands.map { GOLD_FOUND }).part(seen.toSet()), goes = hex.sides.mapTo(mutableSetOf(), Piles::ship))
}
