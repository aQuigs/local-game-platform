package com.sqftware.gamenight.games.rummikub

import com.sqftware.gamenight.games.rummikub.Rummikub.JOKER_POINTS
import com.sqftware.gamenight.games.rummikub.Rummikub.TO_OPEN
import com.sqftware.gamenight.games.rummikub.Rummikub.handsOption
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.NumberTile
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.TileColor
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Be the first to get rid of all your tiles, by laying them on the table in sets."),
    Lesson(
        "A set is a group or a run. A group is three or four tiles of one number, each a different color. A run is three or more numbers in a row, all one color. A joker stands for any tile. There are two of each tile and two jokers. With 5 or 6 players, there are three of each and four jokers.",
        title = "Sets",
        shows = sets,
    ),
    Lesson(
        "On your turn, play at least one tile. Pick tiles and tap where they go, or drag them there. If you can't or don't want to play, draw a tile from the pool, and your turn is over.",
        title = "Your turn",
    ),
    Lesson("Your first sets have to be worth $TO_OPEN points or more, all from your own rack. Each tile is worth its number.", title = "Your first sets", shows = opening),
    Lesson(
        "Once you have laid your first sets, everything on the table is yours to use: add to a set, split it, or take tiles from one for another. You can even take a joker, if you use it in the same turn. " +
            "By the time you're done, every set on the table has to be right. If it doesn't work out, start over.",
        title = "Using the table",
        shows = splitting(rules),
    ),
    Lesson(
        "Whoever goes out scores the numbers on everyone else's tiles, and the others lose what they hold. A joker counts $JOKER_POINTS. If the pool is empty and nobody can play, the lowest rack wins. " +
            if (rules[handsOption] == 1) "A game is one hand." else "A game is ${rules[handsOption]} hands. Whoever wins the most of them wins the game, and points break a tie.",
        title = "Points",
    ),
)

private fun run(color: TileColor, numbers: IntRange) = numbers.map { NumberTile(color, it) }

private fun group(number: Int, size: Int) = TileColor.entries.take(size).map { NumberTile(it, number) }

private fun Laid.row() = laid(tiles, PileLayout.JOINED, PieceKind.NUMBER_TILE)

private fun List<NumberTile>.made() = checkNotNull(asSet())

private val sets: Illustration get() {
    val whole = run(TileColor.RED, 8..10)
    val filled = (whole - whole[1] + NumberTile(TileColor.BLACK)).made()
    val stoodFor = whole[filled.tiles.indexOfFirst { it.isJoker }].number

    val made = listOf(group(7, size = 3).made() to "A group of 7s.", run(TileColor.BLUE, 4..7).made() to "A run from 4 to 7.", filled to "A run with a joker as the $stoodFor.")

    return Illustration(made.map { (set, name) -> Scene(set.row(), name) }, made.joinToString(" ") { (_, name) -> name })
}

private val opening: Illustration get() {
    val opened = listOf(run(TileColor.BLUE, 8..10).made(), group(10, size = 3).made())
    val scenes = opened.map { set -> Scene(set.row(), "${set.worth} points ${if (set.worth < TO_OPEN) "aren't" else "are"} enough.", isAllowed = set.worth >= TO_OPEN) }

    return scenes.captioned()
}

/** A run that is split for a second tile of one of its numbers, as the game does it. */
private fun splitting(rules: Rules): Illustration {
    val you = Seat(0)
    val rack = Rummikub.hand(you)
    val (whole, apart) = Rummikub.set(1) to Rummikub.set(2)

    fun RummikubState.making(move: Move) = Rummikub.choices(this, you).single { it.move.covers(move) }.effect(move)

    // Only your own tile is lit, where it lies on your rack and where it goes
    fun PileView.lit() = copy(gaps = emptySet(), glow = if (id == rack) mapOf(0 to Glow.MOVED) else glow.filterKeys { id == apart })

    fun RummikubState.shown() = TableView(Rummikub.view(this, you).piles.filter { it.id in listOf(whole, apart, rack) && it.pieces.isNotEmpty() }.map { it.lit() }.sortedBy { it.id == rack })

    val began = Rummikub.deal(hands = listOf(run(TileColor.BLUE, 5..5)), sets = listOf(run(TileColor.BLUE, 3..7)), opened = setOf(you), rules = rules)
    val split = began.making(Move.Play(whole, listOf(3, 4), apart, word = Rummikub.NEW_SET)).making(Move.Play(rack, listOf(0), apart))

    val scenes = listOf(Scene(began.shown(), "A run is on the table, and you have another 5."), Scene(split.shown(), "Split the run, and your 5 starts a new one."))

    return scenes.captioned(inOrder = true)
}
