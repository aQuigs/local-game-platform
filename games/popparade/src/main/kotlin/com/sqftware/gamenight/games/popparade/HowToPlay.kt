package com.sqftware.gamenight.games.popparade

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PopDie
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules) = listOfNotNull(
    Lesson("Be the first to get all ${if (rules[PopParade.pegs] == 4) "four" else "three"} of your pegs from Home, once around the road and into your Finish."),
    Lesson(
        "Press the bubble on your turn to pop the die, then move one of your pegs that many holes clockwise. If you can move, you have to. If you can't, your turn is over. " +
            "On your turn, only a 6 gets a peg out of Home, onto your Start. Whatever you do with a 6, you pop again. " +
            "Land on someone else's peg and it goes back Home. You can jump over pegs, but you can't land on one of your own.",
        title = "Your turn",
        shows = Illustration(
            going(rules, 6, from = HOME, "Pop a 6", "Start a peg", other = 23) + going(rules, 2, from = START, "Pop a 2", "Red goes Home", other = 23),
            "With a 6, a blue peg goes from Home to its Start. With a 2, it goes from there to a hole with a red peg in it, and the red peg goes back Home.",
            inOrder = true,
        ),
    ),
    Lesson("A 1 moves nothing of yours. Instead, everyone else gets a peg from Home onto their Start, unless they have one there. If nobody can, you move 1 as usual.").takeIf { rules[PopParade.onesStartOthers] },
    Lesson(
        "Once around, a peg turns down the lane of your color into your Finish, where nobody else can go. " +
            if (rules[PopParade.isExact]) "You need the exact number to get to an open hole there, and can move farther in later." else "Any number that gets it there will do, and it goes as far in as it can.",
        title = "Your Finish",
        shows = Illustration(
            going(rules, 3, from = LAST - 1, "Pop a 3", "Into Finish"),
            "A blue peg that is nearly around to its Start again turns into the lane with the numbers from 1 to 4.",
            inOrder = true,
        ),
    ),
)

/** A peg of yours goes as many holes as the [die] says [from] a spot near your Home, where the next player may have one, at an [other] spot by their own count. */
private fun going(rules: Rules, die: Int, from: Int, before: String, after: String, other: Int = HOME): List<Scene> {
    val you = Seat(0)
    val spots = listOf(from, other, HOME, HOME).map { first -> List(rules[PopParade.pegs]) { if (it == 0) first else HOME } }
    val popped = PopParadeState(seed = 0, rules, you, spots, PopDie(die, x = 0, y = 0, turn = 0), stage = PopParadeState.Stage.MOVE, said = Notice(""))
    val step = with(PopParade) { popped.steps().first { it.index == 0 } }
    val there = with(PopParade) { popped.hole(you, step.to) }

    fun seen(state: PopParadeState) = PopParade.view(state, you).part(0..95, 100..201)

    return listOf(Scene(seen(popped), before, goes = setOf(there)), Scene(seen(PopParade.choices(popped, you).first().run { effect(move) }), after))
}
