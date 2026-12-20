package com.sqftware.gamenight.games.candyland

import com.sqftware.gamenight.games.candyland.CandyLand.drew
import com.sqftware.gamenight.games.candyland.CandyLand.followed
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Be the first to reach Home Sweet Home, past the end of the path."),
    Lesson(
        "On your turn, draw a card. Your pawn goes ahead to the next space of the card's color. If the card has two squares, your pawn goes to the second space of that color instead.",
        title = "Color cards",
        shows = Illustration(
            listOf(drawn(Print.BLUE_SINGLE, from = 20, "One blue square: go to the next blue space."), drawn(Print.BLUE_DOUBLE, from = 20, "Two blue squares: go to the second blue space.")),
            "A card with one blue square takes a pawn to the next blue space. A card with two blue squares takes it to the second blue space ahead.",
        ),
    ),
    Lesson(
        "A card with candy on it takes you straight to the space with that candy" + if (rules[CandyLand.back]) ", even if that space is behind you." else ". If that space is behind you, you draw again instead.",
        title = "Candy cards",
        shows = Illustration(listOf(drawn(Print.GUMDROP, from = 38, "The gumdrop card takes you to the gumdrop space.")), "The card with the gumdrop takes a pawn to the space with the gumdrop on it."),
    ),
    Lesson(
        "If your move ends at the start of the Rainbow Trail or the Mountain Pass, you take that shortcut to its other end. If your move ends on a space with a black dot, you're stuck there: " +
            "draw one card each turn until a card has the color of your space, and that card takes you on.",
        title = "Shortcuts and sticky spaces",
    ),
    Lesson("Any number of pawns can share a space. When there's no space of your color left ahead, you're home."),
)

private const val MARGIN = 10

/** A pawn on a space with the card its player draws, and a mark where that takes it, as near as shows both. */
private fun drawn(print: Print, from: Int, caption: String): Scene {
    val before = CandyLand.deal(listOf(PrintedCard(print)), listOf(from, 0), Seat(0))
    val to = before.drew().followed().run { spaces.first() + left }
    val goal = PileView(PileId("goal"), "", PileLayout.STACK, emptyList(), SPACES[to - 1].foot.let { (across, down) -> bare(across.toInt() - 4, down.toInt() - 6, 8, 8) })
    val card = PileView(PileId("card"), "Card", PileLayout.STACK, listOf(PrintedCard(print)))

    val way = SPACES.subList(from - 1, to).map { it.foot }
    val columns = (way.minOf { it.first } - MARGIN).toInt()..(way.maxOf { it.first } + MARGIN).toInt()
    val rows = (way.minOf { it.second } - MARGIN * 2).toInt()..(way.maxOf { it.second } + MARGIN / 2).toInt()
    val path = CandyLand.view(before, Seat(0)).run { copy(piles = piles + goal) }.part(columns, rows)

    return Scene(path.copy(piles = path.piles + card), caption, goes = setOf(goal.id))
}
