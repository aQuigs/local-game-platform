package com.sqftware.gamenight.games.nocca

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.part

/** How high so many levels are, in words. */
private val HIGH = listOf("none", "one", "two", "three", "four", "five")

private val white = Seat(0)
private val middle = Square(2, 3)

internal fun lessons(rules: Rules): List<Lesson> {
    val highest = rules[NoccaNocca.highestOption]
    val special = listOfNotNull(
        rules[NoccaNocca.tallOption].takeIf { it > 0 }?.let { "${if (it == 1) "One of your blocks is" else "$it of your blocks are"} tall, which counts as two high." },
        numbered(rules[NoccaNocca.higherOption], highest + 1),
        numbered(rules[NoccaNocca.lowerOption], highest - 1),
        rules[NoccaNocca.wallsOption].takeIf { it > 0 }?.let { "$it squares start with a wall of gray blocks, the same for both of you. Nobody can move those, but you can climb onto them like any others." },
    )

    return listOfNotNull(
        Lesson("Get one of your blocks into the goal past the far side of the board."),
        when (rules[NoccaNocca.setupOption]) {
            NoccaNocca.RANDOM -> "Your five blocks start at random in the two rows nearest you, and the other player's are set up the same way."
            NoccaNocca.OWN -> "First take turns placing your five blocks, each on an empty square in the two rows nearest you."
            else -> null
        }?.let { Lesson(it) },
        Lesson("Move one block a turn, to any square next to it, even backward or diagonally. Tap it and then where it goes, or drag it there.", title = "Your turn", shows = steps(highest)),
        Lesson("You can climb onto any block, yours or the other player's, up to ${HIGH[highest]} high. A block with another on top of it can't move.", title = "Climbing", shows = climbing(highest)),
        special.ifEmpty { null }?.let { Lesson(it.joinToString(" "), title = "Special blocks") },
        Lesson("You also win if the other player can't move. It's a draw if the same position comes up three times.", title = "Other endings"),
    )
}

private fun numbered(count: Int, limit: Int) =
    "${if (count == 1) "One of your blocks has" else "$count of your blocks have"} a $limit on top, and can ${if (limit == 1) "never climb" else "climb up to ${HIGH[limit]} high"}, whatever the rest can do.".takeIf { count > 0 }

private fun steps(highest: Int): Illustration {
    val alone = Position(mapOf(middle to listOf(Cube(white))), white, highest)

    return Illustration(listOf(Scene(alone.shown, "This block can go to any dot.", goes = alone.reached)), "A block can go to any of the eight squares around it.")
}

private fun climbing(highest: Int): Illustration {
    val from = middle.toward(0, -1)
    val before = Position(mapOf(from to listOf(Cube(white)), middle to listOf(Cube(white.other))), white, highest)
    val after = before.after(before.steps.single { it.to == middle })
    check(after.steps.isEmpty())

    // Which are whose is not for words to say, since what color they are is up to the look of the table
    return Illustration(
        listOf(Scene(before.shown, "Your turn"), Scene(after.shown, "Stuck below")),
        "Your block is next to one of the other player's. You climb onto it, and now the block below can't move.",
        inOrder = true,
    )
}

private val Position.reached get() = steps.mapTo(HashSet()) { it.to.pile }

/** The squares around the middle, as white sees them. */
private val Position.shown: TableView get() {
    val place = board.cell(middle, isTurned = false)

    return NoccaNocca.view(NoccaState(white, this), white).part(place.column - 1..place.column + 1, place.row - 1..place.row + 1)
}
