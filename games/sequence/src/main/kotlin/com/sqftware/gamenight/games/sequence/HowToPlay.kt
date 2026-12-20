package com.sqftware.gamenight.games.sequence

import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.sequence.Sequence.isOneEyed
import com.sqftware.gamenight.games.sequence.Sequence.placesFor
import com.sqftware.gamenight.games.sequence.Sequence.spaces
import com.sqftware.gamenight.games.sequence.Sequence.threeSides
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.laid

/** How many cells of a picture a space of the board takes up each way, and a chip in the middle of it. */
private const val SPACE = 5
private const val CHIP = 3

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Make sequences: five chips of your color in a row. With two sides, the first to make two wins. With three, one is enough. If the board fills up, whoever has the most sequences wins."),
    Lesson(
        "A sequence can go across, up and down, or diagonally. The four corners count as everyone's color. Your second sequence may share one space with your first.",
        title = "Sequences",
        shows = five,
    ),
    Lesson(
        "With four or more players you are in teams, and your teammates are those with your color. " +
            if (rules[threeSides]) "Six, nine or twelve players make three teams." else "Nine players make three teams, and any other number two.",
    ),
    Lesson("On your turn, play a card and put a chip on one of the two spaces that show it. Then you get a new card.", title = "Your turn", shows = twoSpaces),
    Lesson("Jacks aren't on the board. What one does depends on its suit.", title = "Jacks", shows = jacks),
    Lesson("If both spaces for a card are covered, it's dead. Once a turn you can put one on the discard pile, get another card and then play."),
)

private val five: Illustration get() {
    val you = Seat(0)
    val row = (1..5).map { Square(it, 8) }

    val four = Sequence.deal(hands = listOf(listOf(spaces.getValue(row.last())), emptyList()), deck = emptyList()).copy(chips = row.dropLast(1).associateWith { Side.BLUE })
    val made = Sequence.choices(four, you).single { (it.move as Move.Play).to == row.last().pile }.run { effect(move) }
    val squares = made.fives.single().squares.sortedBy { it.column }

    return Illustration(listOf(Scene(TableView(made.cutOut(squares)), "A sequence")), "A blue chip on each of ${squares.size} spaces in a row is a sequence.")
}

private val twoSpaces: Illustration get() {
    val held = card("9H")
    val start = Sequence.deal(hands = listOf(listOf(held), emptyList()), deck = emptyList())
    val open = start.placesFor(held).zip(listOf("One space", "The other")) { square, name -> Scene(TableView(start.cutOut(listOf(square, square.toward(1, 0)))), name, goes = setOf(square.pile)) }

    return Illustration(listOf(Scene(TableView(listOf(space(PileId("held"), held, column = 0))), "Your card")) + open, "With a $held, you can put a chip on either $held on the board.")
}

private val jacks: Illustration get() {
    val (takers, wild) = cards("JC JD JH JS").partition { it.isOneEyed }
    val does = listOf(wild to "These are wild: put a chip on any open space.", takers to "These take an opponent's chip off, unless it's part of a sequence.")

    return Illustration(does.map { (cards, what) -> Scene(laid(cards), what) }, does.joinToString(" ") { (cards, what) -> "${cards.joinToString(" and ")}: $what" })
}

/** These [squares] of the board side by side, with the chips on them. */
private fun SequenceState.cutOut(squares: List<Square>): List<PileView> = squares.flatMapIndexed { index, square ->
    val column = index * SPACE
    val chip = chips[square]?.let { PileView(PileId("${square.name}'s chip"), "Chip", PileLayout.STACK, listOf(Orb(it.dye)), bare(column + 1, 1, CHIP, CHIP), kind = PieceKind.CHIP) }

    listOfNotNull(space(square.pile, spaces.getValue(square), column), chip)
}

private fun space(id: PileId, card: Card, column: Int) = PileView(id, "$card", PileLayout.STACK, listOf(card), bare(column, 0, SPACE, SPACE))
