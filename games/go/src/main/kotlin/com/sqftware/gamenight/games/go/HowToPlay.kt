package com.sqftware.gamenight.games.go

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.square

/** Of the smallest board, which has the largest stones, whatever is played on. */
private const val SIZE = 9
private val black = Seat(0)
private val white = black.other

internal fun lessons(rules: Rules): List<Lesson> {
    val lines = rules[Go.sizeOption]

    return listOf(
        Lesson("Surround more of the board than the other player."),
        Lesson(
            "Black goes first. Place one stone a turn. The board has $lines lines each way, and stones go on the points where they cross.${if (lines == SIZE) "" else " Tap where yours goes, then tap there again to place it."} " +
                "Once placed, a stone never moves, unless it is captured.",
            title = "Your turn",
        ),
        Lesson(
            "Stones of a color that are next to each other along the lines are a group. When the last empty point next to a group is taken, the group is captured. Tap it to take it off the board.",
            title = "Capturing",
            shows = capture,
        ),
        Lesson("You can't place a stone that would be captured at once, or that puts the whole board back as it was before.", title = "Where you can't place a stone", shows = barred),
        Lesson(
            "Pass when nothing is left to gain. When you both pass, tap any stones that are sure to be captured, and agree. They count as captured. If you don't agree, play on and capture them. " +
                "The next time you both pass, either of you can have every stone left count as alive.",
            title = "Ending the game",
        ),
        Lesson("You score a point for each of your stones on the board, and for each empty point that only yours surround. The small marks show whose each empty point is. White gets $KOMI½ more for going second.", title = "Counting", shows = count),
    )
}

private val capture: Illustration get() {
    val last = square("f6")
    val before = position("e4 f4 d5 g5 d6 e7", "e5 f5 e6")
    val placed = before.placing(last)
    val after = generateSequence(placed) { state -> if (state.captured.isEmpty()) null else Go.choices(state, black).first { it.move is Move.Take }.run { effect(move) } }.last()

    return Illustration(
        listOf(before.scene("Black's turn", goes = setOf(last)), after.scene("White is taken")),
        "A group of three white stones has black stones on every point next to it but one. Black places a stone on that last point, and the white stones are taken off.",
        inOrder = true,
    )
}

private val barred: Illustration get() {
    val middle = square("e5")
    val around = "e4 d5 f5 e6"

    fun placing(state: GoState, says: String): Scene {
        val isAllowed = Go.choices(state, black).any { (it.move as? Move.Play)?.to == middle.pile }

        return state.copy(aimed = middle).scene(says, takes = if (isAllowed) state.placing(middle).captured.flatten().toSet() else emptySet()).copy(isAllowed = isAllowed)
    }

    return Illustration(
        listOf(
            placing(position("", around), "Black's stone would have no empty point next to it."),
            placing(position("d6 f6 e7", around), "Here it captures the ringed stone, which leaves an empty point."),
        ),
        "White stones are on all four sides of a point. Black can't place a stone there. But if that takes the last empty point next to one of the white stones, black can, and captures that stone.",
    )
}

/** A board that is full but for what each side surrounds. */
private val count: Illustration get() {
    val edge = listOf(5, 5, 4, 4, 5, 5, 4, 4, 3)
    val stones = edge.withIndex().flatMap { (row, column) -> listOf(Square(column, row) to black, Square(column + 1, row) to white) }.toMap()
    val over = GoState(SIZE, black, stones, dead = emptySet())
    val (blacks, whites) = listOf(black, white).map { seat -> over.land.values.count { it == seat } }
    val scores = "Black has $blacks points. White has $whites, and $KOMI½ more makes ${whites + KOMI}½."

    return Illustration(listOf(over.scene(scores)), "A black wall and a white wall split the board. Black surrounds the left side, and White the right. $scores")
}

/** Black's stones, and then White's. */
private fun position(vararg stones: String) =
    GoState(SIZE, black, listOf(black, white).zip(stones) { seat, squares -> squares.split(" ").filter { it.isNotEmpty() }.associate { square(it) to seat } }.reduce { one, other -> one + other })

private fun GoState.placing(square: Square) = Go.choices(this, turn).single { (it.move as? Move.Play)?.to == square.pile }.run { effect(move) }

private fun GoState.scene(says: String, goes: Set<Square> = emptySet(), takes: Set<Square> = emptySet()): Scene {
    val whole = Go.view(this, black).part(0 until size, 0 until size)

    // The board is one picture, as large as its farthest crossing says, so the rest of the empty ones would only make it longer to send
    val farthest = PilePlace.Cell(size - 1, size - 1, Shade.CROSSING)
    val seen = whole.piles.filter { it.pieces.isNotEmpty() || it.id in goes.piles || it.place == farthest }

    return Scene(whole.copy(piles = seen), says, goes = goes.piles, takes = takes.piles)
}

private val Set<Square>.piles get() = mapTo(HashSet()) { it.pile }
