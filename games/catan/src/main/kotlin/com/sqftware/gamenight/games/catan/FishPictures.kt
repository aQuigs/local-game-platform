package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.later

private val me = Seat(0)

/** The Fishermen's island with nothing built on it. */
private val bareWaters get() = TradersBarbarians.start(TradersBarbarians.players.first, Rules.DEFAULT, seed = 0).bare

internal val fishing: Illustration get() = Illustration(
    later {
        val (notch, number) = bareWaters.fishery.grounds.entries.first()
        val coast = notch.hexes.filter(bareWaters.island.land::contains).map(Piles::tile)
        val lake = bareWaters.island.run { land.first { terrain[it] == Terrain.LAKE } }

        listOf(
            bareWaters.catching("Settlement", bareWaters.island.shore(notch).first().other(notch), number, coast + Piles.ground(notch) + Piles.groundNumber(notch)),
            bareWaters.catching("City", lake.corners.first(), Terrain.LAKE.numbers.first(), listOf(Piles.tile(lake)), isCity = true),
        )
    },
    "A settlement at the end of a fishing ground catches one token on its number, and a city at a lake two on any of its numbers.",
)

/** Those [places], with a building at [home], and what the [number] brings it. */
private fun CatanState.catching(caption: String, home: Corner, number: Int, places: List<PileId>, isCity: Boolean = false): Scene {
    val built = copy(buildings = mapOf(home to Building(me, isCity)))
    val caught = own.unfolded(built.copy(dice = listOf(number))).fishery.catches[me.index].mapIndexed { at, fish -> beside("caught $at", fishToken(fish), column = at * TOKEN) }

    return Scene(built.part(places.toSet() + Piles.corner(home)), caption, next = TableView(caught))
}

internal val favors: Illustration get() = later { Favor.entries.map { Scene(TableView(listOf(beside("favor", it.card, kind = PieceKind.SECTION, wide = 22, tall = CARD_TALL))), it.title) } }
    .captioned("With 2, 3, 4, 5 and 7 fish:")

internal val oldBoot: Illustration get() = Illustration(later { listOf(Scene(laid(listOf(bootToken), kind = PieceKind.TOKEN))) }, "The token has a boot on it instead of fish.")
