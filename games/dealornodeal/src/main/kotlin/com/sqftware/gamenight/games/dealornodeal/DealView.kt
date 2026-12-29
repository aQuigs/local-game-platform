package com.sqftware.gamenight.games.dealornodeal

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.twoDigits

/** A sum in cents as it is said. Only the smallest is not in whole dollars. */
internal val Int.money: String get() = if (this < 100) "$.$twoDigits" else (this / 100).dollars

/** The numbers of the cases on each step of the stage, from the back. */
private val steps = listOf(21..26, 14..20, 7..13, 1..6)

/** How many sums there are on each side. */
private const val DOWN = 13

/** All see the same. */
internal fun DealState.view(isBanker: Boolean): TableView {
    val found = stage.opened.map(stage::sum).toSet()
    val sums = DealOrNoDeal.sums.mapIndexed { index, sum ->
        Panel(PanelMake.SUM, sum.money.drop(1), lead = "$").at(bare(index / DOWN * 52, index % DOWN * 4, 32, 4), PileId("sum$index"), label = if (sum in found) "Gone" else "", isFaded = sum in found)
    }

    return TableView(
        sums + contestant() + if (phase == Phase.ENTERING) emptyList() else cases() + podium() + offers(),
        notice,
        facts(),
        board = PrintedBoard.STUDIO,
        ask = when (phase) {
            Phase.PICKING -> "Pick a case to keep"
            Phase.OPENING -> "Open a case"
            Phase.CALLING if isBanker -> "What do you offer?"
            Phase.NAMING if isBanker -> with(DealOrNoDeal.ownOffers) { "${if (isRefused) "It has to be" else "Offer"} ${first.dollars} to ${last.dollars}" }
            Phase.OFFERED -> "Deal, or no deal?"
            Phase.DEALING -> "Deal for ${stage.offers.last().money}?"
            Phase.TRADING -> "Keep your case?"
            else -> ""
        },
        hasKeyboard = isBanker && phase == Phase.NAMING,
        signs = DealOrNoDeal.ownOffer.signs,
    )
}

/** The cases that are left, and the last to be opened until there is something else to look at. */
private fun DealState.cases(): List<PileView> {
    val last = stage.opened.lastOrNull().takeIf { phase in setOf(Phase.CALLING, Phase.NAMING) || phase == Phase.OPENING && stage.opened.size !in CALLS }

    return steps.flatMapIndexed { step, numbers ->
        val left = (PrintedBoard.STUDIO.columns - numbers.count() * 12) / 2

        numbers.mapIndexedNotNull { index, number ->
            val panel = if (number == last) stage.opened(number) else Panel(PanelMake.CASE, "$number").takeIf { number in stage.closed }

            panel?.at(bare(left + index * 12, 52 + step * 10, 12, 10), DealOrNoDeal.case(number), "Case $number")
        }
    }
}

private fun Stage.opened(number: Int) = Panel(PanelMake.OPEN_CASE, sum(number).money)

private fun DealState.contestant() = Panel(PanelMake.PLAIN, turn.named).at(bare(33, 0, 18, 5), PileId("contestant"))

/** Where the contestant's own case stands, under their name. */
private fun DealState.podium(): PileView {
    val isOpen = phase == Phase.OPENED || phase == Phase.DONE
    val case = stage.own?.let { if (isOpen) stage.opened(it) else Panel(PanelMake.CASE, "$it") }

    return PileView(DealOrNoDeal.podium, "Case to keep", PileLayout.STACK, listOfNotNull(case), bare(33, 6, 18, 15), kind = PieceKind.PANEL)
}

private fun DealState.offers(): List<PileView> {
    val offers = stage.offers
    val now = offers.lastOrNull().takeIf { phase in Phase.OFFERED..Phase.DEALING || stage.isDeal }
    val before = if (now == null) offers else offers.dropLast(1)

    return listOfNotNull(
        now?.let { Panel(PanelMake.PLAIN, it.money, lead = if (stage.isDeal) "Deal" else "Offer").at(bare(33, 23, 18, 12), PileId("offer")) },
        before.takeIf { it.isNotEmpty() }?.let { Panel(PanelMake.PLAIN, it.takeLast(3).joinToString(" ") { sum -> sum.money }, lead = "Turned down").at(bare(33, 36, 18, 15), PileId("before")) },
    )
}

private fun DealState.facts(): List<Fact> {
    val winnings = stages.mapIndexed { seat, stage -> Fact("Won", stage.won?.money ?: "–", setOf(Seat(seat))) }
    val toOpen = if (phase == Phase.OPENING) Fact("Cases to open", "${stage.left}") else null

    return winnings + listOfNotNull(banker?.let { Fact("Banker", seats = setOf(it)) }, Fact("Round", "$round"), toOpen)
}
