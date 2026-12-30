package com.sqftware.gamenight.games.pig

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid

internal fun Pig.lessons(rules: Rules): List<Lesson> {
    val two = rules[twoDiceOption]

    return listOf(
        Lesson("Be the first to ${rules[targetOption]} points."),
        Lesson(
            "Roll ${if (two) "both dice" else "the die"} as many times as you like. Each roll adds what you roll to your points for the turn. " +
                "But if you roll a 1${if (two) " on either die" else ""}, you lose all your points for the turn, and it's the next player's turn. " +
                (if (two) "If you roll two 1s, you lose your whole score too. " else "") +
                "Hold before you roll a 1, and your points for the turn are added to your score.",
            title = "Your turn",
            shows = if (two) turn(listOf(4, 6), listOf(3, 2), listOf(1, 5)) else turn(listOf(4), listOf(6), listOf(3), listOf(1)),
        ),
    )
}

/** A turn of these [rolls], the last of which loses all that the others scored. */
private fun turn(vararg rolls: List<Int>): Illustration {
    val dice = rolls.map { it.map(::Die) }
    val points = dice.dropLast(1).map { (Pig.count(it) as Roll.Scores).points }.runningReduce { turn, roll -> turn + roll }
    check(Pig.count(dice.last()) is Roll.LosesTurn)
    val captions = (points + 0).map { "$it points" }

    return Illustration(
        dice.zip(captions) { rolled, caption -> Scene(laid(rolled, kind = PieceKind.DIE), caption) },
        "Your points for the turn add up until you roll a 1. " + rolls.toList().zip(captions) { rolled, caption -> "${rolled.joinToString(" and ")}: $caption." }.joinToString(" "),
        inOrder = true,
    )
}
