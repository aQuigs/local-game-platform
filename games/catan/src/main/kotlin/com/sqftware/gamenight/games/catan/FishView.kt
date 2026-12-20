package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet

// Where each kind is on the sheet of Traders & Barbarians, after a fishing ground
private const val DISCS = 1
private const val FISH = 7
private const val FACE_DOWN = 10
private const val OLD_BOOT = 11

private fun token(picture: Int, name: String, turn: Int = 0) = Token(TokenSheet.TRADERTOKENS.picture(picture), name, turn)

internal fun lakeToken(numbers: Set<Int>) = Token(TokenSheet.TRADERTILES.picture(LAKES.indexOf(numbers)), Terrain.LAKE.title)

internal val bootToken = token(OLD_BOOT, "Old boot")
internal fun fishToken(fish: Int) = token(FISH + fish - 1, "$fish fish")

/** What the overview card says of it, on a card of its own. */
internal val Favor.card get() = Token(TokenSheet.FISHCARDS.picture(ordinal), "$fish fish: $title")

private val CatanState.row get() = FishRow(frame.printed)

/** The fishing grounds, each with its number upright on it, and the tokens face down and spent. */
internal fun CatanState.fisheryPiles(fishery: Fishery): List<PileView> = fishery.grounds.flatMap { (notch, number) ->
    val turn = frame.turn(island, notch)

    listOf(
        pile(Piles.ground(notch), "Fishing ground", token(0, "Fishing ground", turn), frame.ground(notch, turn)),
        pile(Piles.groundNumber(notch), "$number", token(DISCS + GROUNDS.indexOf(number), "$number"), frame.groundNumber(notch, turn)),
    )
} + listOf(
    counted(Piles.fish, token(FACE_DOWN, "Fish token"), fishery.pool.size, PileLayout.SPREAD, row.pool[0]),
    PileView(Piles.spent, "Spent fish", PileLayout.STACK, fishery.spent.map(::fishToken), row.pool[1], kind = PieceKind.TOKEN),
)

private val GROUNDS = listOf(4, 5, 6, 8, 9, 10)

/** Its tokens by how many fish each has and what they are good for, gray where that is nothing now, for its own player alone, and the boot for all to see. */
internal fun CatanState.catchPiles(fishery: Fishery, seat: Seat, isOwn: Boolean): List<PileView> {
    val boot = pile(Piles.boot(seat), "", bootToken, row.boot).takeIf { fishery.boot == seat }
    if (!isOwn) return listOfNotNull(boot?.copy(layout = PileLayout.ROW, place = PilePlace.AtSeat))

    val counts = (1..3).map { fish -> fishery.catches[seat.index].count { it == fish } }

    return listOfNotNull(
        supply(Piles.fish(seat), "", (1..3).map(::fishToken), counts, row.fish),
        boot,
    ) + Favor.entries.zip(row.favors) { favor, place ->
        pile(Piles.favor(favor), "", favor.card, place, PieceKind.SECTION).copy(faded = if (isInReach(favor, seat)) emptySet() else setOf(0))
    }
}
