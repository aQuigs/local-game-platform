package com.sqftware.gamenight.games.hive

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val added = Hive.expansions.filterValues { rules[it] }.keys
    val over = listOf(Bug.GRASSHOPPER, Bug.BEETLE) + listOf(Bug.LADYBUG).filter { it in added }

    return listOfNotNull(
        Lesson("Surround the other player's queen bee. Once there's a tile on all six sides of it, you win. The tiles can be of either color.", shows = surrounded),
        Lesson("White goes first. On your turn, place a new tile or move one of yours. If you can't do either, your turn is skipped.", title = "Your turn"),
        Lesson(
            "A new tile has to touch a tile of your own color, and none of the other player's. Black's first tile is the only exception, since it goes beside White's. Once placed, a tile stays in play.",
            title = "Placing a tile",
            shows = placing,
        ),
        Lesson(
            (if (rules[Hive.queenFirst]) "" else "You can't place your queen bee on your first turn. ") + "You have to place it by your fourth turn. Until you do, you can't move any tiles.",
            title = "The queen bee",
        ),
        Lesson(
            "Each kind of tile moves in its own way. ${capitalized(over.map { "${it.word}s" }.listed())} go over other tiles. All the others slide around the edge of the hive" + (if (Bug.MOSQUITO in added) ", but for the mosquito." else "."),
            title = "How the tiles move",
            shows = walks,
        ),
        Lesson("A beetle that is on top of another tile can go on over the hive, and down again. The tile under it can't move, and for placing new tiles, the stack counts as the beetle's color.", title = "Beetles on top"),
        Lesson(
            "When a mosquito moves, it does so as any tile that it touches. If it climbs up as a beetle, it stays a beetle until it's down again. If it touches only another mosquito, it can't move." +
                if (Bug.PILLBUG in added) " Beside a pillbug, it can lift other tiles as a pillbug does." else "",
            title = "Mosquito",
            shows = mosquito,
        ).takeIf { Bug.MOSQUITO in added },
        Lesson("A ladybug goes exactly three places: two on top of the hive, and then one down.", title = "Ladybug", shows = ladybug).takeIf { Bug.LADYBUG in added },
        Lesson(
            "A pillbug moves one place, as the queen bee does. Instead of that, it can lift a tile beside it, of either color, and put it down on another side of itself. " +
                "It can't lift a tile that is in a stack, or that was moved in the turn before. A tile that a pillbug has moved can't do anything in the next turn.",
            title = "Pillbug",
            shows = pillbug,
        ).takeIf { Bug.PILLBUG in added },
        Lesson("All the tiles have to stay connected at all times, even while one is on its way. You can't move a tile that holds two parts of the hive together.", title = "One hive", shows = split),
        Lesson("A tile that slides has to fit through. It can't get into or out of a place where the gap between two tiles is too narrow. A beetle can't pass between two stacks that are higher than it is, either.", title = "Tight gaps", shows = gap),
        Lesson("The game is a draw if both queen bees are surrounded by the same move, or if the same position comes up three times. You can also offer a draw, or resign.", title = "Draws"),
    )
}

private val white = Seat(0)
private val black = Seat(1)

/** Three black tiles in a row, for a white one at their left to go around, over or onto. */
private val row = listOf(Bug.GRASSHOPPER, Bug.ANT, Bug.SPIDER).withIndex().associate { (right, bug) -> Hex(right, 0) to listOf(Tile(bug, black)) }

private val surrounded: Illustration get() {
    val around = Hex(0, 0).beside.zip(listOf(Tile(Bug.ANT, white), Tile(Bug.SPIDER, black), Tile(Bug.BEETLE, white), Tile(Bug.GRASSHOPPER, white), Tile(Bug.ANT, black), Tile(Bug.QUEEN, white)))
    val swarm = Swarm(around.associate { (hex, tile) -> hex to listOf(tile) } + (Hex(0, 0) to listOf(Tile(Bug.QUEEN, black))))
    check(swarm.around(black) == Hive.SIDES)

    return Illustration(listOf(swarm.scene("White wins")), "The black queen bee has a tile on each of its six sides, four white and two black.")
}

private val placing: Illustration get() {
    val swarm = Swarm(mapOf(Hex(0, 0) to listOf(Tile(Bug.QUEEN, white)), Hex(-1, 0) to listOf(Tile(Bug.ANT, white)), Hex(1, 0) to listOf(Tile(Bug.SPIDER, black))))

    return Illustration(listOf(swarm.scene("White's new tile", swarm.spots(white))), "A black tile is at the right end of a row, after two white ones. White's next tile can go anywhere around the white ones but beside the black one.")
}

private val walks get() = Illustration(
    listOf(Bug.QUEEN, Bug.BEETLE, Bug.GRASSHOPPER, Bug.SPIDER, Bug.ANT).zip(listOf("one place", "one place, or up", "straight over", "three places", "any distance")) { bug, how -> walk(bug, "${capitalized(bug.word)}: $how") },
    "A queen bee goes one place around the hive. A beetle also goes one place, or up onto a tile beside it. A grasshopper jumps in a straight line over all the tiles in its way, to the first empty place. A spider goes exactly three places around the hive. An ant goes as far around it as you like.",
)

private val mosquito get() = Illustration(listOf(walk(Bug.MOSQUITO, "As a grasshopper")), "A mosquito that touches a grasshopper jumps over the row of tiles as a grasshopper would.")

private val ladybug get() = Illustration(listOf(walk(Bug.LADYBUG, "Two on top, one down")), "A ladybug goes along the top of two tiles, and down on any side of the second one.")

private val pillbug: Illustration get() {
    val lifted = Hex(-1, 0)
    val swarm = Swarm(mapOf(lifted to listOf(Tile(Bug.QUEEN, black)), Hex(0, 0) to listOf(Tile(Bug.PILLBUG, white)), Hex(1, 0) to listOf(Tile(Bug.ANT, white))))

    return Illustration(listOf(swarm.scene("Moving a queen bee", swarm.moves(white, rests = null).getValue(lifted))), "A white pillbug can lift the black queen bee beside it to any empty place on its other sides.")
}

private val split: Illustration get() {
    val middle = Hex(1, 0)
    val swarm = Swarm(row + (middle to listOf(Tile(Bug.ANT, white))))

    return Illustration(listOf(swarm.stuck(middle, "Would split the hive")), "A white ant is between two black tiles that touch nothing else, so it can't move.")
}

private val gap: Illustration get() {
    val inside = Hex(0, 0)
    val around = listOf(Bug.SPIDER, Bug.ANT, Bug.GRASSHOPPER, Bug.BEETLE, Bug.QUEEN)
    val swarm = Swarm(inside.beside.drop(1).zip(around) { hex, bug -> hex to listOf(Tile(bug, black)) }.toMap() + (inside to listOf(Tile(Bug.ANT, white))))

    return Illustration(listOf(swarm.stuck(inside, "Can't slide out")), "A white ant has black tiles on five of its sides. The way out on the sixth side is too narrow for it.")
}

private fun walk(bug: Bug, caption: String): Scene {
    val from = Hex(-1, 0)
    val swarm = Swarm(row).with(Tile(bug, white), from)

    return swarm.scene(caption, swarm.moves(white, rests = null).getValue(from))
}

private fun Swarm.stuck(at: Hex, caption: String): Scene {
    check(at !in moves(white, rests = null))

    return scene(caption).copy(isAllowed = false)
}

/** These tiles and the places where one [goes] alone, as white sees them. */
private fun Swarm.scene(caption: String, goes: Set<Hex> = emptySet()): Scene {
    val ways = goes.mapTo(mutableSetOf()) { it.pile }
    val table = HiveState(white, Rules.DEFAULT, this, turns = 2 * Hive.QUEEN_BY, said = null).view(white).part(stacks.keys.map { it.pile }.toSet() + ways)

    return Scene(table, caption, goes = ways)
}
