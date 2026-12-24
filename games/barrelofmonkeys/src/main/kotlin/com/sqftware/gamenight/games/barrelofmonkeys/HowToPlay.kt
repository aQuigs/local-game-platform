package com.sqftware.gamenight.games.barrelofmonkeys

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Monkeys.Companion.ALL
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.hooking
import com.sqftware.gamenight.table.later
import com.sqftware.gamenight.table.reached
import com.sqftware.gamenight.table.ticked

internal val howToPlay = listOf(
    Lesson("Make the longest chain of monkeys you can, hooked arm in arm."),
    Lesson(
        "On your turn, touch a monkey to pick it up by the nearer arm, and lift it clear of the rest. Its free hand is a hook. Lower that hook past another monkey's arm, until a gold ring shows around the arm, and lift. " +
            "Then lift the longer chain clear of the monkeys around it before you hook the next.",
        title = "Hooking a monkey",
        shows = hooked,
    ),
    Lesson(
        "Keep your finger down: letting go drops the chain, and scores nothing. In a browser, hold the mouse button down. Carry the chain with care, since a jerk or a hard swing makes a monkey slide off its hook.",
        title = "Carrying the chain",
    ),
    Lesson(
        "When a monkey drops, your turn is over, and you score a point for each monkey still on your chain once it has stopped swinging. The monkeys lie where they fall. " +
            "Once someone has $ALL points, everyone still to play in that round gets their turn. Then the most points win.",
        title = "Scoring",
    ),
    Lesson(
        "Alone, hook all $ALL against the clock: 1 minute or less is exceptional, 2 excellent, 3 very good, 4 good and 5 fair. A drop puts your chain down, and the clock runs on.",
        title = "Playing alone",
    ),
)

/** A chain in a careful hand, with its hook under the arm that lifting it hooks next. */
private val hooked get() = Illustration(
    later {
        // Few enough, and far enough apart, to tell one from another
        val table = Monkeys(listOf(100 to 60, 45 to 62, 45 to 25, 125 to 25, 160 to 55).map { (x, y) -> Monkeys.Monkey(x * 1000, y * 1000) })
        val held = generateSequence(table.ticked(table.monkeys[0].hooks[0], isNew = true)) { it.ticked(it.hooking()) }.first { it.hanging == 2 && it.reached != null }

        listOf(Scene(TableView(BarrelOfMonkeys.view(BarrelState(listOf(0, 0), seed = 0, held, pour = null), Seat(0)).piles)))
    },
    "A finger holds the top monkey by one arm, and another hangs from it. The hook of that one is just under the arm of a third, which lies on the table with two more, and a gold ring around the arm shows that lifting the chain hooks it.",
)
