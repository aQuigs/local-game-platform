package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.PictureCard
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.lastWord
import kotlin.math.max

// Pictures of tokens and of cards, after those of other games
private val tokens = listOf("Red", "Blue", "Green", "Yellow", "Black", "Pink", "Neutral").mapIndexed { index, color -> Token(22 + index, color) }
private const val CARDS = 21

/** How many cells across a die is. */
private const val DIE = 3

internal val setCell = PilePlace.Cell(16, 29, Shade.BARE, columns = 7, rows = 6)

/** As long as so many [dice], for each to lie level with the one it is compared to. */
internal fun diceCell(column: Int, dice: Int) = PilePlace.Cell(column, 25, Shade.BARE, DIE, DIE * max(dice, 1))

/** All see the same, but for their own cards and what they are asked. */
internal fun RiskState.seenBy(seat: Seat): TableView {
    val glows = glows(seat)
    val wins = attack.zip(defense) { ours, theirs -> ours > theirs }

    return TableView(
        Territory.entries.map { territory(it, glows[it]) } +
            dice(Piles.attack, "Attack", attack, wins, Dye.RED, column = 0) +
            dice(Piles.defense, "Defense", defense, wins.map { !it }, Dye.WHITE, column = DIE) +
            PileView(Piles.set, "Last set", PileLayout.SPREAD, traded.takeLast(3).map { it.face }, setCell, kind = PieceKind.PICTURE_CARD) +
            PileView(Piles.hand(seat), "Hand", PileLayout.SPREAD, hand(seat).map { it.face }, kind = PieceKind.PICTURE_CARD),
        contenders.outcome?.lastWord() ?: notice,
        facts(),
        board = PrintedBoard.WORLD,
        ask = ask(seat),
    )
}

/** Side by side with no others, since a lone piece that changes would be one turned over. */
private fun RiskState.territory(territory: Territory, glow: Glow?): PileView {
    val army = armies[territory]

    return PileView(
        territory.pile,
        listOfNotNull(territory.title, army?.let { armies(it.count) }).joinToString(),
        PileLayout.SPREAD,
        listOfNotNull(army).map { tokens[it.owner?.index ?: tokens.lastIndex] },
        territory.cell,
        kind = PieceKind.TOKEN,
        counts = listOfNotNull(army?.count),
        glow = listOfNotNull(glow).associateBy { 0 },
    )
}

/** Once the losses are off, all that won nothing are faded. */
private fun RiskState.dice(id: PileId, label: String, faces: List<Int>, wins: List<Boolean>, color: Dye, column: Int): PileView {
    val dice: List<Piece> = faces.map { OddDie(DieShape.LARGE, color, "$it") }
    val faded = if (phase is Phase.Rolled) emptySet() else dice.indices.filterTo(mutableSetOf()) { wins.getOrNull(it) != true }

    return PileView(id, label, PileLayout.SPREAD, dice, diceCell(column, dice.size), kind = PieceKind.DIE, faded = faded, rolls = dice.map { rolls })
}

private val RiskCard.face get() = PictureCard(CARDS + (territory?.arm?.ordinal ?: Arm.entries.size), territory?.title ?: "Wild")

private fun RiskState.glows(viewer: Seat): Map<Territory, Glow> {
    val route = (phase as? Phase.Rolled)?.route ?: (phase as? Phase.Attacking)?.route
    val placed = reserve(if (phase is Phase.Setup) viewer else turn).placed.takeLast(1)

    return when {
        route != null -> mapOf(route.from to Glow.MOVED, route.to to Glow.THREATENED)
        phase is Phase.Moving -> listOf(phase.route.from, phase.route.to).associateWith { Glow.MOVED }
        else -> placed.associateWith { Glow.MOVED }
    }
}

private fun RiskState.facts(): List<Fact> {
    val ofSeats = contenders.seats.flatMap { seat ->
        val cards = hand(seat).size.let { if (it == 1) "1 card" else "$it cards" }

        listOf("${tokens[seat.index].name} ${ownedBy(seat).size}", if (seat in contenders.stillIn || ownedBy(seat).isNotEmpty()) cards else "out").map { Fact(it, seats = setOf(seat)) }
    }

    return ofSeats + listOf(Fact("Next set", "$nextSet")).filter { rules[Risk.rising] }
}

private fun RiskState.ask(seat: Seat): String = when (phase) {
    is Phase.Setup if unclaimed.isNotEmpty() -> "Claim a territory"
    is Phase.Placing if mustTrade -> "Trade in three cards"
    is Phase.Setup, is Phase.Placing -> "Place ${armies(reserve(seat).left)}"
    is Phase.Attacking -> "Attack or stop"
    is Phase.Moving -> "Tap to move more"
    is Phase.Fortifying -> "Fortify from where?"
    is Phase.Rolled -> ""
}.takeIf { phase is Phase.Setup || seat == turn }.orEmpty()

private fun armies(count: Int) = if (count == 1) "1 army" else "$count armies"
