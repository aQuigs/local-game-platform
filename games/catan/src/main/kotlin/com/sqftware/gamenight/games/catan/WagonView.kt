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

/** The picture of a trade [hex], with its sea to the sea of the [island]. */
internal fun marketToken(island: Island, hex: Hex): Token {
    val terrain = island.terrain.getValue(hex)
    val shut = hex.corners.map { it !in island.plazas.getValue(hex) }
    val turned = shut.indices.firstOrNull { shut[it] && shut[(it + 1) % shut.size] }?.let { (it - MARKETS.getValue(terrain)).mod(shut.size) }

    return Token(TokenSheet.TRADEHEXES.picture(MARKETS.keys.indexOf(terrain) + if (turned == null) MARKETS.size else 0), terrain.title, turn = (turned ?: 0) * 360 / shut.size)
}

internal val Train.card get() = Print.valueOf("TRAIN_${ordinal + 1}")

/** The wagons at each corner and on each plaza, and the barbarians on the paths, with wherever the mover may move any now. */
internal fun CatanState.wagonPiles(own: Wagons): List<PileView> =
    (own.wagons.values.map { it.at } + (island.corners + island.sides.flatMap { it.ends }).filter { Piles.stop(it) in reach }).distinct().map { corner ->
        val wagons = own.standing(corner).map { wagonToken(color(it)) }

        PileView(Piles.stop(corner), if (corner.isPlaza) "Plaza" else "Wagons", PileLayout.SPREAD, wagons, frame.stop(corner, wagons.size, clear(corner)), kind = PieceKind.TOKEN)
    } + paths(own.barbarians.associateWith { barbarianToken }, everywhere = phase is Shifting)

/** Toward which hex wagons stand beside a building, on land if it can be, or on a plaza, for none of its paths to be there, where they would cover a barbarian. */
private fun CatanState.clear(corner: Corner): Hex? = when {
    corner.isPlaza -> corner.hexes.single().let { hex -> (hex.corners - island.plazas.getValue(hex).toSet()).map { it.hexes.toSet() - hex }.reduceOrNull(Set<Hex>::intersect)?.singleOrNull() }
    corner in buildings -> corner.hexes.filter { it !in island.plazas }.let { clear -> clear.firstOrNull(island.land::contains) ?: clear.first() }
    else -> null
}

/** What the wagon of [seat] carries, and for its own player what it has delivered and the next card of its baggage train, with what that costs. */
internal fun CatanState.loadPiles(own: Wagons, seat: Seat, isOwn: Boolean): List<PileView> {
    val wagon = own.wagons[seat] ?: return emptyList()
    val row = GoldRow(frame.printed)

    return listOfNotNull(
        pile(Piles.kept(seat), "", wagon.load?.let(::wareToken), row.load).before(isOwn),
        counted(Piles.won(seat), deliveredToken, wagon.delivered, PileLayout.STACK, row.delivered).takeIf { isOwn },
        PileView(Piles.train(seat), "", PileLayout.STACK, listOfNotNull(wagon.train.next?.card?.back?.let(::PrintedCard)), row.train, deck = Deck.TRADERS).takeIf { isOwn },
    )
}
