package com.sqftware.gamenight.games.whosit

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

internal val howToPlay = listOf(
    Lesson("You are each secretly one of the ${Role.entries.size} characters on the board. Be the first to work out who everybody else is."),
    Lesson(
        "On your turn, pick a question and tap the player to ask. They look at their own character, and answer yes or no. If it's yes, you ask again, the same player or another. If it's no, your turn is over. What each player has said yes to is written by their name.",
        title = "Asking",
    ),
    Lesson(
        "Most characters tell the truth, but the ones in the corners of the board don't. The Gangster and the Spy always lie, the Censor always says no, and the Director says whatever they like. " +
            "The five in the picture were asked “$question”",
        title = "Who tells the truth",
        shows = answers,
    ),
    Lesson(
        "When you think you know, guess who each of the other players is. They all secretly say whether you're right, and only you see how many said yes. If they all did, you win! If not, your turn is over.",
        title = "Guessing",
    ),
)

private val question get() = Question.HAT.phrase.run { "$lead $words?" }

private val answers: Illustration get() {
    val scenes = listOf(Role.COWBOY, Role.GANGSTER, Role.SPY, Role.CENSOR, Role.DIRECTOR).map { role ->
        val said = role.answersTo(Question.HAT)
        val has = if (!Question.HAT.isTrueOf(role)) "" else if (true in said) "has a hat, and " else "has a hat, but "

        Scene(laid(listOf(role.card), kind = PieceKind.HEADSHOT), "The ${role.word} ${has}says ${said.joinToString(" or ") { if (it) "yes" else "no" }}.")
    }

    return scenes.captioned("Five characters were asked “$question”")
}
