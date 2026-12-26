package com.sqftware.gamenight.games.whosit

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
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
        "Once you think you know, say who everyone else is. You can on any turn of yours, even after a no. Then the Answer Box goes around, and each of them secretly drops a chip in YES if you're right about them, or in NO. " +
            "Here everyone is honest, even in the corners, and only you look inside.",
        title = "Guessing",
        shows = boxes,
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

private val boxes: Illustration get() {
    // Off the board, whose squares are taller than they are wide, so on more of them for its shape
    fun PileView.alone() = (place as PilePlace.Cell).let { copy(place = it.copy(column = (it.column - 1) * 2, row = 0, columns = it.columns * 2, rows = 7)) }

    return listOf(AnswerBox.opened(yes = 2, no = 1) to "Any no, and your turn is over.", AnswerBox.opened(yes = 3, no = 0) to "All yes, and you win!")
        .map { (box, words) -> Scene(TableView(box.map { it.alone() }), words) }
        .captioned("Three players put a chip in the Answer Box.")
}
