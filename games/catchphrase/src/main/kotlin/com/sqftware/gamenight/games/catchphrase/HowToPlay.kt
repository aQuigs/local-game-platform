package com.sqftware.gamenight.games.catchphrase

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules) = listOf(
    Lesson("Get your team to say the word on the disc, then pass it on. Don't be stuck with it when the timer goes off! On one phone, every other player is on your team."),
    Lesson(
        "When you have the disc, press its green button for a word. Use any gesture and say almost anything, but don't rhyme with the word, give its first letter, or say any part of it. " +
            (if (rules[CatchPhrase.skips]) "If you don't like a word, press again for another. " else "") +
            "Your team guesses out loud. Once they say the word, tap \"They got it!\" and the disc goes to the other team.",
        title = "With the disc",
        shows = withTheDisc,
    ),
    Lesson(
        "The timer ticks faster and faster, but nobody knows when it'll go off. The team without the disc then moves ahead a space and gets one guess at the word. If the guess is right, they move ahead again.",
        title = "When the timer goes off",
        shows = timeIsUp,
    ),
    Lesson("If the other team breaks a rule, touch the timer to stop it. Your team moves ahead a space, and the round is over."),
    Lesson("The team that lost the round starts the next one. The first team to reach Finish, ${CatchPhrase.FINISH} spaces ahead, wins."),
)

private val ready get() = CatchPhrase.start(CatchPhrase.players.first, Rules.DEFAULT, seed = 1).let { checkNotNull(CatchPhrase.onward(it)) }

private val withTheDisc get() = Illustration(
    listOf(ready, ready.made(CatchPhrase.press)).zip(listOf("Get a word", "Describe it")) { state, caption -> Scene(CatchPhrase.view(state, state.holder).run { TableView(piles, board = board) }, caption) },
    "The window of the disc is empty until its green button is pressed. Then it shows a word for whoever holds the disc to describe.",
    inOrder = true,
)

private val timeIsUp: Illustration get() {
    val buzzed = Pace.entries.fold(ready.made(CatchPhrase.press)) { state, _ -> CatchPhrase.timeUp(state) }
    val guesser = buzzed.membersOf(buzzed.turn.other).first()

    return Illustration(
        listOf(buzzed to "Time's up", buzzed.made(CatchPhrase.guessed) to "A right guess").map { (state, caption) -> Scene(CatchPhrase.view(state, guesser).part(52..111, 16..75), caption) },
        "The team without the disc moves its piece one space from Start when the timer goes off, and one more space when it guesses the word.",
        inOrder = true,
    )
}

private fun CatchPhraseState.made(move: Move) = CatchPhrase.choices(this, holder).first { it.move == move }.effect(move)
