package com.sqftware.gamenight.games.jenga

import com.sqftware.gamenight.table.BlockTower
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stacking
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.later
import kotlin.random.Random

internal val howToPlay = listOf(
    Lesson("Take a block out of the tower and stack it on top, without making any other fall."),
    Lesson(
        "On your turn, tap blocks to feel them. A loose one slides a little and scrapes, and a tight one just knocks: everything above it rests on it. Once you find a loose one, drag it out along its length, or out sideways if it is at the side of its level. " +
            "Take your time, and watch the tower. If it leans, let go and try another block. You may put a finger on as many as you like, but only take one.",
        title = "Taking a block",
        shows = drawnOut,
    ),
    Lesson(
        "Blocks come from anywhere below the highest complete level. A complete level has three blocks, so with one or two blocks on top, the level under them is off limits too.",
        title = "Which blocks",
    ),
    Lesson(
        "Drag the block over the top of the tower, and let go to set it down. Each level lies across the one under it, and has to be complete before another is started. Your turn ends once the tower stands still.",
        title = "Stacking it",
        shows = stacked,
    ),
    Lesson("Drag beside the tower to look at it from another side, or higher up or lower down. You can do that at any time, on your own screen alone.", title = "Looking around"),
    Lesson(
        "The game ends when any block falls but the one you are taking. The last player who stacked a block wins, and whoever made it fall is last. Everyone else shares second place. " +
            "If that happens before anyone has stacked a block, everyone but whoever made it fall wins.",
        title = "The end",
    ),
    Lesson("Alone, build the tallest tower you can.", title = "Playing alone"),
)

/** A tower that has been played for a while, by a hand that disturbs nothing. */
private fun played(turns: Int): BlockTower {
    val random = Random(3)

    return generateSequence(Stacking.built(random)) { tower -> tower.topped(tower.spare.random(random)).next() }.elementAt(turns)
}

private fun BlockTower.shown(caption: String = "") = Scene(TableView(Jenga.view(JengaState(2, this, first = 0), Seat(0)).piles), caption)

private val drawnOut get() = Illustration(
    later { played(4).let { tower -> listOf(tower.drawn(tower.spare.filter { it % 3 == 1 }.last(), HALF).shown()) } },
    "A tower of wooden blocks, three to a level. One block near the top is drawn halfway out of the tower by its end.",
)

private val stacked get() = Illustration(
    later { played(4).let { tower -> listOf(tower.topped(tower.spare.first(), up = 16.0).shown("Over the top"), tower.topped(tower.spare.first()).next().shown("Stacked")) } },
    "First a block is held over the top of the tower, with its shadow where it will lie. Then it lies there, across the level under it.",
)

/** Half as long as a block, in millimeters. */
private const val HALF = 38.0
