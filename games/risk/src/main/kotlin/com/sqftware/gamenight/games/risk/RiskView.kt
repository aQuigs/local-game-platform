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
private const val DIE = 4

internal val setCell = PilePlace.Cell(23, 29, Shade.BARE, columns = 7, rows = 5)

/** As long as so many [dice], for each to lie level with the one it is compared to. */
internal fun diceCell(column: Int, dice: Int) = PilePlace.Cell(column, 21, Shade.BARE, DIE, DIE * max(dice, 1))

/** All see the same, but for their own cards and what they are asked. */
internal fun RiskState.seenBy(seat: Seat): TableView {
    val glows = glows(seat)

    return TableView(
        Territory.entries.map { territory(it, glows[it]) } +
            dice(Piles.attack, "Attack", attack.ifEmpty { List(if (canAttack) dice else 0) { null } }, wins, Dye.RED, column = 1) +
            dice(Piles.defense, "Defense", defense, wins.map { !it }, Dye.WHITE, column = 6) +
            PileView(Piles.set, "Last set", PileLayout.SPREAD, traded.takeLast(3).map { it.face }, setCell, kind = PieceKind.PICTURE_CARD) +
            PileView(Piles.hand(seat), "Hand", PileLayout.SPREAD, hand(seat).map { it.face }, kind = PieceKind.PICTURE_CARD),
        outcome?.lastWord() ?: notice,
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

/** Once the losses are off, all that won nothing are faded. Those yet to be rolled are blank, and count no rolls, or one put there would tumble. */
private fun RiskState.dice(id: PileId, label: String, faces: List<Int?>, wins: List<Boolean>, color: Dye, column: Int): PileView {
    val dice: List<Piece> = faces.map { OddDie(DieShape.LARGE, color, it?.toString().orEmpty()) }
    val faded = if (phase is Phase.Rolled || null in faces) emptySet() else dice.indices.filterTo(mutableSetOf()) { wins.getOrNull(it) != true }

    return PileView(id, label, PileLayout.SPREAD, dice, diceCell(column, dice.size), kind = PieceKind.DIE, faded = faded, rolls = faces.filterNotNull().map { rolls })
}

internal val RiskCard.face get() = PictureCard(CARDS + (territory?.arm?.ordinal ?: Arm.entries.size), territory?.title ?: "Wild")

private fun RiskState.glows(viewer: Seat): Map<Territory, Glow> {
    fun battle(route: Route) = mapOf(route.from to Glow.MOVED, route.to to Glow.THREATENED)
    fun lit(placed: List<Territory>, count: Int = 1) = placed.takeLast(count).associateWith { Glow.MOVED }

    return when (phase) {
        is Phase.Setup if deal.isNotEmpty() -> lit(deal.take(armies.size).map { it.first }, LIT)
        is Phase.Setup -> lit(reserve(viewer).placed)
        is Phase.Placing -> lit(reserve(turn).placed)
        is Phase.Attacking -> phase.route?.let(::battle).orEmpty()
        is Phase.Rolled -> battle(phase.route)
        is Phase.Moving -> listOf(phase.route.from, phase.route.to).associateWith { Glow.MOVED }
        is Phase.Fortifying -> emptyMap()
    }
}

private fun RiskState.facts(): List<Fact> {
    val ofSeats = contenders.seats.flatMap { seat ->
        val cards = hand(seat).size.let { if (it == 1) "1 card" else "$it cards" }

        listOf(Fact(tokens[seat.index].name, "${ownedBy(seat).size}", setOf(seat)), Fact(if (seat in contenders.stillIn) cards else "out", seats = setOf(seat)))
    }

    return ofSeats + listOf(Fact("Next set", "$nextSet")).filter { rules[Risk.rising] }
}

private fun RiskState.ask(seat: Seat): String = when (phase) {
    is Phase.Setup if deal.isNotEmpty() -> ""
    is Phase.Setup if unclaimed.isNotEmpty() -> "Claim a territory"
    is Phase.Placing if mustTrade -> "Trade in three cards"
    is Phase.Setup, is Phase.Placing -> "Place ${armies(reserve(seat).left)}"
    is Phase.Attacking if dice < MOST_DICE -> "Attack with ${Say.dice(dice).word}"
    is Phase.Attacking -> if (phase.route == null) "Attack or stop" else "Attack from ${phase.route.from.title} again?"
    is Phase.Moving -> "Move more to ${phase.route.to.title}?"
    is Phase.Rolled -> "Defend ${phase.route.to.title} with how many?"
    is Phase.Fortifying -> "Pick armies to move"
}.takeIf { phase is Phase.Setup || seat == mover || seat == defender }.orEmpty()

private fun armies(count: Int) = if (count == 1) "1 army" else "$count armies"
