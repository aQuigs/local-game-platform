package com.sqftware.gamenight.games.life

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules) = listOf(
    Lesson("Drive from your first job to retirement, and have the most money at the end. Everyone starts with $10,000."),
    Lesson(
        "Start a career at once, with a career and a salary drawn at random. Or go to college first: it costs $40,000 in loans, but you then pick from three of each, and some careers take a degree.",
        title = "Starting out",
    ),
    Lesson("On your turn, spin the wheel, drive that far and do what the space says.", title = "Your turn", shows = spaces),
    Lesson(if (rules[Life.callingOut]) "Spinning a 10 is speeding. The Police Officer collects $5,000 for it, but only by calling it out before the next spin." else "Spinning a 10 is speeding, and costs you $5,000 if there is a Police Officer."),
    Lesson(
        "Before you spin, you can buy insurance, which covers what happens to your car or home, or a stock for $50,000. The stock pays you $10,000 whenever anyone spins its number. " +
            "If you run short, the bank lends you $20,000 at a time. Each loan costs $25,000 to pay off, at the latest when you retire.",
        title = "Insurance, stocks and loans",
    ),
    Lesson(
        "Each LIFE tile is worth $50,000 to $250,000. Nobody knows how much until the end. ${if (rules[Life.takingTiles]) "Once the tiles run out, you take one from another player." else "Once the tiles run out, you get nothing."}",
        title = "LIFE tiles",
    ),
    Lesson(
        "Retire to Countryside Acres for one more tile${if (rules[Life.takingTiles]) ", where nobody can take yours" else ""}. Or go to Millionaire Estates, where the one with the most cash wins four. When everyone has retired, whoever has the most in cash and tiles wins.",
        title = "Retiring",
    ),
)

private val spaces get() = Illustration(
    listOf("PAY DAY", "Night school", "BUY A HOUSE", "Happy honeymoon!", "Ski accident").map { Road.spaces[Road.spot(it)] }.map { Scene(near(it), it.effect.told) },
    "Each Pay Day is green, and you collect your salary when you land on it or pass it. You can skip what a blue space offers. Everyone stops at a red space, and then spins again. " +
        "A space marked LIFE earns you a LIFE tile. On a space with the sign of a career, you pay whoever has that career, or the bank if nobody does.",
)

private val Effect.told get() = when (this) {
    Effect.PayDay -> "Green: collect your salary when you land here or pass."
    is Effect.Optional -> "Blue: you can skip what the space offers."
    is Effect.Stop -> "Red: stop here, and then spin again."
    Effect.GoodLife -> "LIFE: get a LIFE tile."
    is Effect.Pay -> "A career's sign: pay whoever has that career, or the bank if nobody does. This is the ${to?.title}'s."
    else -> error("Nothing is told of $this")
}

/** A close look at [space], with whatever is around it on the road. */
private fun near(space: Space): TableView {
    val spot = PileView(PileId(space.words), "", PileLayout.STACK, emptyList(), bare(space.column, space.row, 1, 1), kind = PieceKind.CAR)

    return TableView(listOf(spot), board = PrintedBoard.ROAD).part(space.column - 9..space.column + 8, space.row - 6..space.row + 6)
}
