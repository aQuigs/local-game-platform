package com.sqftware.gamenight.games.wheeloffortune

import com.sqftware.gamenight.games.wheeloffortune.WheelOfFortune.toPick
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.PrizeWheel
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Wedge
import com.sqftware.gamenight.table.WedgeColor
import com.sqftware.gamenight.table.WedgeColor.AMBER
import com.sqftware.gamenight.table.WedgeColor.BLACK
import com.sqftware.gamenight.table.WedgeColor.BLUE
import com.sqftware.gamenight.table.WedgeColor.ORANGE
import com.sqftware.gamenight.table.WedgeColor.PINK
import com.sqftware.gamenight.table.WedgeColor.PURPLE
import com.sqftware.gamenight.table.WedgeColor.RED
import com.sqftware.gamenight.table.WedgeColor.ROSE
import com.sqftware.gamenight.table.WedgeColor.ROYAL_BLUE
import com.sqftware.gamenight.table.WedgeColor.SILVER
import com.sqftware.gamenight.table.WedgeColor.YELLOW
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named

internal const val BANKRUPT = "BANKRUPT"
internal const val LOSE_A_TURN = "LOSE A TURN"

private infix fun String.on(color: WedgeColor) = Wedge(this, color)

// Clockwise as on the nighttime show of June 8, 1990, by its film. Where a prize lay on a wedge, what was under it is from other nights of that season
private val FIRST = listOf(
    BANKRUPT on BLACK, "$750" on YELLOW, "$800" on BLUE, "$300" on RED, "$200" on AMBER, "$1000" on PINK, "$500" on YELLOW, "$400" on PURPLE,
    "$300" on BLUE, "$200" on RED, "$500" on YELLOW, ("$700" on PINK).copy(token = "Free SPIN"), "$200" on AMBER, "$500" on BLUE, "$450" on RED, LOSE_A_TURN on YELLOW,
    "$200" on PURPLE, "$400" on AMBER, "$250" on PINK, "$150" on BLUE, "$400" on RED, "$900" on AMBER, "$250" on PURPLE, "$350" on ORANGE,
)
private val SECOND = FIRST.map { if (it.words == "$1000") Wedge("$2500", ROYAL_BLUE, isGlittering = true) else it }
private val THIRD = listOf(
    BANKRUPT on BLACK, "$500" on PINK, "$400" on BLUE, "$250" on PURPLE, LOSE_A_TURN on YELLOW, "$800" on RED, "$150" on PURPLE, "$450" on BLUE,
    "$700" on AMBER, "$300" on PINK, "$600" on RED, "$1000" on YELLOW, "$200" on BLUE, "$600" on PINK, BANKRUPT on BLACK, "$500" on RED,
    "$200" on AMBER, "$550" on PURPLE, "$400" on ORANGE, "$200" on PINK, "$900" on YELLOW, "$250" on BLUE, Wedge("$3500", ROSE, isGlittering = true), "$900" on AMBER,
)
private val FOURTH = listOf(
    BANKRUPT on BLACK, "$700" on PURPLE, "$500" on BLUE, "$800" on RED, "$300" on PINK, Wedge("$5000", SILVER, isGlittering = true), "$500" on BLUE, "$250" on RED,
    "$350" on PURPLE, LOSE_A_TURN on YELLOW, "$200" on BLUE, "$600" on PINK, BANKRUPT on BLACK, "$500" on RED, "$200" on AMBER, "$550" on PURPLE,
    "$400" on ORANGE, "$200" on PINK, "$900" on YELLOW, "$250" on BLUE, "$300" on RED, "$900" on AMBER, "$350" on PINK, "$1500" on YELLOW,
)

/** For each round, the last of them from there on. */
internal val WHEELS = listOf(FIRST, SECOND, THIRD, FOURTH)

/** Whether the Free Spin lies on it. */
internal val Wedge.isFreeSpin: Boolean get() = token.isNotEmpty()

/** What a letter is worth there, or null where the turn is lost. */
internal val Wedge.sum: Int? get() = words.drop(1).toIntOrNull()

/** What is in the envelopes on the wheel of the bonus round, one to a wedge. */
internal val PRIZES = listOf(10 to 40_000, 6 to 50_000, 4 to 60_000, 3 to 75_000, 1 to 100_000).flatMap { (many, prize) -> List(many) { prize } }

internal val WheelState.wedges: List<Wedge>
    get() = if (isBonus) {
        PRIZES.indices.map { index -> Wedge(if (index == stop && phase >= Phase.OVER) "$$prize" else "?", if (index % 2 == 0) WedgeColor.GOLD else YELLOW) }
    } else {
        WHEELS[minOf(number, WHEELS.lastIndex)].map { if (isFreeSpinWon) it.copy(token = "") else it }
    }

internal fun WheelState.view(seat: Seat): TableView = TableView(
    tiles() + Panel(PanelMake.CAPTION, puzzle.category.uppercase()).at(bare(0, 33, 84, 6), PileId("category")) +
        PileView(WheelOfFortune.wheel, "Wheel", PileLayout.STACK, listOf(PrizeWheel(wedges, stop, turned)), bare(0, 40, 84, 52), kind = PieceKind.WHEEL, rolls = listOf(spins)) +
        // In the sky beside the wheel
        listOfNotNull(Panel(PanelMake.CLOCK).at(bare(69, 40, 14, 14), PileId("clock"), "Clock").takeIf { WheelOfFortune.timer(this) != null }) +
        // Over the wheel, which nobody needs meanwhile
        listOfNotNull(Panel(PanelMake.SCREEN, "${turn.named} is solving…").at(bare(8, 57, 68, 18), WheelOfFortune.solving).takeIf { phase == Phase.SOLVING }),
    notice,
    facts(),
    board = PrintedBoard.STUDIO,
    ask = when (phase) {
        Phase.CALLING -> if (isBonus) "Pick ${picks()}" else "${spun.dollars}${if (isForFreeSpin) " and the Free Spin" else ""}! Call a consonant"
        Phase.BUYING -> "Pick a vowel"
        Phase.LOSING -> "Free Spin?"
        // The keyboard is over what is said to everyone
        Phase.SOLVING -> if (missed.isEmpty()) "Fill in the rest" else "It isn't $missed"
        else -> ""
    },
    hasKeyboard = seat == turn && phase in setOf(Phase.CALLING, Phase.BUYING, Phase.SOLVING),
)

private fun WheelState.tiles(): List<PileView> = ROWS.flatMapIndexed { row, columns ->
    columns.map { column ->
        val at = row * ACROSS + column
        val letter = puzzle.board[at]
        val tile = when {
            letter == ' ' -> Panel(PanelMake.SPARE_TILE)
            at in lit -> Panel(PanelMake.LIT_TILE)
            else -> Panel(PanelMake.LETTER_TILE, if (at in shown) "$letter" else "")
        }

        tile.at(bare(column * 6, row * 8, 6, 8), PileId("tile$at"))
    }
}

private fun WheelState.picks(): String {
    val (consonants, vowels) = toPick

    return listOfNotNull("$consonants consonant${if (consonants == 1) "" else "s"}".takeIf { consonants > 0 }, "a vowel".takeIf { vowels > 0 }).joinToString(" and ")
}

private fun WheelState.facts(): List<Fact> {
    val sums = kept.indices.flatMap { seat -> listOfNotNull(Fact("Round", earned[seat].dollars, setOf(Seat(seat))).takeUnless { isBonus }, Fact("Total", kept[seat].dollars, setOf(Seat(seat)))) }

    return sums + if (isBonus) listOf(Fact("Bonus round")) else listOfNotNull(freeSpin?.let { Fact("Free Spin", seats = setOf(it)) }, Fact("Round", "${number + 1} of ${puzzles.lastIndex}"))
}
