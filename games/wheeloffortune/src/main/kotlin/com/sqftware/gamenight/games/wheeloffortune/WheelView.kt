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
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named

internal const val BANKRUPT = "BANKRUPT"
internal const val LOSE_A_TURN = "LOSE A TURN"

/** What the first wedge is worth in each puzzle, the last of these from there on. */
private val TOP = listOf(2_500, 3_500, 3_500, 5_000)

/** The wedges after that one, as on the show's own wheel. */
private val WEDGES = listOf(
    "$500" to WedgeColor.GREEN, "$600" to WedgeColor.YELLOW, "$700" to WedgeColor.RED, "$600" to WedgeColor.BLUE, "$650" to WedgeColor.ORANGE, "$500" to WedgeColor.PURPLE,
    "$700" to WedgeColor.YELLOW, "$500" to WedgeColor.PINK, "$600" to WedgeColor.RED, "$550" to WedgeColor.BLUE, "$500" to WedgeColor.GREEN, "$600" to WedgeColor.PINK,
    BANKRUPT to WedgeColor.BLACK, "$650" to WedgeColor.PURPLE, "$850" to WedgeColor.ORANGE, "$700" to WedgeColor.BLUE, LOSE_A_TURN to WedgeColor.WHITE, "$800" to WedgeColor.RED,
    "$500" to WedgeColor.PURPLE, "$650" to WedgeColor.PINK, "$500" to WedgeColor.GREEN, "$900" to WedgeColor.ORANGE, BANKRUPT to WedgeColor.BLACK,
).map { (words, color) -> Wedge(words, color) }

/** What is in the envelopes on the wheel of the bonus round, one to a wedge. */
internal val PRIZES = listOf(10 to 40_000, 6 to 50_000, 4 to 60_000, 3 to 75_000, 1 to 100_000).flatMap { (many, prize) -> List(many) { prize } }

internal val WheelState.wedges: List<Wedge>
    get() = if (isBonus) {
        PRIZES.indices.map { index -> Wedge(if (index == stop && phase >= Phase.OVER) "$$prize" else "?", if (index % 2 == 0) WedgeColor.GOLD else WedgeColor.YELLOW) }
    } else {
        listOf(Wedge("$${TOP[minOf(number, TOP.lastIndex)]}", WedgeColor.SILVER)) + WEDGES
    }

/** What the wedge that the wheel is at is worth. */
internal val WheelState.spun: Int get() = wedges[stop].words.drop(1).toInt()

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
        Phase.CALLING -> if (isBonus) "Pick ${picks()}" else "${spun.dollars}! Call a consonant"
        Phase.BUYING -> "Pick a vowel"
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

    return sums + if (isBonus) Fact("Bonus round") else Fact("Round", "${number + 1} of ${puzzles.lastIndex}")
}
