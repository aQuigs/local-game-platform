package com.sqftware.gamenight.games.sorry

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules) = listOf(
    Lesson("Be the first to get all ${if (rules[Sorry.pawns] == 4) "four" else "three"} of your pawns from Start to Home."),
    Lesson(
        "Draw a card on your turn and do what it says. If you can move, you have to, even if it hurts you. If you can't, your turn is over. " +
            "Pawns go clockwise. Land on someone else's pawn and it goes back to its Start. You can jump over pawns, but you can't land on one of your own.",
        title = "Your turn",
    ),
    Lesson(
        "Only a 1 or a 2 gets a pawn out of Start, onto the circle outside it. After a 2, draw again. A 7 can be split between two pawns. " +
            "An 11 can trade places with an opponent's pawn instead, and you can pass if you can't go 11 forward. " +
            "With a Sorry! card, a pawn from your Start takes the place of any opponent's pawn on the track, and that one goes back to its Start. Every other card takes a pawn forward by its number.",
        title = "The cards",
        shows = Illustration(
            Print.sheets.getValue(Deck.PACE).associateWith { it.lets }.filter { (print, lets) -> lets != print.word }.map { (print, lets) -> Scene(laid(listOf(PrintedCard(print)), deck = Deck.PACE), lets) },
            "A 1 or a 2 starts a pawn or takes one forward that many. A 4 takes one back 4. A 7 can be split. A 10 can take one back 1 instead. An 11 can trade places. A Sorry! card takes the place of an opponent's pawn.",
        ),
    ),
    Lesson(
        "Land on the triangle of a slide that isn't your color and you slide to its end. Every pawn in the way goes back to Start, even yours.",
        title = "Slides",
        shows = slide,
    ),
    Lesson(
        "Nobody else can enter your safety zone. You need the exact number to get Home. Once a pawn has backed up at least two spaces past its circle, it can go straight into its safety zone.",
        title = "Getting Home",
    ),
)

/** You have drawn this card, with your pawns and those of an opponent across from you on these spots. */
private fun drawing(print: Print, yours: List<Int>, theirs: List<Int>) = Sorry.deal(listOf(PrintedCard(print)), listOf(yours, theirs), Seat(0)).run { Sorry.choices(this, turn).single().run { effect(move) } }

/** What a card can do with one pawn at your Start and others on their way. */
private val Print.lets: String get() {
    val steps = with(Sorry) { drawing(this@lets, yours = listOf(START, 20, 30), theirs = listOf(10)).steps() }
    val numbers = steps.map { it.by }.filter { it != 0 }.distinct()
    val ways = listOfNotNull(
        "start".takeIf { steps.any { it.by == 0 && it.to == 0 } },
        numbers.maxOrNull()?.takeIf { it > 0 }?.toString(),
        numbers.minOrNull()?.takeIf { it < 0 }?.let { "back ${-it}" },
        "split".takeIf { numbers.size > 2 },
        "trade".takeIf { steps.any { it.swaps } },
    )

    return capitalized(ways.joinToString(" or ").ifEmpty { "take a place" })
}

private val slide: Illustration get() {
    // Three spaces before the triangle at the far left, with a red pawn where that slide ends
    val drawn = drawing(Print.PACE_3, yours = listOf(24, START, START, START), theirs = listOf(0, START, START, START))
    val landed = Sorry.choices(drawn, drawn.turn).single().run { effect(move) }

    return Illustration(
        listOf(landed to "Land here", checkNotNull(Sorry.onward(landed)) to "Slide").map { (state, caption) -> Scene(Sorry.view(state, Seat(0)).part(0..33, 0..18), caption) },
        "A yellow pawn lands on the triangle of a red slide, and slides to its end. A red pawn stood there, so it goes back to its Start.",
        inOrder = true,
    )
}
