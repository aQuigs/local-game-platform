package com.sqftware.gamenight.games.shutthebox

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val tiles = rules[ShutTheBox.tilesOption]
    val rounds = rules[ShutTheBox.roundsOption]
    val isCumulative = rules[ShutTheBox.cumulativeOption]

    return listOf(
        Lesson(
            if (isCumulative) {
                "Everyone has their own $tiles tiles, and the first to shut them all wins. Your score is the total of your tiles still up. You can also play alone, in as few turns as you can."
            } else {
                "Shut as many of the $tiles tiles as you can. The numbers still up at the end of your turn are added up, and the lowest score wins. You can also play alone, for as low a score as you can get."
            },
        ),
        Lesson(
            "Roll both dice, then tap tiles that add up to exactly what you rolled. The pictures show some of the ways to shut an 8. Then roll again. Until you do, you can tap a tile you just shut to put it back up. " +
                "Once every tile above ${ShutTheBox.ONE} is shut, you can roll one die or two.",
            title = "Your turn",
            shows = eight(rules),
        ),
        Lesson(
            "Your turn ends when no tiles add up to what you rolled. Tap Done, and the next player can go. " + when {
                isCumulative -> "On your next turn, pick up where you left off: the tiles you shut stay shut."
                rounds == 1 -> "Shut every tile, and you win on the spot."
                else -> "Shut every tile, and you score nothing for that turn. Play $rounds rounds. The lowest total wins."
            },
            title = "The end of your turn",
        ),
    )
}

private fun eight(rules: Rules): Illustration {
    val rolled = ShutTheBox.start(2, rules, seed = 0).copy(dice = listOf(5, 3), stage = Stage.SHUTTING)
    val scenes = listOf(listOf(8), listOf(1, 7), listOf(1, 2, 5)).map { numbers ->
        val shut = numbers.fold(rolled) { state, number ->
            ShutTheBox.choices(state, state.turn).single { (it.move as? Move.Flip)?.from == ShutTheBox.tile(number) }.run { effect(move) }
        }
        check(shut.left == 0)

        Scene(ShutTheBox.view(shut, shut.turn).part(0 until shut.tiles, 0..0), "You could shut the ${numbers.map { "$it" }.listed()}.")
    }

    return Illustration(scenes, "You roll a 5 and a 3, which make 8. ${scenes.joinToString(" ") { it.caption }}")
}
