package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet

// Where each kind is on its sheet, after a knight in each color
private const val BARBARIAN = 6
private const val COVERED = 7

private fun token(picture: Int, name: String) = Token(TokenSheet.INVASIONTOKENS.picture(picture), name)

/** The castle of the first box, or the one that comes with 5 and 6 players. */
internal fun castleToken(at: Int) = Token(TokenSheet.CASTLES.picture(at), "Castle")

internal fun riderToken(color: Color) = token(color.ordinal, "${color.title} knight")

internal val barbarianToken = token(BARBARIAN, "Barbarian")

/** A number that is turned over. */
internal val coveredToken = token(COVERED, "Conquered")

/** The barbarians on each hex, and those yet to land, and the knights on the paths, with wherever the mover may put any now. */
internal fun CatanState.invasionPiles(invasion: Invasion, reach: Set<PileId>): List<PileView> = with(invasion) {
    val hordes = barbarians.filter { (hex, count) -> count > 0 || Piles.barbarians(hex) in reach }
    val paths = island.sides.filter { it in riders || Piles.rider(it) in reach }

    hordes.map { (hex, count) ->
        PileView(Piles.barbarians(hex), "Barbarians", PileLayout.SPREAD, List(count) { barbarianToken }, frame.horde(hex), gaps = (count until HORDE).toSet(), kind = PieceKind.TOKEN)
    } + paths.map { pile(Piles.rider(it), "Path", riders[it]?.let { rider -> riderToken(color(rider.seat)) }, frame.rider(it)) } +
        counted(Piles.supply, barbarianToken, afloat, PileLayout.STACK, frame.specials.last())
}

internal fun CatanState.prisonerPiles(invasion: Invasion, seat: Seat, isOwn: Boolean): List<PileView> =
    listOf(counted(Piles.won(seat), barbarianToken.copy(name = "Prisoner"), invasion.prisoners[seat.index], PileLayout.STACK, GoldRow(frame.printed).prisoners).before(isOwn))
