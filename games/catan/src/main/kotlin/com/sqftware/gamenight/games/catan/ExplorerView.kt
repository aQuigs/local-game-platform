package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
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

/** How a hold or a basin may be filled, in the order of its pictures, of which those with anything the council wants come after all else. */
private val LOADS = listOf(
    emptyList(), listOf(Cargo.SETTLER), listOf(Cargo.CREW), listOf(Cargo.CREW, Cargo.CREW),
    listOf(Cargo.HAUL), listOf(Cargo.SACK), listOf(Cargo.SACK, Cargo.SACK), listOf(Cargo.CREW, Cargo.SACK),
)
private const val LADEN = 13
private const val LADEN_FROM = 4

private fun token(kind: Int, color: Color, name: String, turn: Int = 0) = Token(TokenSheet.EXPLORERTOKENS.picture(kind * EACH + color.ordinal), "${color.title} $name", turn)

private val lairToken = Token(TokenSheet.EXPLORERTOKENS.picture((MARKERS + 1) * EACH), "Pirate lair")
private val haulToken = Token(TokenSheet.EXPLORERTOKENS.picture((MARKERS + 1) * EACH + 1 + Mission.entries.size), "Fish haul")
private val sackToken = Token(TokenSheet.EXPLORERTOKENS.picture((MARKERS + 1) * EACH + 2 + Mission.entries.size), "Spice sack")

internal val Mission.token get() = Token(TokenSheet.MISSIONS.picture(ordinal), title)
internal val Mission.award get() = Token(TokenSheet.EXPLORERTOKENS.picture((MARKERS + 1) * EACH + 1 + ordinal), card)

/** What is yet to be found, in the north and in the south, and a gold field. */
private val backs = listOf("Unexplored, green moon", "Unexplored, orange sun").mapIndexed { at, name -> Token(TokenSheet.EXPLORERTILES.picture(at), name) }
private val goldField = Token(TokenSheet.EXPLORERTILES.picture(2), "Gold field")
private val shoalTiles = (1..6).map { Token(TokenSheet.EXPLORERTILES.picture(2 + it), "Fish shoal, $it") }
internal val Boon.token get() = Token(TokenSheet.EXPLORERTILES.picture(9 + ordinal), "Village, $told")
private val councilTile = Token(TokenSheet.EXPLORERTILES.picture(9 + Boon.entries.size), "Council of Catan")

private fun loaded(kind: Int, color: Color, name: String, hold: List<Cargo>, turn: Int = 0): Token {
    val load = LOADS.indexOf(hold.sorted())

    return token(kind + load + if (load < LADEN_FROM) 0 else LADEN - LADEN_FROM, color, if (hold.isEmpty()) name else "$name with ${hold.told}", turn)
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

internal fun isShip(piece: Piece) = piece is Token && TokenSheet.EXPLORERTOKENS.run { listOf(SHIPS, LADEN).any { piece.picture in picture(it * EACH) until picture((it + LADEN_FROM) * EACH) } }

/** What a hex looks like that only Explorers & Pirates has. */
internal fun Explorers.explorerTile(hex: Hex, terrain: Terrain): Token? = when (terrain) {
    Terrain.FOG -> backs[if (hex.down < 0) 0 else 1]
    Terrain.GOLD -> goldField
    Terrain.SHOAL -> shoalTiles[shoals.getValue(hex).number - 1]
    Terrain.JUNGLE -> villages.getValue(hex).boon.token
    Terrain.COUNCIL -> councilTile
    else -> null
}

/** The ships along each side of a hex, with wherever the mover may put one, the pirate ship, and whatever waits on a hex or may be brought there. */
internal fun CatanState.explorerPiles(own: Explorers): List<PileView> {
    val docked = own.ships.values.groupBy { it.at }
    val looks = mutableMapOf<Int, Map<Int, Piece>>()
    val ships = (docked.keys + island.seaways.filter { Piles.ship(it) in reach }).map { side ->
        val there = docked[side].orEmpty()
        val turn = frame.turn(side, Build.SHIP)

        PileView(
            Piles.ship(side), "Ships", PileLayout.SPREAD, there.map { shipToken(color(it.seat), it.hold, turn) }, frame.berth(side, there.size), kind = PieceKind.TOKEN,
            turned = if (there.isEmpty()) looks.getOrPut(turn) { lying(turn) } else emptyMap(),
        )
    }
    val raider = own.raider?.let { pile(Piles.number(it.at), "Pirate ship", raiderToken(color(it.seat)), frame.number(it.at)) }
    val open = (phase as? Prowling)?.open(this).orEmpty().filter { it != own.raider?.at && it !in own.shoals }.map { pile(Piles.number(it), "Sea", null, frame.number(it)) }
    val lairs = own.lairs.flatMap { (hex, lair) ->
        listOfNotNull(
            pile(Piles.number(hex), "Pirate lair", lairToken, frame.number(hex, below = true)).takeIf { !lair.isCaptured },
            ashore(hex, lair.crews, frame.crews(hex)),
        )
    }
    val fish = own.shoals.filterKeys { it != own.raider?.at }.map { (hex, shoal) -> pile(Piles.number(hex), "Fish shoal", haulToken.takeIf { shoal.hasHaul }, frame.number(hex, below = true)) }
    val spices = own.villages.flatMap { (hex, village) -> listOfNotNull(pile(Piles.number(hex), "Village", sackToken.takeIf { village.friends.size < seats.size }, frame.spices(hex)), ashore(hex, village.friends, frame.friends(hex))) }
    val docks = island.council?.let { pile(Piles.number(it), "Council of Catan", null, frame.number(it)) }

    return ships + listOfNotNull(raider, docks) + open + lairs + fish + spices + missionPiles(own)
}

/** The [crews] on a hex, by whose they are. */
private fun CatanState.ashore(hex: Hex, crews: Collection<Seat>, place: PilePlace) =
    PileView(Piles.crews(hex), "Crews", PileLayout.SPREAD, crews.map { crewToken(color(it)) }, place, kind = PieceKind.TOKEN).takeIf { crews.isNotEmpty() }

/** The card of each mission, and what marks how far everyone is on it. */
private fun CatanState.missionPiles(own: Explorers) = own.missions.entries.zip(frame.missions).flatMap { (entry, place) ->
    val (mission, track) = entry

    listOf(pile(Piles.mission(mission), mission.title, mission.token, place, PieceKind.SECTION)) + seats.groupBy { track.steps[it.index] }.map { (step, those) ->
        PileView(Piles.step(mission, step), "Step $step", PileLayout.SPREAD, those.map { token(MARKERS, color(it), "marker") }, step(place, step), kind = PieceKind.TOKEN)
    }
}

/** The card of each mission that a seat is the farthest on. */
internal fun awardPiles(own: Explorers, seat: Seat, isOwn: Boolean, place: PilePlace) = own.missions.filterValues { it.first == seat }.keys.takeIf { it.isNotEmpty() }
    ?.let { listOf(PileView(Piles.won(seat), "", PileLayout.SPREAD, it.map { mission -> mission.award }, place, kind = PieceKind.TOKEN).before(isOwn)) }.orEmpty()

/** How what the mover may put on a side would lie there, by where it is now: a new ship, or one of its own, which the host shows first where another of them in the same place looks unlike it. */
private fun CatanState.lying(turned: Int): Map<Int, Piece> =
    if (phase is Sailing) mine.entries.associate { (id, ship) -> exploring.along(ship.at).indexOf(id) to shipToken(color(turn), ship.hold, turned) }
    else tray.lying(Build.VESSEL) { shipToken(color(it), if (phase is Embarking) listOf(Cargo.SETTLER) else emptyList(), turned) }
