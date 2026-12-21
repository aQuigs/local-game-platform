package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.capitalized

// Where each kind starts on its sheet, after a wagon in each color
private const val LOADS = 6
private const val DELIVERED = 10

private fun token(picture: Int, name: String) = Token(TokenSheet.WAGONTOKENS.picture(picture), name)

internal fun wagonToken(color: Color) = token(color.ordinal, "${color.title} wagon")

internal fun wareToken(ware: Ware) = token(LOADS + ware.ordinal, capitalized(ware.name))

private val deliveredToken = token(DELIVERED, "Delivered")

/** Each on the coast, by its first corner with no path from the plaza, clockwise, as it is drawn. */
private val MARKETS = mapOf(Terrain.CASTLE to 4, Terrain.QUARRY to 1, Terrain.GLASSWORKS to 1)

/** The side of a trade [hex] toward the sea, which no path from its plaza comes to, if it has one. */
private fun Island.shut(hex: Hex) = hex.sides.firstOrNull { side -> side.ends.none(plazas.getValue(hex)::contains) }

/** The picture of a trade [hex], with its sea to the sea of the [island]. */
internal fun marketToken(island: Island, hex: Hex): Token {
    val terrain = island.terrain.getValue(hex)
    val turned = island.shut(hex)?.let { (hex.sides.indexOf(it) - MARKETS.getValue(terrain)).mod(hex.sides.size) }

    return Token(TokenSheet.TRADEHEXES.picture(MARKETS.keys.indexOf(terrain) + if (turned == null) MARKETS.size else 0), terrain.title, turn = (turned ?: 0) * 360 / hex.sides.size)
}

internal val Train.card get() = Print.valueOf("TRAIN_${ordinal + 1}")

/** The wagons at each corner and on each plaza, and the barbarians on the paths, with wherever the mover may move any now. */
internal fun CatanState.wagonPiles(own: Wagons): List<PileView> =
    (own.wagons.values.map { it.at } + island.stops.filter { Piles.stop(it) in reach }).distinct().map { corner ->
        val wagons = own.standing(corner).map { wagonToken(color(it)) }

        PileView(Piles.stop(corner), if (corner.isPlaza) "Plaza" else "Wagons", PileLayout.SPREAD, wagons, frame.stop(corner, wagons.size, clear(corner)), kind = PieceKind.TOKEN)
    } + paths(own.barbarians.associateWith { listOf(barbarianToken) })

/** Toward which hex wagons stand, to cover no barbarian on the paths there: beside a building toward land if there is any, and on a plaza toward the sea. */
private fun CatanState.clear(corner: Corner): Hex? = when {
    corner.isPlaza -> corner.hexes.single().let { hex -> island.shut(hex)?.let { (it.hexes - hex).single() } }
    corner in buildings -> (corner.hexes - island.plazas.keys).maxBy(island.land::contains)
    else -> null
}

/** What the wagon of [seat] carries, and for its own player what it has delivered and the next card of its baggage train, with what that costs. */
internal fun CatanState.loadPiles(own: Wagons, seat: Seat, isOwn: Boolean): List<PileView> {
    val wagon = own.wagons[seat] ?: return emptyList()
    val row = goldRow

    return listOfNotNull(
        pile(Piles.kept(seat), "", wagon.load?.let(::wareToken), row.load).before(isOwn),
        counted(Piles.won(seat), deliveredToken, wagon.delivered, PileLayout.STACK, row.delivered).takeIf { isOwn },
        PileView(Piles.train(seat), "", PileLayout.STACK, listOfNotNull(wagon.train.next?.card?.back?.let(::PrintedCard)), row.train, deck = Deck.TRADERS).takeIf { isOwn },
    )
}
