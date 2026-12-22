package com.sqftware.gamenight.games.dontbreaktheice

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.later

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Don't be the one who drops the polar bear. He skates on the big block in the middle of the ice, and every small block that is knocked out leaves less to hold the big one up."),
    Lesson(
        "On your turn, tap a small block to pick it, then swing the mallet: swipe toward it, and lift your finger on it without stopping. The mallet comes down right where your finger lifts. " +
            "The faster you swipe, the harder it hits. A gentle swipe is a light tap that sinks the block a little. A fast one can knock the block straight through, but is harder to land on the middle of it. " +
            "If you miss the middle, the mallet tilts the block. If you miss the block, it hits whatever is there: another block, the bear's or the frame.",
        title = "Swinging the mallet",
        shows = strikes,
    ),
    Lesson(
        "Rings mark the block you picked. Keep at it or tap another, until a block falls through, whichever it is. Then the next player takes a turn. " +
            if (rules[DontBreakTheIce.oneRoundOption]) "The game ends when the bear falls: whoever dropped him loses, and everyone else wins."
            else "Whoever makes the bear fall is out, and the ice goes back in for the players left. The last one left wins.",
        title = "Your turn",
    ),
)

/** As fast as a finger goes for a light tap, and for a whack. */
private const val GENTLE = 5_000
private const val FAST = 10_000

/** In the second row from the front. */
private const val BLOCK = ACROSS + 1

private val strikes = Illustration(
    later {
        // As it is put in, without the time it takes to settle
        val whole = DontBreakTheIce.start(2, Rules.DEFAULT, seed = 1).copy(stage = Stage.AIMING)

        listOf(whole.struck(GENTLE).shown("A light tap"), whole.struck(FAST).shown("A hard hit"))
    },
    "A polar bear stands on the big block in the middle of a frame of ice, with small blocks all around it. After a light tap, one small block has sunk a little. After a hard hit, that block has fallen through and lies on the table under the frame.",
)

/** Once the mallet has come down on the block, and all lies still again. */
private fun IceState.struck(fast: Int): IceState {
    val made = ice.pose(BLOCK).let { Move.Strike(DontBreakTheIce.tray, BLOCK + 1, it.x, it.y, fast) }
    val swung = DontBreakTheIce.choices(this, turn).first { it.move.covers(made) }.effect(made)

    return generateSequence(swung) { state -> DontBreakTheIce.onward(state).takeIf { state.isStruck } }.last()
}

private fun IceState.shown(caption: String) = Scene(TableView(DontBreakTheIce.view(this, turn).piles), caption)
