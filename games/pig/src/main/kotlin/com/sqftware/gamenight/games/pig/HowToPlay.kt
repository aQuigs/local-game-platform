package com.sqftware.gamenight.games.pig

import com.sqftware.gamenight.games.pig.PassThePigs.pigs
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PigPose
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.captioned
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

internal fun PassThePigs.lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Be the first to ${rules[targetOption]} points."),
    Lesson(
        "Roll the two pigs as many times as you like. Each roll adds points for how they land. Pass the pigs before a bad roll, and your points for the turn are added to your score.",
        title = "Your turn",
    ),
    Lesson(
        "Each way that a pig can land scores what is listed above. Two pigs that land in different ways score for both. If both land the same way, what they score together is doubled, as with the two Trotters. A pig on its side adds nothing.",
        title = "How the pigs land",
        shows = shown(
            landed(PigPose.RAZORBACK, PigPose.DOT) { "A Razorback scores $it. The pig on its side adds nothing." },
            landed(PigPose.TROTTER, PigPose.SNOUTER) { "A Trotter and a Snouter score $it." },
            landed(PigPose.TROTTER, PigPose.TROTTER) { "Two Trotters score $it." },
            landed(PigPose.DOT, PigPose.DOT) { "Both pigs on the same side are a Sider, for $it." },
        ),
    ),
    Lesson(
        "If both pigs are on their sides, and one shows its dot but the other doesn't, you pig out: you lose all your points for the turn, and pass the pigs." +
            if (rules[touchingOption]) " If the pigs touch, you're makin' bacon: you lose your whole score." else "",
        title = "Bad rolls",
        shows = shown(
            landed(PigPose.DOT, PigPose.PLAIN) { "One dot up and one dot down: you pig out." },
            landed(PigPose.DOT, PigPose.TROTTER, isTouching = true) { "The pigs touch: you're makin' bacon." }.takeIf { rules[touchingOption] },
        ),
    ),
)

private fun shown(vararg rolls: Scene?) = rolls.filterNotNull().captioned()

/** Pigs that lie so, and what that [says] of the points it scores, if any. */
private fun landed(one: PigPose, other: PigPose, isTouching: Boolean = false, says: (points: Int?) -> String): Scene {
    val pigs = pigs(listOf(one, other), isTouching)

    return Scene(laid(pigs, kind = PieceKind.PIG), says((PassThePigs.count(pigs) as? Roll.Scores)?.points))
}
