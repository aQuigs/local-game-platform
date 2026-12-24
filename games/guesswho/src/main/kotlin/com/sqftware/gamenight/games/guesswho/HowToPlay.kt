package com.sqftware.gamenight.games.guesswho

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Person
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson(
        "You are each dealt a yellow card with a mystery person on it. Find out who the other player is before they find out who you are." +
            if (rules[GuessWho.customOption]) " The ${GuessWho.classic.size} people on both trays are picked at random from ${GuessWho.custom.size} for each game." else "",
    ),
    Lesson(
        "Turn your card over to see who you are. You are never both the same person. On your turn, ask the other player one yes-or-no question out loud, like “Are you wearing a hat?” They answer for the person on their card. " +
            "Then tap everyone it can't be to flip them down, and end your turn. Tap one again to stand it back up. " +
            "You see how many people the other player has flipped down, but not who: which ones seem to fall is random.",
        title = "Asking",
        shows = hats,
    ),
    Lesson(
        "Once you think you know, guess instead of asking. If you're right, you win. " + if (rules[GuessWho.forgivesOption]) "If you're wrong, your turn is over." else "If you're wrong, you lose!",
        title = "Guessing",
    ),
)

private val hats: Illustration get() {
    val everyone = GuessWho.classic.toSet()
    val hatted = setOf(Person.BERNARD, Person.CLAIRE, Person.ERIC, Person.GEORGE, Person.MARIA)
    val asking = GuessWho.start(2, Rules.DEFAULT, seed = 0)

    // Half with a hat, and half without
    fun standing(up: Set<Person>, caption: String) = Scene(GuessWho.view(asking.with(up), asking.turn).part(2..4, 0..1), caption)

    return Illustration(
        listOf(standing(everyone, "“A hat?”"), standing(everyone - hatted, "“No.”"), standing(hatted, "“Yes.”")),
        "Six people stand on a tray, three of them in hats. If the answer is no, everyone in a hat is flipped down. If it's yes, everyone without one is.",
    )
}
