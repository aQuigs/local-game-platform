package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet

// Where each kind starts on its sheet, one in each color, the first two once for each thing they may hold
private const val SHIPS = 0
private const val HARBORS = 4
private const val SETTLERS = 8
private const val CREWS = 9
private const val RAIDERS = 10
private const val MARKERS = 11

private val EACH = Color.entries.size

/** How a hold or a basin may be filled, in the order of its pictures. */
private val LOADS = listOf(emptyList(), listOf(Cargo.SETTLER), listOf(Cargo.CREW), listOf(Cargo.CREW, Cargo.CREW))

private fun token(kind: Int, color: Color, name: String, turn: Int = 0) = Token(TokenSheet.EXPLORERTOKENS.picture(kind * EACH + color.ordinal), "${color.title} $name", turn)

private val lairToken = Token(TokenSheet.EXPLORERTOKENS.picture((MARKERS + 1) * EACH), "Pirate lair")

/** What is yet to be found, in the north and in the south, and a gold field. */
private val backs = listOf("Unexplored, green moon", "Unexplored, orange sun").mapIndexed { at, name -> Token(TokenSheet.EXPLORERTILES.picture(at), name) }
private val goldField = Token(TokenSheet.EXPLORERTILES.picture(2), "Gold field")

private fun loaded(kind: Int, color: Color, name: String, hold: List<Cargo>, turn: Int = 0): Token {
    val told = hold.groupingBy { it.build.title.lowercase() }.eachCount().entries.joinToString(" and ") { (what, count) -> if (count == 1) "a $what" else "$count ${what}s" }

    return token(kind + LOADS.indexOf(hold.sorted()), color, if (told.isEmpty()) name else "$name with $told", turn)
}

internal fun shipToken(color: Color, hold: List<Cargo>, turn: Int = 0) = loaded(SHIPS, color, "ship", hold, turn)

internal fun raiderToken(color: Color) = token(RAIDERS, color, "pirate ship")

internal fun crewToken(color: Color) = token(CREWS, color, "crew")

internal fun explorerToken(color: Color, build: Build, turn: Int) = when (build) {
    Build.VESSEL -> shipToken(color, emptyList(), turn)
    Build.SETTLER -> token(SETTLERS, color, "settler")
    Build.CREW -> crewToken(color)
    else -> loaded(HARBORS, color, "harbor settlement", emptyList())
}

/** A harbor settlement with what is in its basin, where there are any. */
internal fun CatanState.harborToken(corner: Corner, building: Building): Token? = (own as? Explorers)?.takeIf { building.isCity }?.let { loaded(HARBORS, color(building.seat), "harbor settlement", it.basin(corner)) }

/** Whether it goes into a ship or a basin, which then looks another way. */
internal fun isStowed(piece: Piece) = piece is Token && TokenSheet.EXPLORERTOKENS.run { piece.picture in picture(SETTLERS * EACH) until picture(RAIDERS * EACH) }

internal fun isShip(piece: Piece) = piece is Token && TokenSheet.EXPLORERTOKENS.run { piece.picture in picture(SHIPS) until picture(HARBORS * EACH) }

/** What a hex looks like that only Explorers & Pirates has. */
internal fun CatanState.explorerTile(hex: Hex): Token? = when (island.terrain.getValue(hex)) {
    Terrain.FOG -> backs[if (hex.down < 0) 0 else 1]
    Terrain.GOLD -> goldField
    else -> null
}

/** The ships along each side of a hex, with wherever the mover may put one, the pirate ship, and what is on the gold fields. */
internal fun CatanState.explorerPiles(own: Explorers): List<PileView> {
    val sides = (own.ships.values.map { it.at } + island.seaways.filter { Piles.ship(it) in reach }).distinct()
    val ships = sides.map { side ->
        val there = own.along(side).map(own.ships::getValue)
        val turn = frame.turn(side, Build.SHIP)

        PileView(
            Piles.ship(side), "Ships", PileLayout.SPREAD, there.map { shipToken(color(it.seat), it.hold, turn) }, frame.berth(side, there.size), kind = PieceKind.TOKEN,
            turned = if (there.isEmpty()) lying(turn) else emptyMap(),
        )
    }
    val raider = own.raider?.let { pile(Piles.number(it.at), "Pirate ship", raiderToken(color(it.seat)), frame.number(it.at)) }
    val open = (phase as? Prowling)?.open(this).orEmpty().filter { it != own.raider?.at }.map { pile(Piles.number(it), "Sea", null, frame.number(it)) }
    val lairs = own.lairs.flatMap { (hex, lair) ->
        listOfNotNull(
            pile(Piles.number(hex), "Pirate lair", lairToken, frame.number(hex)).takeIf { !lair.isCaptured },
            PileView(Piles.crews(hex), "Crews", PileLayout.SPREAD, lair.crews.map { crewToken(color(it)) }, frame.crews(hex), kind = PieceKind.TOKEN).takeIf { lair.crews.isNotEmpty() },
        )
    }

    return ships + listOfNotNull(raider) + open + lairs
}

/** How what the mover may put on a side would lie there, by where it is now: a new ship, or any of its own that no other is in the same place as and looks unlike. */
private fun CatanState.lying(turned: Int): Map<Int, Piece> = when (phase) {
    is Sailing -> mine.entries.groupBy({ (id, ship) -> exploring.along(ship.at).indexOf(id) }, { it.value.hold }).mapNotNull { (at, holds) -> holds.distinct().singleOrNull()?.let { at to shipToken(color(turn), it, turned) } }.toMap()
    is Embarking -> tray.lying(Build.VESSEL) { shipToken(color(it), listOf(Cargo.SETTLER), turned) }
    else -> tray.lying(Build.VESSEL) { shipToken(color(it), emptyList(), turned) }
}
