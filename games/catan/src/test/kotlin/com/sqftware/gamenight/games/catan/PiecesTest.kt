package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Token
import org.junit.Assert.assertEquals
import org.junit.Test

class PiecesTest {
    /** Or it would be a picture of another side of it that is turned, lit from wherever that puts the light. */
    @Test
    fun everyRoadShipAndBridgeIsSeenAsItLiesOnAnyMap() = onEveryMap { state ->
        for (build in listOf(Build.ROAD, Build.SHIP, Build.BRIDGE)) for (side in state.island.sides(build)) {
            assertEquals("$build at $side", 0, piece(Color.RED, build, state.frame.turn(side, build)).asSeen.turn)
        }
    }

    /** With a road or a ship on every path, and a building on every corner or on none, where marks lie. */
    @Test
    fun onlyWoodLiesOverTheRestOnAnyMap() {
        val solid = mutableSetOf<String>()

        onEveryMap { state ->
            val routes = state.scenario.routes.flatMap { build -> state.island.sides(build).map { it to Laid(me, build) } }
            val buildings = state.island.corners.associateWith { Building(me, chits = 1) }

            for (laid in listOf(routes, routes.reversed())) for (built in listOf(buildings, emptyMap())) {
                val filled = state.copy(routes = laid.toMap(), buildings = state.buildings + built)

                for (pile in Catan.view(filled, me).piles) if (pile.place is PilePlace.Cell) for (token in pile.pieces.filterIsInstance<Token>().filter { it.isSolid }) {
                    solid += token.name.removePrefix("${Color.entries.firstOrNull { token.name.startsWith(it.title) }?.title} ").lowercase()
                }
            }
        }

        assertEquals(
            setOf(
                "road", "ship", "bridge", "settlement", "city", "city wall", "harbor settlement", "robber", "pirate", "basic knight, inactive", "strong knight, inactive", "mighty knight, inactive",
                "barbarian", "barbarians", "camel", "ship with a settler", "settler", "crew", "marker",
            ),
            solid,
        )
    }

    private fun onEveryMap(check: (CatanState) -> Unit) {
        for (rules in everyRules) for (players in Catan.players) check(Catan.start(players, rules, seed = 1))
    }
}
