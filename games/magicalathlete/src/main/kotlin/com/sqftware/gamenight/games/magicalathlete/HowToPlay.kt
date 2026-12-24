package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules

internal fun lessons(rules: Rules): List<Lesson> {
    val pairs = if (rules[MagicalAthlete.double] == 2) "With 2 players" else "With 2 or 3 players"
    val drafted = "Twice as many racers as there are players are laid out. Each player in turn takes one, and then each takes another in reverse order. The same is done once more, so that everyone has 4. $pairs, more are laid out, and everyone has 8."
    val track = when (rules[MagicalAthlete.tracks]) {
        MILD -> "Every race is on the Mild Mile."
        WILD -> "Every race is on the Wild Wilds."
        else -> "The first and third races are on the Mild Mile, and the second and fourth on the Wild Wilds."
    }

    return listOfNotNull(
        Lesson("Each player has a team of racers, each with a power of its own, and runs them in four races. Whoever has the most points after the fourth race wins."),
        if (rules[MagicalAthlete.drafts]) Lesson(drafted, "Draft") else Lesson("Everyone is dealt 4 racers. $pairs, everyone is dealt 8."),
        Lesson("Before each race, everyone picks one of their racers in secret, and all are shown at once. A racer runs in only one race. $pairs, everyone runs 2 racers at once, and moves both on their turn, in the order they like. $track Whoever did worst in a race goes first in the next.", "Picking a racer"),
        Lesson("Roll the die, and your racer moves that many spaces. This is its main move. Any number of racers can share a space.", "Your turn"),
        Lesson("Each racer's power is on its card: touch and hold a card to read it. The game does what a power always does, and asks you where you have a choice. When several powers go off at once, whoever's turn it is comes first, and the others follow clockwise.", "Powers"),
        Lesson("A racer that trips lies on its side. On its next turn it stands up instead of making a main move.", "Tripping"),
        Lesson("Whoever stops on a star gets 1 point, whoever stops on a rock trips, and whoever stops on an arrow moves as many spaces as it says.", "Wild Wilds").takeIf { rules[MagicalAthlete.tracks] != MILD },
        Lesson("The first racer to cross the finish line wins gold and the second wins silver, and the race ends there. ${PRIZES.withIndex().joinToString(" ") { (race, won) -> "Race ${race + 1} pays ${won.first.points} and ${won.second.points}." }}", "Prizes"),
    )
}
