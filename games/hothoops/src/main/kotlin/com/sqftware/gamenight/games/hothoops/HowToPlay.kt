package com.sqftware.gamenight.games.hothoops

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.later

internal val howToPlay get() = listOf(
    Lesson("Get rid of all your balls, by shooting them to the other side of the court. Both of you shoot at once, as fast as you like."),
    Lesson(
        "Each of you has a lever at your end of the court, and a ball is put on it for you whenever the lever is empty and a ball is in your tray. " +
            "Put your finger on the lever, pull it down and let go: the farther you pull, the harder it flings the ball. Drag aside as you pull to aim it left or right.",
        title = "Shooting",
    ),
    Lesson(
        "A basket drops through the net and rolls out on the other side of the court, down into the other player's tray. A miss rolls back down to you, and a ball that lands on the other side counts as gone too. " +
            "Pull too hard and the ball may fly off the toy, and come back to your tray.",
        title = "A basket",
        shows = basket,
    ),
    Lesson(
        "Once a side has no balls left, the levers lock until every ball has come to rest. If that side is still empty, it wins. If a ball came back to it, play goes on.",
        title = "Winning",
    ),
    Lesson("Alone, you have all $BALLS balls: get them all to the other side as fast as you can."),
)

/** In thousandths of all the way down, about what scores most. */
private const val PULLED = 775

private val basket = Illustration(
    later {
        // No two shots fly the same
        val scored = generateSequence(1L) { it + 1 }.map(::shot).first { HotHoops.timeUp(it.last()).balls[0].lying is Lying.Chute }
        val falling = scored.last()
        val rising = scored.first { it.balls[0].at.z > falling.balls[0].at.z }

        fun HoopsState.shown(caption: String) = Scene(TableView(HotHoops.view(this, Seat(0)).piles), caption)

        listOf(rising.shown("Pull, let go"), falling.shown("Basket!"))
    },
    "Two hoops stand back to back in the middle of a small basketball court, one over each side, with a lever in front. A ball that the lever flung flies up toward the nearer hoop, and then drops into it.",
    inOrder = true,
)

/** For as long as the ball is in the air. */
private fun shot(seed: Long): List<HoopsState> {
    val ready = generateSequence(HotHoops.start(1, Rules.DEFAULT, seed), HotHoops::onward).last()
    val flung = HotHoops.choices(ready, Seat(0)).single().effect(HotHoops.pull.copy(far = PULLED))

    return generateSequence(flung, HotHoops::timeUp).takeWhile { it.balls[0].isAloft }.toList()
}
