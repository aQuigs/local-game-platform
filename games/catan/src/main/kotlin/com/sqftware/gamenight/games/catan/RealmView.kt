package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.capitalized

// Where each kind is on the sheet of Cities & Knights, after the knights and the walls of each color
private const val EACH = 7
private const val WALL = 6
private const val METROPOLIS = 42
private const val MERCHANT = 43
private const val BARBARIANS = 44

private fun token(picture: Int, name: String) = Token(TokenSheet.KNIGHTTOKENS.picture(picture), name)

private val barbarianShip = token(BARBARIANS, "Barbarians")

/** What only Cities & Knights builds with, a knight as it is in its supply. */
internal fun knightly(color: Color, build: Build): Token = when (build) {
    Build.WALL -> token(EACH * color.ordinal + WALL, "${color.title} city wall")
    Build.METROPOLIS -> token(METROPOLIS, "Metropolis")
    Build.MERCHANT -> token(MERCHANT, "Merchant")
    else -> knight(color, build.ordinal - Build.KNIGHT.ordinal, isActive = false)
}

/** Whether this has a place of its own by a city or a number, for all that it is put there. */
internal fun liesBeside(piece: Piece) = piece is Token && TokenSheet.KNIGHTTOKENS.run { piece.picture == picture(METROPOLIS) || piece.picture == picture(MERCHANT) || Color.entries.any { piece.picture == picture(EACH * it.ordinal + WALL) } }

private fun knight(color: Color, at: Int, isActive: Boolean) =
    token(EACH * color.ordinal + 2 * at + (if (isActive) 1 else 0), "${color.title} ${listOf("basic", "strong", "mighty")[at]} knight, ${if (isActive) "active" else "inactive"}")

internal fun CatanState.token(knight: Knight) = knight(color(knight.seat), knight.rank - 1, knight.isActive)

/** The next level of an area with what it costs, or the last once that is built. */
internal fun marker(area: Area, level: Int) = Token(TokenSheet.IMPROVEMENTS.picture(area.ordinal * Area.GREATEST + level - 1), "${area.titles[level - 1]}, level $level of ${area.name.lowercase()}")

/** A gate or the barbarians' ship. */
internal fun CatanState.eventDie() = OddDie(DieShape.LARGE, Dye.WHITE, if (dice.size < 3) "" else if (gate == null) OddDie.SHIP else OddDie.GATE, gate?.dye)

private val Area.dye get() = when (this) {
    Area.TRADE -> Dye.YELLOW
    Area.POLITICS -> Dye.BLUE
    Area.SCIENCE -> Dye.GREEN
}

/** The barbarians on their way with how strong they would be now, the progress cards yet to be drawn, and what stands on the island: walls, metropolises and the merchant. */
internal fun CatanState.realmPiles(realm: Realm): List<PileView> =
    frame.voyage.mapIndexed { at, place ->
        val isThere = at == realm.ship

        PileView(Piles.voyage(at), "Barbarians", PileLayout.SPREAD, listOfNotNull(barbarianShip.takeIf { isThere }), place, kind = PieceKind.TOKEN, counts = listOf(barbarians).filter { isThere && it > 0 })
    } +
        Area.entries.zip(frame.decks) { area, place ->
            PileView(Piles.deck(area), "${capitalized(area.name)} cards", PileLayout.STACK, List(realm.decks.getValue(area).size) { PrintedCard(area.back) }, place, deck = Deck.PROGRESS)
        } +
        realm.walls.map { pile(Piles.wall(it), "City wall", knightly(color(buildings.getValue(it).seat), Build.WALL), frame.wall(it)) } +
        realm.metropolises.map { (area, city) -> pile(Piles.metropolis(area), "Metropolis of ${area.name.lowercase()}", token(METROPOLIS, "Metropolis of ${area.name.lowercase()}"), frame.metropolis(city)) } +
        listOfNotNull(realm.merchant?.let { pile(Piles.merchant, "Merchant", token(MERCHANT, "${color(it.seat).title}'s merchant"), frame.merchant(it.hex)) })

/** The next improvement of each area for its own player to buy, faded once there is none, and for the others the last ones that it has. */
internal fun CatanState.markers(realm: Realm, seat: Seat, isOwn: Boolean): List<PileView> {
    val levels = realm.levels[seat.index]

    return if (isOwn) Area.entries.map { area ->
        val level = levels.getValue(area)

        pile(Piles.marker(seat, area), "", marker(area, minOf(level + 1, Area.GREATEST)), frame.markers[area.ordinal]).copy(faded = if (level == Area.GREATEST) setOf(0) else emptySet())
    } else listOf(PileView(Piles.improvements(seat), "", PileLayout.ROW, levels.filterValues { it > 0 }.map { (area, level) -> marker(area, level) }, kind = PieceKind.TOKEN))
}
