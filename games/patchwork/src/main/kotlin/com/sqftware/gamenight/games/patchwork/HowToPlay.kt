package com.sqftware.gamenight.games.patchwork

import com.sqftware.gamenight.games.patchwork.Patchwork.BARE
import com.sqftware.gamenight.games.patchwork.Patchwork.FIRST_BUTTONS
import com.sqftware.gamenight.games.patchwork.Patchwork.TILE
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Patch
import com.sqftware.gamenight.table.Quilt
import com.sqftware.gamenight.table.Quilting
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.placed

private const val GREEN = 0
private const val YELLOW = 1

internal fun lessons(): List<Lesson> = listOf(
    Lesson("Sew patches onto your quilt, and have the most buttons when time runs out. Squares left bare cost you. On your turn, buy a patch or advance."),
    Lesson(
        "Whoever is farther back on the time board plays, even several times in a row. On the same space, it's whoever got there last.",
        title = "Whose turn it is",
        shows = listOf(scene(times(8, 12, turn = GREEN), "Green plays"), scene(times(12, 8, turn = YELLOW), "Yellow plays")).captioned("The green and yellow time tokens on the time board."),
    ),
    Lesson(
        "You start with $FIRST_BUTTONS buttons. Take one of the next three patches after the wooden pawn. Its tag says how many buttons it costs and how many spaces you move ahead on the time board. The pawn moves to where that patch was.",
        title = "Buying a patch",
        shows = Illustration(listOf(buying()), "A ring of patches with the pawn in it, and the ring once the second of the three after it has been bought: the pawn is where that was, with the next three after it."),
    ),
    Lesson(
        "Turn and flip the patch any way you like. Once it is sewn on, it never moves again.",
        title = "Sewing it on",
        shows = Illustration(listOf(fitting("Fits", x = 3), fitting("Overlaps", x = 2)), "A patch may be sewn on beside another, but not over it."),
    ),
    Lesson(
        "Instead of buying, move to the space just past the other player, or to the end if they are there. You get a button for each space you move.",
        title = "Advancing",
        shows = Illustration(listOf(advancing(from = 11, other = 15, "5 buttons")), "A time token goes from 4 spaces behind the other to the space after it, for 5 buttons."),
    ),
    Lesson(
        "Each time you reach or pass a button on the time board, you get as many buttons as are sewn on your quilt, with those of the patch you just bought.",
        title = "Buttons on your quilt",
        shows = PAID.run { listOf(scene(alone(this), "Pays $sewnOn")).captioned("A quilt with buttons on some of its patches.") },
    ),
    Lesson(
        "Whoever first reaches or passes a leather patch on the time board sews it on right away, for free. It covers one square.",
        title = "Leather patches",
        shows = Illustration(listOf(advancing(from = 15, other = 19)), "A time token reaches a leather patch, which is then gone from the time board."),
    ),
    Lesson(
        "Whoever is first to fill a square of 7 by 7 gets the tile for it, worth $TILE points.",
        title = "7 by 7",
        shows = listOf(scene(alone(FILLED), "Worth $TILE")).captioned("A quilt with a full square of 7 by 7 in its corner."),
    ),
    Lesson(
        "The game ends once both players are in the middle of the time board, where time left over is lost. Your buttons are your points, less $BARE for each bare square. A tie goes to whoever got there first.",
        title = "The end",
        shows = FULLEST.run { listOf(scene(alone(this), "$bare bare: −${BARE * bare}")).captioned("A quilt that is nearly full.") },
    ),
)

private fun Patch.at(x: Int, y: Int, lie: Int = 0) = Laid(ordinal, shape, lie, x, y)

private fun quilt(vararg laid: Laid) = Quilt(0, laid.toList())

private val PAID = quilt(Patch.PLAID.at(0, 0), Patch.VINES.at(3, 0), Patch.MOSS.at(3, 4), Patch.LILACS.at(5, 1))

private val FILLED = quilt(
    Patch.SUNFLOWERS.at(0, 0, 5), Patch.PLAID.at(2, 0, 7), Patch.TILES.at(4, 0, 3), Patch.DIAMONDS.at(6, 0, 1), Patch.SNOWFLAKES.at(0, 1, 3),
    Patch.ARGYLE.at(2, 2, 2), Patch.LILIES.at(3, 4), Patch.PETALS.at(0, 5, 2), Patch.LEAVES.at(0, 6), Patch.HEARTS.at(4, 6),
)

private val FULLEST = quilt(
    Patch.PINSTRIPES.at(0, 0), Patch.SUNFLOWERS.at(3, 0, 5), Patch.PINWHEELS.at(5, 0, 4), Patch.TRELLIS.at(2, 1, 3), Patch.SQUARES.at(6, 1, 1),
    Patch.OGEES.at(0, 2, 1), Patch.SPECKLES.at(0, 4, 3), Patch.MEDALLIONS.at(4, 4, 1), Patch.ROSETTES.at(6, 4, 3), Patch.LILIES.at(2, 5, 1),
    Patch.LEAVES.at(3, 5), Patch.WAVES.at(6, 6, 3), Patch.CIRCLES.at(0, 7, 3), Patch.RINGS.at(3, 7, 3), Patch.HEARTS.at(6, 8),
)

private fun table(quilting: Quilting) = TableView(listOf(Patchwork.pile(quilting)))

private fun scene(quilting: Quilting, caption: String) = Scene(table(quilting), caption)

/** One quilt by itself. */
private fun alone(quilt: Quilt) = Quilting(listOf(quilt))

/** The time board by itself, with each seat's token so far along. */
private fun times(vararg at: Int, turn: Int) = Quilting(at.map { Quilt(FIRST_BUTTONS, at = it) }, turn = turn)

private fun Quilting.after(move: (Move) -> Boolean): Quilting {
    val made = Patchwork.choices(PatchworkState(this), Seat(checkNotNull(turn))).first { move(it.move) }

    return generateSequence(made.effect(made.move.let { if (it is Move.Lay) it.with(it.shapes.first().placed(it.set, it.room).first()) else it })) { Patchwork.onward(it) }.last().table
}

private fun buying(): Scene {
    val ring = listOf(Patch.HEARTS, Patch.RINGS, Patch.PEACHES, Patch.LILACS, Patch.PETALS, Patch.CIRCLES, Patch.MOSS)
    val table = Quilting(times(0, 0, turn = GREEN).quilts, ring, turn = GREEN)
    val bought = table.after { it is Move.Lay && Patch.entries[it.set] == Patch.RINGS }

    // The patches alone
    return Scene(table(table.copy(quilts = emptyList())), next = table(bought.copy(quilts = emptyList())))
}

private fun fitting(caption: String, x: Int): Scene {
    val sewn = Patch.PLAID.at(0, 0)
    val next = Patch.LINEN.at(x, 0)

    return Scene(table(alone(quilt(sewn, next))), caption, isAllowed = next.squares.none { it in sewn.squares })
}

private fun advancing(from: Int, other: Int, caption: String = "") =
    times(from, other, turn = GREEN).let { Scene(table(it), caption, next = table(it.after { move -> move is Move.Say })) }
